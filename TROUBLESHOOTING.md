# Troubleshooting

- **Python is not recognized:** install Python 3.10+ and enable the Python launcher, then reopen PowerShell.
- **Chat says backend offline:** start the backend command in `INSTALLATION.md`; check `http://127.0.0.1:8000/api/health`.
- **Ollama unavailable:** start Ollama locally. Task and memory endpoints work without it; chat reports that the model service is unavailable.
- **Model missing:** install a model through Ollama and use its exact name for `GOPALUH_MODEL`.
- **Frontend dependencies fail to install:** verify Node.js and npm are installed and retry from `desktop`.
