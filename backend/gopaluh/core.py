"""Core task, model routing, and safe workspace services."""
from __future__ import annotations

import json
import os
import secrets
import sqlite3
import threading
from contextlib import contextmanager
import uuid
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path
from typing import Any
from urllib.error import URLError
from urllib.request import Request, urlopen


def now() -> str:
    return datetime.now(timezone.utc).isoformat()


class Store:
    def __init__(self, path: str | Path = "data/gopaluh.sqlite3"):
        self.path = Path(path)
        self.path.parent.mkdir(parents=True, exist_ok=True)
        self.lock = threading.RLock()
        with self.connect() as db:
            db.executescript("""
            CREATE TABLE IF NOT EXISTS tasks(id TEXT PRIMARY KEY, description TEXT NOT NULL, status TEXT NOT NULL, progress INTEGER NOT NULL DEFAULT 0, logs TEXT NOT NULL DEFAULT '[]', error TEXT, created_at TEXT NOT NULL, updated_at TEXT NOT NULL);
            CREATE TABLE IF NOT EXISTS memories(id TEXT PRIMARY KEY, content TEXT NOT NULL, category TEXT NOT NULL DEFAULT 'general', created_at TEXT NOT NULL);
            CREATE TABLE IF NOT EXISTS messages(id TEXT PRIMARY KEY, role TEXT NOT NULL, content TEXT NOT NULL, created_at TEXT NOT NULL);
            CREATE TABLE IF NOT EXISTS audit(id TEXT PRIMARY KEY, action TEXT NOT NULL, details TEXT NOT NULL, created_at TEXT NOT NULL);
            CREATE TABLE IF NOT EXISTS news(id TEXT PRIMARY KEY, title TEXT NOT NULL, summary TEXT NOT NULL, source TEXT NOT NULL, url TEXT NOT NULL UNIQUE, published_at TEXT, collected_at TEXT NOT NULL);
            """)

    @contextmanager
    def connect(self):
        db = sqlite3.connect(self.path, timeout=10)
        db.row_factory = sqlite3.Row
        try:
            yield db
            db.commit()
        except Exception:
            db.rollback()
            raise
        finally:
            db.close()

    def task_create(self, description: str) -> dict[str, Any]:
        if not description.strip():
            raise ValueError("Task description cannot be empty")
        task = {"id": str(uuid.uuid4()), "description": description.strip(), "status": "CREATED", "progress": 0, "logs": [], "error": None, "created_at": now(), "updated_at": now()}
        with self.lock, self.connect() as db:
            db.execute("INSERT INTO tasks VALUES(?,?,?,?,?,?,?,?)", (task["id"], task["description"], task["status"], 0, "[]", None, task["created_at"], task["updated_at"]))
        return task

    def message_add(self, role: str, content: str) -> None:
        if role not in {"user", "assistant"}: raise ValueError("Invalid role")
        with self.lock, self.connect() as db:
            db.execute("INSERT INTO messages VALUES(?,?,?,?)", (str(uuid.uuid4()), role, content, now()))

    def recent_messages(self, limit: int = 20) -> list[dict[str, str]]:
        with self.connect() as db:
            rows = db.execute("SELECT role,content FROM messages ORDER BY created_at DESC LIMIT ?", (min(max(limit, 1), 50),)).fetchall()
        return [dict(r) for r in reversed(rows)]

    def task_get(self, task_id: str) -> dict[str, Any] | None:
        with self.connect() as db:
            row = db.execute("SELECT * FROM tasks WHERE id=?", (task_id,)).fetchone()
        if row is None: return None
        item = dict(row); item["logs"] = json.loads(item["logs"]); return item

    def task_update(self, task_id: str, status: str, progress: int, message: str | None = None, error: str | None = None) -> dict[str, Any] | None:
        allowed = {"CREATED", "PLANNING", "WAITING_FOR_APPROVAL", "EXECUTING", "VERIFYING", "COMPLETED", "FAILED", "CANCELLED"}
        if status not in allowed: raise ValueError("Invalid task status")
        if not 0 <= progress <= 100: raise ValueError("Progress must be between 0 and 100")
        with self.lock, self.connect() as db:
            row = db.execute("SELECT logs,status FROM tasks WHERE id=?", (task_id,)).fetchone()
            if row is None: return None
            if row["status"] in {"COMPLETED", "CANCELLED"}:
                raise ValueError(f"Task is already terminal ({row['status']})")
            logs = json.loads(row["logs"])
            if message: logs.append({"at": now(), "message": message})
            db.execute("UPDATE tasks SET status=?,progress=?,logs=?,error=?,updated_at=? WHERE id=?", (status, progress, json.dumps(logs), error, now(), task_id))
        return self.task_get(task_id)

    def tasks(self) -> list[dict[str, Any]]:
        with self.connect() as db: ids = [r[0] for r in db.execute("SELECT id FROM tasks ORDER BY created_at DESC")]
        return [self.task_get(i) for i in ids]

    def memory_add(self, content: str, category: str = "general") -> dict[str, Any]:
        content = content.strip()
        if not content: raise ValueError("Memory cannot be empty")
        if any(word in content.lower() for word in ("password", "api key", "token", "secret")):
            raise ValueError("Sensitive credentials cannot be saved as memory")
        with self.lock, self.connect() as db:
            existing = db.execute("SELECT id,content,category,created_at FROM memories WHERE lower(content)=lower(?)", (content,)).fetchone()
            if existing: return dict(existing)
            item = {"id": str(uuid.uuid4()), "content": content, "category": category, "created_at": now()}
            db.execute("INSERT INTO memories VALUES(?,?,?,?)", tuple(item.values()))
        return item

    def memories(self, query: str = "") -> list[dict[str, Any]]:
        with self.connect() as db:
            if query: rows = db.execute("SELECT * FROM memories WHERE content LIKE ? OR category LIKE ? ORDER BY created_at DESC", (f"%{query}%", f"%{query}%"))
            else: rows = db.execute("SELECT * FROM memories ORDER BY created_at DESC")
            return [dict(r) for r in rows]

    def memory_delete(self, memory_id: str) -> bool:
        with self.lock, self.connect() as db: return db.execute("DELETE FROM memories WHERE id=?", (memory_id,)).rowcount > 0

    def memory_update(self, memory_id: str, content: str, category: str) -> dict[str, Any] | None:
        content = content.strip()
        if not content: raise ValueError("Memory cannot be empty")
        if any(word in content.lower() for word in ("password", "api key", "token", "secret")):
            raise ValueError("Sensitive credentials cannot be saved as memory")
        with self.lock, self.connect() as db:
            row = db.execute("SELECT id FROM memories WHERE id=?", (memory_id,)).fetchone()
            if not row: return None
            duplicate = db.execute("SELECT id FROM memories WHERE lower(content)=lower(?) AND id<>?", (content, memory_id)).fetchone()
            if duplicate: raise ValueError("An identical memory already exists")
            db.execute("UPDATE memories SET content=?,category=? WHERE id=?", (content, category, memory_id))
        with self.connect() as db:
            row = db.execute("SELECT * FROM memories WHERE id=?", (memory_id,)).fetchone()
            return dict(row) if row else None

    def audit(self, action: str, details: dict[str, Any]) -> None:
        with self.lock, self.connect() as db:
            db.execute("INSERT INTO audit VALUES(?,?,?,?)", (str(uuid.uuid4()), action, json.dumps(details), now()))

    def recent_audit(self, limit: int = 100) -> list[dict[str, Any]]:
        with self.connect() as db:
            return [{**dict(r), "details": json.loads(r["details"])} for r in db.execute("SELECT * FROM audit ORDER BY created_at DESC LIMIT ?", (min(max(limit, 1), 500),))]

    def save_news(self, items: list[dict[str, Any]]) -> int:
        added = 0
        with self.lock, self.connect() as db:
            for item in items:
                try:
                    db.execute("INSERT INTO news VALUES(?,?,?,?,?,?,?)", (str(uuid.uuid4()), item["title"], item.get("summary", ""), item["source"], item["url"], item.get("published_at"), now()))
                    added += 1
                except sqlite3.IntegrityError: pass
        return added

    def news(self, limit: int = 30) -> list[dict[str, Any]]:
        with self.connect() as db:
            return [dict(r) for r in db.execute("SELECT * FROM news ORDER BY COALESCE(published_at, collected_at) DESC LIMIT ?", (min(max(limit, 1), 100),))]


