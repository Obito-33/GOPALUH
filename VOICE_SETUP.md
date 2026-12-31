# Local voice setup

GOPALUH now has a local audio transcription API. It does not stream audio to a hosted speech service.

## Install

From the repository root in PowerShell:

```powershell
$env:PYTHONPATH = "backend"
python -m pip install -r backend\requirements.txt
python -m pip install "faster-whisper>=1.0"
```

The first transcription downloads the selected Whisper model into the local model cache. This is a one-time download; subsequent transcription runs locally. The default is the multilingual `base` model. For a lower-resource PC, use:

```powershell
$env:GOPALUH_WHISPER_MODEL = "tiny"
```

The transcription engine intentionally uses CPU/int8 by default so it does not unexpectedly occupy the RTX 3050's VRAM. Tamil and English are supported by the multilingual model; Tanglish is recognized as spoken language, but spelling and code-switching accuracy can vary.

## API

`POST /api/voice/transcribe` accepts multipart form data:
- `file`: wav, mp3, m4a, webm, ogg, flac, or mp4 audio (maximum 20 MB)
- `language`: optional `ta`, `en`, or `auto`

If the optional engine is not installed, the endpoint returns HTTP 503 with installation guidance. Microphone capture must be initiated by the user and the browser will show its permission indicator. Recordings are processed by the local backend and temporary upload files are deleted after transcription.

## Speech output

The desktop browser can use its installed operating-system speech voices through the Web Speech API. Voice availability and Tamil pronunciation depend on voices installed in Windows; GOPALUH does not download or upload speech output.
