# GOPALUH

GOPALUH is a local-first Windows assistant in active development. The current implementation includes FastAPI, persistent SQLite chat/memories/tasks/news, an Ollama-first model adapter, a bounded task agent, approved workspace file creation, RSS collection, and React screens for chat, tasks, memories, and news. Optional push-to-talk transcription uses local faster-whisper on CPU/int8, and local Tamil speech output uses Piper. Wake-word activation, Android, secure device pairing, Tauri packaging, and vision tools are not implemented. It does not require a paid API.

## Requirements

- Windows 11
- Python 3.12 (tested)
- Node.js 20 or newer
- Optional: Ollama and a model suitable for your available memory/GPU

## Run the backend

From the repository root in PowerShell:

```powershell
& (Join-Path $env:LOCALAPPDATA 'Python\bin\python3.12.exe') -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install -r backend\requirements.txt
$env:PYTHONPATH = "backend"
python -m uvicorn gopaluh.api:app --host 127.0.0.1 --port 8000
```

The API binds to localhost. Browse to `http://127.0.0.1:8000/docs` for the local API page. Without Ollama, health, tasks, and memory remain available; chat returns an explicit unavailable response.

## Run the chat interface

In another PowerShell window:

```powershell
cd desktop
$env:NODE_OPTIONS = "--use-system-ca"
npm install
npm run build
npm run dev
```

For a local model, install Ollama separately, start it, and download a small model that fits your device. Set `GOPALUH_MODEL` to its exact installed name if you want to select it explicitly. No cloud provider is configured or used implicitly.

## Current API

- `GET /api/health`
- `POST /api/voice/transcribe` (optional local faster-whisper engine)
- `POST /api/voice/speak` (optional local Tamil Piper voice; returns WAV)
- `POST /api/chat` with `{ "message": "...", "model": "optional-local-model" }`
- `GET /api/memories?q=...`, `POST /api/memories`, `PUT /api/memories/{id}`, `DELETE /api/memories/{id}`, `GET /api/memories/export`
- `GET /api/tasks`, `POST /api/tasks`, `GET /api/tasks/{id}`, `POST /api/tasks/{id}/cancel`
- `POST /api/tasks/{id}/run` queues planning/execution; poll task state and logs.
- `GET /api/news`, `POST /api/news/refresh`, `POST /api/news/briefing`
- `GET /api/audit`

The task planner is model-driven and only receives bounded memory/news/workspace tools. Workspace file creation requires a one-time approval token and is verified after writing. No shell execution tool exists. The model may only return tasks it can support; all other tasks should fail with an explicit model error or response.

Optional OpenRouter use requires both `GOPALUH_ALLOW_FREE_CLOUD=true` and `OPENROUTER_API_KEY`. It fetches the live model catalog and accepts only entries with zero prompt and completion prices; it never intentionally selects a paid model. Local Ollama remains preferred. Do not configure a public bind without a strong `GOPALUH_API_TOKEN`; device pairing is not implemented.

Backend tests (when Python is installed): `cd backend; python -m pytest`.
