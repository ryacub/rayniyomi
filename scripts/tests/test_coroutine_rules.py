from __future__ import annotations

import contextlib
import io
import tempfile
import unittest
from pathlib import Path

from scripts.check_coroutine_rules import BASELINE, main

MODEL = "app/src/main/java/a/Model.kt"
TEST = "app/src/test/java/a/ModelTest.kt"


class CoroutineRulesTest(unittest.TestCase):
    def _run(self, files: dict[str, str], baseline: str = "") -> tuple[int, str]:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            for name, text in {**files, BASELINE.as_posix(): baseline}.items():
                (root / name).parent.mkdir(parents=True, exist_ok=True)
                (root / name).write_text(text, encoding="utf-8")
            out = io.StringIO()
            with contextlib.redirect_stdout(out):
                code = main(["--root", str(root)])
            return code, out.getvalue()

    def test_flags_bare_launch_in_class_with_injected_dispatcher(self) -> None:
        code, out = self._run({MODEL: "class M(private val io: CoroutineDispatcher = Dispatchers.IO) {\n"
                                      "  init { viewModelScope.launchIO { load() } }\n}\n"})
        self.assertEqual(1, code)
        self.assertIn("DISPATCHER", out)

    def test_flags_hard_coded_real_dispatcher(self) -> None:
        for call in ("viewModelScope.launch(Dispatchers.IO) { load() }", "withContext(Dispatchers.Default) { load() }",
                     "flow.flowOn(Dispatchers.IO)", "withIOContext { load() }"):
            with self.subTest(call=call):
                code, out = self._run({MODEL: "class M(private val io: CoroutineDispatcher = Dispatchers.IO) {\n"
                                              f"  fun f() {{ {call} }}\n}}\n"})
                self.assertEqual(1, code)
                self.assertIn("DISPATCHER", out)

    def test_accepts_main_launch_and_main_dispatcher(self) -> None:
        code, _ = self._run({MODEL: "class M(private val io: CoroutineDispatcher = Dispatchers.IO) {\n"
                                    "  fun f() { screenModelScope.launch { snackbar.show() } }\n"
                                    "  fun g() { scope.launch(Dispatchers.Main) { show() } }\n}\n"})
        self.assertEqual(0, code)

    def test_accepts_launch_with_injected_dispatcher(self) -> None:
        code, _ = self._run({MODEL: "class M(private val io: CoroutineDispatcher) {\n"
                                    "  init { viewModelScope.launch(io) { load() } }\n}\n"})
        self.assertEqual(0, code)

    def test_ignores_class_without_injected_dispatcher(self) -> None:
        code, _ = self._run({MODEL: "class M {\n  init { viewModelScope.launchIO { load() } }\n}\n"})
        self.assertEqual(0, code)

    def test_flags_thread_sleep_in_run_test_file(self) -> None:
        code, out = self._run({TEST: "fun t() = runTest {\n    Thread.sleep(10)\n}\n"})
        self.assertEqual(1, code)
        self.assertIn("SLEEP", out)

    def test_flags_wall_clock_wait_in_test(self) -> None:
        code, out = self._run({TEST: "fun t() {\n    val e = runBlocking { withTimeout(5_000) { m.events.first() } }\n}\n"})
        self.assertEqual(1, code)
        self.assertIn("WALLCLOCK", out)

    def test_ignores_comments(self) -> None:
        code, _ = self._run({TEST: "fun t() = runTest {\n    // Thread.sleep(10)\n}\n"})
        self.assertEqual(0, code)

    def test_baseline_covers_existing_site_and_reports_stale_entry(self) -> None:
        files = {TEST: "fun t() = runTest {\n    Thread.sleep(10)\n}\n"}
        self.assertEqual(0, self._run(files, f"SLEEP\t{TEST}\tThread.sleep(10)\n")[0])
        code, out = self._run({TEST: "fun t() = runTest { }\n"}, f"SLEEP\t{TEST}\tThread.sleep(10)\n")
        self.assertEqual(1, code)
        self.assertIn("STALE", out)

    def test_repository_passes(self) -> None:
        self.assertEqual(0, main([]))


if __name__ == "__main__":
    unittest.main()
