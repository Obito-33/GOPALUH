import importlib
import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
from fastapi.testclient import TestClient
from starlette.requests import Request
from fastapi import HTTPException


class ApiTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.temp = tempfile.TemporaryDirectory()
        cls.db_path = str(Path(cls.temp.name) / "api.sqlite3")
        cls.workspace = str(Path(cls.temp.name) / "workspace")
        Path(cls.workspace).mkdir()
        cls.env = patch.dict(os.environ, {"GOPALUH_DB": cls.db_path, "GOPALUH_WORKSPACE": cls.workspace}, clear=False)
        cls.env.start()
        cls.api = importlib.import_module("gopaluh.api")
        cls.client = TestClient(cls.api.app)

    @classmethod
    def tearDownClass(cls):
        cls.client.close()
        cls.env.stop()
        cls.temp.cleanup()

    def test_health_models_and_local_task_memory_routes(self):
        with patch.object(self.api.router, "models", return_value=["qwen2.5:3b"]):
            response = self.client.get("/api/health")
        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json()["models"], ["qwen2.5:3b"])
        memory = self.client.post("/api/memories", json={"content":"Tamil preferred","category":"preference"})
        self.assertEqual(memory.status_code, 200)
        self.assertEqual(self.client.get("/api/memories?q=Tamil").json()[0]["content"], "Tamil preferred")
        revised = self.client.put("/api/memories/" + memory.json()["id"], json={"content":"Spoken Tamil preferred","category":"preference"})
        self.assertEqual(revised.status_code, 200)
        self.assertEqual(self.client.get("/api/memories/export").json()[0]["content"], "Spoken Tamil preferred")
        task = self.client.post("/api/tasks", json={"description":"Summarize my project"})
        self.assertEqual(task.status_code, 200)
        self.assertEqual(self.client.get("/api/tasks/" + task.json()["id"]).json()["status"], "CREATED")

    def test_chat_persists_only_successful_local_reply(self):
        with patch.object(self.api.router, "chat", return_value="வணக்கம்"):
            response = self.client.post("/api/chat", json={"message":"வணக்கம்"})
        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json()["response"], "வணக்கம்")
        self.assertEqual(self.client.get("/api/conversation").json()[-2:], [
            {"role":"user", "content":"வணக்கம்"}, {"role":"assistant", "content":"வணக்கம்"}
        ])

    def test_model_unavailable_is_explicit_service_unavailable(self):
        with patch.object(self.api.router, "chat", side_effect=RuntimeError("Ollama unavailable")):
            response = self.client.post("/api/chat", json={"message":"Hello"})
        self.assertEqual(response.status_code, 503)
        self.assertIn("Ollama unavailable", response.json()["detail"])

    def test_hud_completion_stream_uses_local_chat(self):
        with patch.object(self.api.router, "chat", return_value="வணக்கம்") as model:
            response = self.client.post("/v1/chat/completions", json={
                "messages": [{"role": "user", "content": "Hello"}], "stream": True,
            })
        self.assertEqual(response.status_code, 200)
        self.assertIn('"content": "வணக்கம்"', response.text)
        self.assertIn("data: [DONE]", response.text)
        self.assertEqual(model.call_args.args[0][-1]["content"], "Hello")

    def test_hud_completion_requires_user_message(self):
        response = self.client.post("/v1/chat/completions", json={"messages": [{"role": "system", "content": "Hello"}]})
        self.assertEqual(response.status_code, 400)

    def test_voice_upload_rejects_unsupported_format_before_model_use(self):
        response = self.client.post("/api/voice/transcribe", files={"file": ("not-audio.txt", b"plain text", "text/plain")})
        self.assertEqual(response.status_code, 415)

    def test_local_speech_output_returns_wav(self):
        with patch("gopaluh.tts.synthesize", return_value=b"RIFF" + b"0" * 40 + b"WAVE"):
            response = self.client.post("/api/voice/speak", json={"text":"வணக்கம்"})
        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.headers["content-type"], "audio/wav")
        self.assertEqual(response.headers["x-gopaluh-voice"], "local-piper-ta-IN")

    def test_remote_access_without_token_is_blocked(self):
        request = Request({"type":"http", "method":"GET", "path":"/", "headers":[], "client":("192.0.2.10", 1234), "server":("192.0.2.1", 8000), "scheme":"http"})
        with patch.dict(os.environ, {"GOPALUH_API_TOKEN":""}):
            with self.assertRaises(HTTPException) as raised:
                self.api.require_auth(request)
        self.assertEqual(raised.exception.status_code, 503)

    def test_remote_access_accepts_configured_bearer_token(self):
        request = Request({"type":"http", "method":"GET", "path":"/", "headers":[], "client":("192.0.2.10", 1234), "server":("192.0.2.1", 8000), "scheme":"http"})
        with patch.dict(os.environ, {"GOPALUH_API_TOKEN":"test-secret"}):
            self.assertTrue(self.api.require_auth(request, "Bearer test-secret"))
            with self.assertRaises(HTTPException) as raised:
                self.api.require_auth(request, "Bearer wrong")
        self.assertEqual(raised.exception.status_code, 401)


if __name__ == "__main__": unittest.main()