class PermissionGate:
    """One-time, short-lived approvals for named sensitive actions."""
    def __init__(self): self._approvals: dict[str, tuple[str, float]] = {}

    def request(self, action: str) -> str:
        import time
        token = secrets.token_urlsafe(24)
        self._approvals[token] = (action, time.monotonic() + 120)
        return token

    def consume(self, token: str | None, action: str) -> bool:
        import time
        entry = self._approvals.pop(token or "", None)
        return bool(entry and entry[0] == action and entry[1] >= time.monotonic())


class ToolRegistry:
    """Bounded tools. Filesystem writes require a one-time approval token."""
    def __init__(self, store: Store, workspace: Workspace, gate: PermissionGate):
        self.store, self.workspace, self.gate = store, workspace, gate

    def run(self, tool: str, args: dict[str, Any], approval: str | None = None) -> dict[str, Any]:
        if tool == "memory_search": return {"items": self.store.memories(str(args.get("query", "")))}
        if tool == "news_search":
            query = str(args.get("query", "")).lower()
            return {"items": [item for item in self.store.news(100) if query in (item["title"] + " " + item["summary"]).lower()]}
        if tool == "workspace_list":
            root = self.workspace.resolve(str(args.get("path", ".")))
            if not root.is_dir(): raise NotADirectoryError(str(root))
            return {"items": sorted(p.name for p in root.iterdir())}
        if tool == "workspace_read": return {"content": self.workspace.read_text(str(args["path"]))}
        if tool == "workspace_create":
            relative = str(args["path"])
            action = f"workspace_create:{relative}"
            if not self.gate.consume(approval, action):
                return {"approval_required": True, "action": action, "approval": self.gate.request(action)}
            path = self.workspace.write_text(relative, str(args.get("content", "")))
            return {"created": str(path), "verified": path.is_file() and path.read_text(encoding="utf-8") == str(args.get("content", ""))}
        raise ValueError("Tool is not available")


