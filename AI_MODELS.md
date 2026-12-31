# AI models

The first model adapter targets Ollama at `http://127.0.0.1:11434`. Set `GOPALUH_OLLAMA_URL` for a different local compatible Ollama URL and optionally set `GOPALUH_MODEL` to a model name returned by Ollama. The router checks availability before generation and does not claim success when the service is unavailable.

Model downloads and local inference are optional and run on the user's machine. No paid cloud API is required or configured. Hardware performance depends on model size, quantization, context length, and available GPU memory; choose a compact model for a 6 GB laptop GPU. OpenAI-compatible endpoint routing, resource unloading, context controls, and automatic CPU/GPU selection are not yet implemented.
