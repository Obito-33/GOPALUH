# GOPALUH

GOPALUH is a local-first personal assistant foundation for Windows. The current implementation includes a FastAPI backend, SQLite task and memory storage, an Ollama local-model adapter, a React/Vite chat interface, and an optional local speech-to-text endpoint using faster-whisper.

## Requirements

- Windows 11
- Python 3.10 or newer
- Node.js 20 or newer
- Optional: Ollama and a small local model
- Optional: faster-whisper for local voice transcription

## Run the backend

From the repository root in PowerShell:

```powershell
py -3 -m venv .venv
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
npm install
npm run dev
```

For local speech recognition, see [VOICE_SETUP.md](VOICE_SETUP.md). The optional Whisper model is downloaded once and then runs locally. The desktop speech-output control uses voices already installed in the browser/operating system.

## Current API

- `GET /api/health`
- `POST /api/chat`
- `POST /api/voice/transcribe` (optional local faster-whisper engine)
- `GET /api/conversation`
- `GET/POST/DELETE /api/memories`
- `GET/POST /api/tasks`, task status, run and cancel
- `GET /api/news`, `POST /api/news/refresh`, `POST /api/news/briefing`
- `GET /api/audit`

Workspace file creation requires a one-time approval token and is verified after writing. No arbitrary shell execution tool exists. Device pairing and the Flutter companion are still not implemented; do not expose the localhost backend to a network or the internet.

Optional OpenRouter use requires explicit opt-in and a live zero-price model catalog check. Local Ollama remains preferred.