class ModelRouter:
    def __init__(self, base_url: str | None = None):
        self.base_url = (base_url or os.getenv("GOPALUH_OLLAMA_URL", "http://127.0.0.1:11434")).rstrip("/")

    def models(self) -> list[str]:
        try:
            with urlopen(self.base_url + "/api/tags", timeout=2) as response:
                return [m["name"] for m in json.load(response).get("models", [])]
        except (URLError, TimeoutError, OSError, ValueError): return []

    def free_cloud_models(self) -> list[str]:
        """Fetch OpenRouter models explicitly marked free or priced at zero."""
        key = os.getenv("OPENROUTER_API_KEY", "")
        if not key: return []
        req = Request("https://openrouter.ai/api/v1/models", headers={"Authorization": "Bearer " + key, "HTTP-Referer": "http://localhost", "X-Title": "GOPALUH"})
        try:
            with urlopen(req, timeout=8) as response: payload = json.load(response)
            return [m["id"] for m in payload.get("data", []) if m.get("id") and (str(m.get("id", "")).endswith(":free") or (float(m.get("pricing", {}).get("prompt", "-1")) == 0 and float(m.get("pricing", {}).get("completion", "-1")) == 0))]
        except (URLError, TimeoutError, OSError, ValueError, TypeError): return []

    def chat(self, messages: list[dict[str, str]], model: str | None = None) -> str:
        available = self.models()
        chosen = model or os.getenv("GOPALUH_MODEL")
        local_error = "Ollama unavailable" if not available else ""
        fallback = os.getenv("GOPALUH_FALLBACK_MODEL")
        candidates = [chosen or (available[0] if available else None), fallback]
        if chosen and chosen not in available:
            local_error = f"Model '{chosen}' is not installed"
        for candidate in dict.fromkeys(candidates):
            if not candidate or candidate not in available:
                continue
            payload = json.dumps({"model": candidate, "messages": messages, "stream": False}).encode()
            req = Request(self.base_url + "/api/chat", data=payload, headers={"Content-Type": "application/json"}, method="POST")
            try:
                with urlopen(req, timeout=180) as response: result = json.load(response)
                content = result.get("message", {}).get("content")
                if content: return content
                local_error = "Local model returned no response"
            except (URLError, TimeoutError, OSError, ValueError) as exc: local_error = f"Local model request failed: {exc}"
        # Cloud calls require explicit opt-in and a catalog record priced at exactly zero.
        if os.getenv("OPENROUTER_API_KEY") and os.getenv("GOPALUH_ALLOW_FREE_CLOUD", "true").lower() not in {"false", "0", "no", "off"}:
            free = self.free_cloud_models()
            cloud_model = os.getenv("OPENROUTER_MODEL")
            if cloud_model not in free: cloud_model = free[0] if free else None
            if cloud_model:
                req = Request("https://openrouter.ai/api/v1/chat/completions", data=json.dumps({"model": cloud_model, "messages": messages}).encode(), headers={"Authorization": "Bearer " + os.environ["OPENROUTER_API_KEY"], "Content-Type": "application/json"}, method="POST")
                try:
                    with urlopen(req, timeout=45) as response: data = json.load(response)
                    answer = data.get("choices", [{}])[0].get("message", {}).get("content")
                    if answer: return answer
                except (URLError, TimeoutError, OSError, ValueError, IndexError, KeyError): pass
        raise RuntimeError(f"No model response. {local_error}; optional free OpenRouter is disabled or unavailable.")


@dataclass
class Workspace:
    root: Path

    def __init__(self, root: str | Path): self.root = Path(root).expanduser().resolve()

    def resolve(self, relative: str) -> Path:
        path = (self.root / relative).resolve()
        if path != self.root and self.root not in path.parents: raise PermissionError("Path is outside the registered workspace")
        return path

    def read_text(self, relative: str) -> str:
        path = self.resolve(relative)
        if not path.is_file(): raise FileNotFoundError(relative)
        return path.read_text(encoding="utf-8")

    def write_text(self, relative: str, content: str) -> Path:
        path = self.resolve(relative)
        path.parent.mkdir(parents=True, exist_ok=True)
        if path.exists(): raise FileExistsError(f"Refusing to overwrite existing file: {relative}")
        path.write_text(content, encoding="utf-8")
        return path
