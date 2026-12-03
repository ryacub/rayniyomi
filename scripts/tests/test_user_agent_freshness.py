from __future__ import annotations

import contextlib
import io
import json
import tempfile
import unittest
from pathlib import Path

from scripts.check_user_agent_freshness import SOURCE, main, shipped_major


class UserAgentFreshnessTest(unittest.TestCase):
    def _run(self, stable: str) -> int:
        with tempfile.TemporaryDirectory() as tmp:
            feed = Path(tmp) / "feed.json"
            feed.write_text(json.dumps([{"version": stable}]), encoding="utf-8")
            with contextlib.redirect_stdout(io.StringIO()):
                return main(["--feed-file", str(feed)])

    def test_repository_default_has_a_reduced_chrome_token(self) -> None:
        root = Path(__file__).resolve().parents[2]
        self.assertGreater(shipped_major((root / SOURCE).read_text(encoding="utf-8")), 100)

    def test_passes_within_two_majors(self) -> None:
        shipped = shipped_major((Path(__file__).resolve().parents[2] / SOURCE).read_text(encoding="utf-8"))
        self.assertEqual(0, self._run(f"{shipped + 2}.0.7000.1"))

    def test_fails_three_majors_behind(self) -> None:
        shipped = shipped_major((Path(__file__).resolve().parents[2] / SOURCE).read_text(encoding="utf-8"))
        self.assertEqual(1, self._run(f"{shipped + 3}.0.7000.1"))


if __name__ == "__main__":
    unittest.main()
