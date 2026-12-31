# Installation (Windows PowerShell)

1. Install Python 3.10+ and Node.js 20+.
2. Create a Python environment from the project root:

```powershell
py -3 -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install -r backend\requirements.txt
```

3. In the same window, start the backend:

```powershell
$env:PYTHONPATH = "backend"
python -m uvicorn gopaluh.api:app --host 127.0.0.1 --port 8000
```

4. Open another window and start the interface:

```powershell
cd desktop
npm install
npm run dev
```

5. Optional local AI: install Ollama, start the Ollama service, and download a small model. GOPALUH only sends chat to the configured local Ollama URL. It does not fall back to a paid service.

The current UI runs in a browser. Native Tauri packaging and signed Windows installation builds remain future work.
