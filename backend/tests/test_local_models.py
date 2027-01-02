import io
import json
import os
import unittest
from unittest.mock import patch
from urllib.error import URLError

from gopaluh.core import ModelRouter


class LocalModelTests(unittest.TestCase):
    def test_uses_configured_fallback_when_primary_fails(self):
        router = ModelRouter("http://localhost:11434")
        seen = []

        def respond(request, timeout):
            model = json.loads(request.data)["model"]
            seen.append(model)
            if model == "primary":
                raise URLError("unavailable")
            return io.BytesIO(b'{"message":{"content":"hello"}}')

        with patch.dict(os.environ, {"GOPALUH_FALLBACK_MODEL": "backup"}, clear=True), \
             patch.object(router, "models", return_value=["primary", "backup"]), \
             patch("gopaluh.core.urlopen", side_effect=respond):
            self.assertEqual(router.chat([{"role": "user", "content": "hi"}], "primary"), "hello")
        self.assertEqual(seen, ["primary", "backup"])

    def test_does_not_retry_same_model(self):
        router = ModelRouter("http://localhost:11434")
        with patch.dict(os.environ, {"GOPALUH_FALLBACK_MODEL": "primary"}, clear=True), \
             patch.object(router, "models", return_value=["primary"]), \
             patch("gopaluh.core.urlopen", side_effect=URLError("unavailable")) as request:
            with self.assertRaises(RuntimeError):
                router.chat([], "primary")
        self.assertEqual(request.call_count, 1)

    def test_uses_installed_fallback_for_missing_primary(self):
        router = ModelRouter("http://localhost:11434")
        with patch.dict(os.environ, {"GOPALUH_FALLBACK_MODEL": "backup"}, clear=True), \
             patch.object(router, "models", return_value=["backup"]), \
             patch("gopaluh.core.urlopen", return_value=io.BytesIO(b'{"message":{"content":"ok"}}')):
            self.assertEqual(router.chat([], "missing"), "ok")
