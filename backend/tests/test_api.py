import importlib
import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
from fastapi.testclient import TestClient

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

if __name__ == "__main__": unittest.main()
