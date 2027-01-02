# AI models

The first model adapter targets Ollama at `http://127.0.0.1:11434`. Set `GOPALUH_OLLAMA_URL` for a different local compatible Ollama URL and optionally set `GOPALUH_MODEL` to a model name returned by Ollama. The router checks availability before generation and does not claim success when the service is unavailable.

Model downloads and local inference are optional and run on the user's machine. No paid cloud API is required. Optional OpenRouter calls require explicit `GOPALUH_ALLOW_FREE_CLOUD=true`, an API key, and a live catalog entry with zero prompt and completion price; a paid model is never selected as fallback.

Set `GOPALUH_FALLBACK_MODEL` to the name of a second installed Ollama model to
try it when the selected local model is missing, fails, or returns no text.
The same model is never tried twice. Leave the variable unset to retain the
single-model behavior.

For voice input, the optional faster-whisper multilingual model runs CPU/int8 by default. PyAV is constrained below 19 because faster-whisper 1.2.1 currently calls an argument removed by PyAV 19. For Tamil speech output, optional Piper uses the CC-BY-4.0 [Rasa Tamil voice](https://huggingface.co/tinisoft/piper-ta_IN-rasa_female-medium); install and download it with `VOICE_SETUP.md`.

Hardware performance depends on model size, quantization, context length, and available GPU memory; choose a compact Ollama model for a 6 GB laptop GPU. OpenAI-compatible endpoint routing, resource unloading, context controls, and automatic CPU/GPU selection are not yet implemented.
