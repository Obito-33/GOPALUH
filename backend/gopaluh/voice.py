"""Optional local speech-to-text using faster-whisper.

The model runs on CPU/int8 by default to avoid unexpectedly consuming GPU memory.
Set GOPALUH_WHISPER_MODEL to tiny, base, or another installed multilingual model.
"""
from __future__ import annotations

import os
import threading
from pathlib import Path
from typing import Any

_model: Any = None
_model_name: str | None = None
_lock = threading.Lock()
_inference_lock = threading.Lock()


def _get_model():
    global _model, _model_name
    try:
        from faster_whisper import WhisperModel
    except ImportError as exc:
        raise ImportError("faster-whisper is not installed") from exc
    name = os.getenv("GOPALUH_WHISPER_MODEL", "base")
    with _lock:
        if _model is None or _model_name != name:
            _model = WhisperModel(name, device="cpu", compute_type="int8")
            _model_name = name
    return _model, name


def transcribe_file(path: str, language: str | None = None) -> dict[str, str]:
    if not Path(path).is_file():
        raise RuntimeError("Audio upload could not be read")
    model, name = _get_model()
    try:
        # Keep concurrent uploads from multiplying CPU/RAM use on laptop hardware.
        with _inference_lock:
            segments, info = model.transcribe(
                path,
                language=language,
                beam_size=1,
                vad_filter=True,
                condition_on_previous_text=False,
            )
            text = " ".join(segment.text.strip() for segment in segments).strip()
    except Exception as exc:
        raise RuntimeError(f"Local transcription failed: {exc}") from exc
    if not text:
        raise RuntimeError("No speech was detected in the recording")
    return {"text": text, "language": info.language, "model": name, "device": "cpu"}
