"""FastAPI application. Install backend dependencies with pip install -e ."""
import os
from pathlib import Path
from fastapi import FastAPI, HTTPException, Depends, BackgroundTasks
from fastapi.responses import JSONResponse
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field
from .core import ModelRouter, Store, PermissionGate, ToolRegistry, Workspace
from .agents import TaskRunner
from .auth import require_auth
from .news import collect

store = Store(os.getenv("GOPALUH_DB", "data/gopaluh.sqlite3"))
router = ModelRouter()
gate = PermissionGate()
workspace = Workspace(os.getenv("GOPALUH_WORKSPACE", str(Path.cwd())))
tools = ToolRegistry(store, workspace, gate)
runner = TaskRunner(store, router, tools)
app = FastAPI(title="GOPALUH", version="0.1.0", description="Local-first personal AI assistant")
app.add_middleware(CORSMiddleware, allow_origins=["http://localhost:1420", "http://127.0.0.1:1420", "http://localhost:5173", "http://127.0.0.1:5173"], allow_methods=["GET", "POST", "DELETE"], allow_headers=["Content-Type", "Authorization"])

class ChatRequest(BaseModel):
    message: str = Field(min_length=1, max_length=20000)
    model: str | None = None

class MemoryRequest(BaseModel):
    content: str = Field(min_length=1, max_length=4000)
    category: str = Field(default="general", max_length=100)

class MemoryUpdateRequest(BaseModel):
    content: str = Field(min_length=1, max_length=4000)
    category: str = Field(default="general", max_length=100)

class TaskRequest(BaseModel):
    description: str = Field(min_length=1, max_length=4000)

@app.get("/api/health", dependencies=[Depends(require_auth)])
def health():
    models = router.models()
    return {"status": "ok", "ollama_available": bool(models), "models": models}

@app.post("/api/chat", dependencies=[Depends(require_auth)])
def chat(req: ChatRequest):
    messages = [{"role": "system", "content": "You are GOPALUH, a helpful, professional local-first assistant. When the user speaks Tamil or Tanglish, answer in natural conversational spoken Tamil, retaining familiar English technical terms. Be clear when you cannot perform an action."}, *store.recent_messages(18), {"role": "user", "content": req.message}]
    try:
        answer = router.chat(messages, req.model)
        store.message_add("user", req.message); store.message_add("assistant", answer)
        return {"response": answer}
    except RuntimeError as exc: raise HTTPException(503, str(exc))

@app.get("/api/conversation", dependencies=[Depends(require_auth)])
def conversation(): return store.recent_messages(50)

@app.get("/api/memories", dependencies=[Depends(require_auth)])
def memories(q: str = ""): return store.memories(q)

@app.post("/api/memories", dependencies=[Depends(require_auth)])
def add_memory(req: MemoryRequest):
    try: return store.memory_add(req.content, req.category)
    except ValueError as exc: raise HTTPException(400, str(exc))

@app.put("/api/memories/{memory_id}", dependencies=[Depends(require_auth)])
def update_memory(memory_id: str, req: MemoryUpdateRequest):
    try: result = store.memory_update(memory_id, req.content, req.category)
    except ValueError as exc: raise HTTPException(400, str(exc))
    if result is None: raise HTTPException(404, "Memory not found")
    return result

@app.get("/api/memories/export", dependencies=[Depends(require_auth)])
def export_memories(): return JSONResponse(store.memories())

@app.delete("/api/memories/{memory_id}", dependencies=[Depends(require_auth)])
def delete_memory(memory_id: str):
    if not store.memory_delete(memory_id): raise HTTPException(404, "Memory not found")
    return {"deleted": True}

@app.get("/api/tasks", dependencies=[Depends(require_auth)])
def tasks(): return store.tasks()

@app.post("/api/tasks", dependencies=[Depends(require_auth)])
def create_task(req: TaskRequest):
    try: return store.task_create(req.description)
    except ValueError as exc: raise HTTPException(400, str(exc))

@app.get("/api/tasks/{task_id}", dependencies=[Depends(require_auth)])
def get_task(task_id: str):
    task = store.task_get(task_id)
    if task is None: raise HTTPException(404, "Task not found")
    return task

@app.post("/api/tasks/{task_id}/cancel", dependencies=[Depends(require_auth)])
def cancel_task(task_id: str):
    if not store.task_get(task_id): raise HTTPException(404, "Task not found")
    runner.cancel(task_id)
    task = store.task_get(task_id)
    return task

@app.post("/api/tasks/{task_id}/run", dependencies=[Depends(require_auth)])
def run_task(task_id: str, background: BackgroundTasks):
    task = store.task_get(task_id)
    if task is None: raise HTTPException(404, "Task not found")
    if task["status"] not in {"CREATED", "FAILED"}: raise HTTPException(409, "Task is not runnable")
    background.add_task(runner.execute, task_id)
    return {**task, "status": "PLANNING", "message": "Execution queued; poll task status."}

@app.post("/api/approvals/{approval}/workspace-create", dependencies=[Depends(require_auth)])
def approve_create(approval: str, req: dict):
    try: return tools.run("workspace_create", req, approval)
    except (ValueError, KeyError, PermissionError, FileExistsError) as exc: raise HTTPException(400, str(exc))

@app.post("/api/tasks/{task_id}/approve-create", dependencies=[Depends(require_auth)])
def approve_task_create(task_id: str, req: dict):
    task = store.task_get(task_id)
    if task is None: raise HTTPException(404, "Task not found")
    if task["status"] != "WAITING_FOR_APPROVAL": raise HTTPException(409, "Task is not waiting for approval")
    try:
        result = tools.run("workspace_create", {"path": req["path"], "content": req.get("content", "")}, req.get("approval"))
        if result.get("approval_required"): raise HTTPException(403, "Approval is invalid or expired")
        if not result.get("verified"): raise HTTPException(500, "Created file did not pass verification")
        store.task_update(task_id, "EXECUTING", 90, "User approved file creation")
        return store.task_update(task_id, "COMPLETED", 100, "File created and contents verified")
    except HTTPException: raise
    except (ValueError, KeyError, PermissionError, FileExistsError) as exc: raise HTTPException(400, str(exc))

@app.post("/api/news/refresh", dependencies=[Depends(require_auth)])
def refresh_news():
    try:
        items = collect(); return {"collected": store.save_news(items), "items": store.news()}
    except Exception as exc:
        store.audit("news_refresh_failed", {"error": str(exc)})
        raise HTTPException(503, f"News feed collection failed: {exc}")

@app.get("/api/news", dependencies=[Depends(require_auth)])
def get_news(): return store.news()

@app.post("/api/news/briefing", dependencies=[Depends(require_auth)])
def news_briefing():
    items = store.news(12)
    if not items: raise HTTPException(404, "No saved news yet. Refresh feeds first.")
    prompt = "Summarize these dated news items as a concise, natural spoken Tamil daily briefing. Preserve proper names, mention dates and sources, distinguish facts from inference, and do not invent details.\n" + "\n".join(f"{x['published_at'] or 'date unavailable'} | {x['source']} | {x['title']} | {x['summary']} | {x['url']}" for x in items)
    try: return {"text": router.chat([{"role":"user", "content":prompt}]), "items":items}
    except RuntimeError as exc: raise HTTPException(503, str(exc))

@app.get("/api/audit", dependencies=[Depends(require_auth)])
def get_audit(): return store.recent_audit()

