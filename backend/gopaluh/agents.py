"""Bounded natural-language planner and task execution."""
from __future__ import annotations
import json
import threading
from typing import Any
from .core import ModelRouter, Store, ToolRegistry

TOOLS = """Available tools: memory_search(query), workspace_list(path), workspace_read(path), workspace_create(path, content). Never invent tools. Do not request workspace_create unless user explicitly asks to create a file. For file creation, return one tool call and wait for approval."""

class TaskRunner:
    def __init__(self, store: Store, router: ModelRouter, tools: ToolRegistry):
        self.store, self.router, self.tools = store, router, tools
        self._cancel: dict[str, threading.Event] = {}

    def cancel(self, task_id: str) -> bool:
        event = self._cancel.get(task_id)
        if event: event.set()
        try: return self.store.task_update(task_id, "CANCELLED", 0, "Cancellation requested") is not None
        except ValueError: return False

    def execute(self, task_id: str) -> dict[str, Any]:
        task = self.store.task_get(task_id)
        if not task: raise KeyError("Task not found")
        cancel = threading.Event(); self._cancel[task_id] = cancel
        try:
            self.store.task_update(task_id, "PLANNING", 10, "Preparing a bounded plan")
            if cancel.is_set(): return self.store.task_get(task_id)
            self.store.task_update(task_id, "EXECUTING", 25, "Consulting configured model")
            text = self.router.chat([
                {"role":"system","content":"You are GOPALUH's task planner. Return JSON only: {\"summary\":string,\"tool\":null or {\"name\":string,\"args\":object}}. Follow tool policy. A task without a supported tool should have tool null and a useful summary. " + TOOLS},
                {"role":"user","content":task["description"]}], None)
            if cancel.is_set(): return self.store.task_get(task_id)
            try: plan = json.loads(text)
            except json.JSONDecodeError as exc: raise RuntimeError("Planner returned invalid JSON; task was not executed") from exc
            summary = str(plan.get("summary", ""))
            self.store.task_update(task_id, "VERIFYING", 75, "Checking plan output")
            tool = plan.get("tool")
            if tool:
                result = self.tools.run(str(tool.get("name", "")), tool.get("args", {}))
                if result.get("approval_required"):
                    self.store.task_update(task_id, "WAITING_FOR_APPROVAL", 50, "Sensitive workspace action requires approval")
                    return {**self.store.task_get(task_id), "approval": result}
                if not result.get("verified", True): raise RuntimeError("Tool result failed verification")
                summary += "\n" + json.dumps(result, ensure_ascii=False)
            if cancel.is_set(): return self.store.task_get(task_id)
            if not summary.strip(): raise RuntimeError("Planner returned no verifiable result")
            return self.store.task_update(task_id, "COMPLETED", 100, summary)
        except Exception as exc:
            task_now = self.store.task_get(task_id)
            if task_now and task_now["status"] not in {"CANCELLED", "COMPLETED", "FAILED"}:
                self.store.task_update(task_id, "FAILED", task_now["progress"], "Task failed", str(exc))
            return self.store.task_get(task_id)
        finally: self._cancel.pop(task_id, None)
