# Architecture

- `backend/gopaluh/api.py`: local HTTP endpoints and request validation.
- `backend/gopaluh/core.py`: SQLite persistence, explicit task lifecycle, memory rules, Ollama model selection, and registered-workspace path checks.
- `desktop`: React and TypeScript chat interface served by Vite.
- SQLite data is stored under `data/` by default and excluded from Git.

The service binds to loopback in documented startup commands. The model router checks the locally installed Ollama model list before sending requests and reports missing models and connection failures. No automatic cloud routing exists. Tasks currently record state and cancellation; no task runner or agent execution is wired in this foundation.
