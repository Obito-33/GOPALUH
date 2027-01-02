"""Explicit one-time download of the CC-BY Tamil Piper voice model."""
from huggingface_hub import hf_hub_download
from pathlib import Path
import os

repo = "tinisoft/piper-ta_IN-rasa_male-medium"
name = "ta_IN-rasa_male-medium"
root = Path(os.getenv("GOPALUH_PIPER_DIR") or (Path(os.getenv("LOCALAPPDATA") or Path.home()) / "GOPALUH" / "models" / "voice"))
root.mkdir(parents=True, exist_ok=True)
for filename in (f"{name}.onnx", f"{name}.onnx.json"):
    path = hf_hub_download(repo_id=repo, filename=filename, local_dir=root)
    print(f"Installed {filename}: {path}")
