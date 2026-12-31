import tempfile
import unittest
from pathlib import Path
from gopaluh.core import Store, Workspace, PermissionGate, ToolRegistry
from gopaluh.agents import TaskRunner

class FakeRouter:
    def __init__(self, answer): self.answer = answer
    def chat(self, *_args): return self.answer

class CancellingRouter:
    def __init__(self, runner, task_id): self.runner, self.task_id = runner, task_id
    def chat(self, *_args):
        self.runner.cancel(self.task_id)
        return '{"summary":"late response","tool":null}'

class CoreTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)
        self.store = Store(self.root / "db.sqlite")
        self.workspace = Workspace(self.root / "workspace")
        self.workspace.root.mkdir()
        self.gate = PermissionGate()
        self.tools = ToolRegistry(self.store, self.workspace, self.gate)

    def tearDown(self): self.temp.cleanup()

    def test_memory_deduplicates_and_refuses_credential(self):
        a = self.store.memory_add("I prefer Tamil", "preference")
        b = self.store.memory_add("I prefer Tamil", "preference")
        self.assertEqual(a["id"], b["id"])
        with self.assertRaises(ValueError): self.store.memory_add("my password is example")

    def test_task_progress_and_terminal_state(self):
        task = self.store.task_create("sample")
        self.store.task_update(task["id"], "PLANNING", 10, "planned")
        self.store.task_update(task["id"], "COMPLETED", 100, "verified")
        with self.assertRaises(ValueError): self.store.task_update(task["id"], "EXECUTING", 40)

    def test_workspace_boundary_and_no_overwrite(self):
        with self.assertRaises(PermissionError): self.workspace.resolve("../outside")
        path = self.workspace.write_text("ok.txt", "hello")
        self.assertEqual(path.read_text(), "hello")
        with self.assertRaises(FileExistsError): self.workspace.write_text("ok.txt", "overwrite")

    def test_create_requires_single_use_approval_and_verifies(self):
        pending = self.tools.run("workspace_create", {"path":"a.txt", "content":"Tamil"})
        self.assertTrue(pending["approval_required"])
        done = self.tools.run("workspace_create", {"path":"a.txt", "content":"Tamil"}, pending["approval"])
        self.assertTrue(done["verified"])
        reused = self.tools.run("workspace_create", {"path":"a.txt", "content":"x"}, pending["approval"])
        self.assertTrue(reused["approval_required"])
        self.assertEqual((self.workspace.root / "a.txt").read_text(), "Tamil")

    def test_agent_completes_only_after_nonempty_plan_result(self):
        task = self.store.task_create("Find a remembered preference")
        runner = TaskRunner(self.store, FakeRouter('{"summary":"Preference found","tool":{"name":"memory_search","args":{"query":"Tamil"}}}'), self.tools)
        self.store.memory_add("Tamil is preferred")
        result = runner.execute(task["id"])
        self.assertEqual(result["status"], "COMPLETED")
        self.assertEqual(result["progress"], 100)
        self.assertIn("Tamil is preferred", result["logs"][-1]["message"])

    def test_agent_invalid_plan_fails_instead_of_claiming_success(self):
        task = self.store.task_create("Do work")
        runner = TaskRunner(self.store, FakeRouter("not json"), self.tools)
        result = runner.execute(task["id"])
        self.assertEqual(result["status"], "FAILED")
        self.assertIn("invalid JSON", result["error"])

    def test_agent_cancellation_remains_terminal_after_model_returns(self):
        task = self.store.task_create("Cancel me")
        runner = TaskRunner(self.store, None, self.tools)
        runner.router = CancellingRouter(runner, task["id"])
        result = runner.execute(task["id"])
        self.assertEqual(result["status"], "CANCELLED")

if __name__ == "__main__": unittest.main()
