from gopaluh import tts


def test_default_tamil_piper_voice_is_male():
    assert tts.VOICE_NAME == "ta_IN-rasa_male-medium"


def test_voice_directory_can_be_overridden(tmp_path, monkeypatch):
    monkeypatch.setenv("GOPALUH_PIPER_DIR", str(tmp_path))
    assert tts.voice_directory() == tmp_path
