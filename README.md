# GOPALUH

The Open Ultron-derived [Android HUD](android-app/README.md) is included alongside the existing native Kotlin companion in `mobile/`. Its build and integration limitations are documented in the HUD guide.

GOPALUH is a local-first personal AI assistant in active development. The repository includes a FastAPI backend, persistent SQLite chat/memories/tasks/news, an Ollama-first model adapter, a bounded task agent, approved workspace file creation, RSS collection, and a React desktop interface. Optional push-to-talk transcription uses local faster-whisper; local Tamil speech output uses the male Tamil Piper Rasa voice when the optional voice model is installed.

An initial native Kotlin Android companion is now present under `mobile/`. It supports backend chat/health, Tamil one-shot speech recognition, Android text-to-speech, app launching, dialer handoff, system settings shortcuts, and opt-in notification access. It is not yet a production-ready Android release: continuous background wake-word detection, full device pairing, per-device credential lifecycle, complete Ultron/Tauri source integration, and real-device validation remain pending.

## Requirements

- Windows 11 for the desktop app
- Python 3.12
- Node.js 20 or newer
- JDK 17, Android SDK and Gradle 8.11+ for Android builds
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

### Remote/LAN access security

Keep the backend bound to `127.0.0.1` for normal desktop use. Android device pairing has not yet been implemented, so do not expose this API publicly or forward its port from your router.

If you deliberately run a trusted LAN-only instance, configure a long random `GOPALUH_API_TOKEN` secret in the server environment before binding to a non-loopback interface. All API routes require the matching `Authorization: Bearer <token>` header when a token is configured. Without a token, non-loopback requests are rejected. Do not put the token in source control, screenshots, chat, or a client-side frontend bundle. This bearer-token guard is an access gate, not a complete pairing protocol: it does not provide per-device identity, token rotation/revocation, or TLS. Use a trusted encrypted network/tunnel; do not send the token over plain public HTTP.

## Run the desktop interface

```powershell
cd desktop
$env:NODE_OPTIONS = "--use-system-ca"
npm install
npm run build
npm run dev
```

For a local model, install Ollama separately, start it, and download a small model that fits your device. Set `GOPALUH_MODEL` to its exact installed name if you want to select it explicitly. No cloud provider is configured or used implicitly.

## Android companion

See [mobile/README.md](mobile/README.md). The Android build workflow is [Android build](.github/workflows/android-build.yml); successful runs upload a debug APK artifact. The app requires an HTTPS backend URL reachable from the phone and the matching bearer token when remote access is enabled. It refuses non-local plain HTTP.

The microphone button invokes Android SpeechRecognizer for one utterance. Wake phrases (கோபால், கோபாலா, கோபாலு) are recognized only within that utterance; there is no always-on background listener. Call actions open the dialer for user confirmation. Notification access is opt-in through Android settings.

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

Optional OpenRouter use requires both `GOPALUH_ALLOW_FREE_CLOUD=true` and `OPENROUTER_API_KEY`. It fetches the live model catalog and accepts only entries with zero prompt and completion prices; it never intentionally selects a paid model. Local Ollama remains preferred.

Backend tests: `cd backend; python -m pytest`. GitHub Actions runs the backend test suite on pushes, pull requests, and manual dispatch.
