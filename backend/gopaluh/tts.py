"""Optional fully local Tamil Piper speech synthesis."""
from __future__ import annotations

import os
import threading
import wave
from io import BytesIO
from pathlib import Path
from typing import Any

VOICE_NAME = "ta_IN-rasa_female-medium"
_voice: Any = None
_voice_lock = threading.Lock()
_synthesis_lock = threading.Lock()


def voice_directory() -> Path:
    root = os.getenv("LOCALAPPDATA") or str(Path.home())
    return Path(os.getenv("GOPALUH_PIPER_DIR", str(Path(root) / "GOPALUH" / "models" / "voice")))


def _get_voice():
    global _voice
    try:
        from piper_tts import PiperVoice
    except ImportError as exc:
        raise RuntimeError("Piper TTS is not installed. Install backend\\voice-requirements.txt") from exc
    model = voice_directory() / f"{VOICE_NAME}.onnx"
    config = voice_directory() / f"{VOICE_NAME}.onnx.json"
    if not model.is_file() or not config.is_file():
        raise RuntimeError(f"Tamil Piper voice files are missing. Run scripts\\download_tamil_voice.py (expected {model})")
    with _voice_lock:
        if _voice is None:
            try:
                _voice = PiperVoice.load(model, config_path=config, use_cuda=False)
            except Exception as exc:
                raise RuntimeError(f"Could not load the local Tamil Piper voice: {exc}") from exc
    return _voice


def synthesize(text: str) -> bytes:
    text = text.strip()
    if not text: raise ValueError("Text must not be empty")
    if len(text) > 3000: raise ValueError("Text must be 3000 characters or fewer")
    voice = _get_voice()
    output = BytesIO()
    try:
        # Piper/ONNX can otherwise overlap inference and multiply memory use.
        with _synthesis_lock:
            with wave.open(output, "wb") as wav_file:
                voice.synthesize_wav(text, wav_file)
    except Exception as exc:
        raise RuntimeError(f"Local Tamil speech synthesis failed: {exc}") from exc
    data = output.getvalue()
    if len(data) <= 44: raise RuntimeError("Piper returned an empty WAV recording")
    return data
