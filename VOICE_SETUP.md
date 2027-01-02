# Local voice setup

GOPALUH now has a local audio transcription API. It does not stream audio to a hosted speech service.

## Install

From the repository root in PowerShell:

```powershell
$env:PYTHONPATH = "backend"
python -m pip install -r backend\requirements.txt
python -m pip install -r backend\voice-requirements.txt
```

The first transcription downloads the selected Whisper model into the local model cache. This is a one-time download; subsequent transcription runs locally. The default is the multilingual `base` model. For a lower-resource PC, use:

```powershell
$env:GOPALUH_WHISPER_MODEL = "tiny"
```

The transcription engine intentionally uses CPU/int8 by default so it does not unexpectedly occupy the RTX 3050's VRAM. Tamil and English are supported by the multilingual model; Tanglish is recognized as spoken language, but spelling and code-switching accuracy can vary. A tiny model minimizes memory use; `base` generally gives better recognition at higher CPU/RAM cost.

## API

`POST /api/voice/transcribe` accepts multipart form data:
- `file`: wav, mp3, m4a, webm, ogg, flac, or mp4 audio (maximum 20 MB)
- `language`: optional `ta`, `en`, or `auto`

If the optional engine is not installed, the endpoint returns HTTP 503 with installation guidance. Microphone capture must be initiated by the user and the browser will show its permission indicator. Recordings are processed by the local backend and temporary upload files are deleted after transcription.

## Local Tamil speech output

Install the voice dependencies and download the model explicitly:

```powershell
python -m pip install -r backend\voice-requirements.txt
python scripts\download_tamil_voice.py
```

The selected Piper voice is [`tinisoft/piper-ta_IN-rasa_male-medium`](https://huggingface.co/tinisoft/piper-ta_IN-rasa_male-medium), trained on the male speaker of AI4Bharat Rasa and published under CC-BY-4.0. The model files are stored under `%LOCALAPPDATA%\GOPALUH\models\voice`; no audio text is sent to a hosted service. The desktop UI plays generated WAV audio from the local backend. Voice quality/prosody is model-dependent and should be reviewed by Tamil speakers before treating it as polished Modern Spoken Tamil. Tanglish pronunciation may vary.

To test the endpoint, start FastAPI and send JSON `{ "text": "வணக்கம், எப்படி இருக்கிறீர்கள்?" }` to `POST /api/voice/speak`. The response is `audio/wav`.
