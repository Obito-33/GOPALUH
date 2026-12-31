# Installation (Windows PowerShell)

1. Install Python 3.12 and Node.js 20+.
2. Create a Python environment from the project root:

```powershell
& (Join-Path $env:LOCALAPPDATA 'Python\bin\python3.12.exe') -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install -r backend\requirements.txt
```

For local voice input/output (optional; models are downloaded once and run locally):

```powershell
python -m pip install -r backend\voice-requirements.txt
python scripts\download_tamil_voice.py
```

3. In the same window, start the backend:

```powershell
$env:PYTHONPATH = "backend"
python -m uvicorn gopaluh.api:app --host 127.0.0.1 --port 8000
```

4. Open another window and start the interface:

```powershell
cd desktop
$env:NODE_OPTIONS = "--use-system-ca"
npm install
npm run build
npm run dev
```

5. Optional local AI: install Ollama, start the Ollama service, and download a small model. GOPALUH only sends chat to the configured local Ollama URL. It does not fall back to a paid service.

The current UI runs in a browser. Native Tauri packaging and signed Windows installation builds remain future work.
