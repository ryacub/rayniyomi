from __future__ import annotations

import os
import subprocess
import sys
import unittest
from pathlib import Path

from scripts.check_pr_text import errors

BODY = """## Objective
- x
## Scope
- x
## Verification
- ran tests
## Risk
- low
## Release Notes
- none, internal
Closes #12
"""

CHECKER = Path(__file__).resolve().parents[1] / "check_pr_text.py"
SHORT_TITLE = "fix: short summary"
CONTRIBUTOR_BODY = "The source list now reloads after settings change."


class PrTextTest(unittest.TestCase):
    def test_accepts_policy_compliant_pr(self) -> None:
        self.assertEqual([], errors("fix: short summary (R123)", BODY))

    def test_rejects_title_without_ticket(self) -> None:
        self.assertTrue(any("Title" in e for e in errors("fix: short summary", BODY)))

    def test_rejects_missing_section_and_issue(self) -> None:
        found = errors("fix: x (R1)", BODY.replace("## Risk", "").replace("Closes #12", ""))
        self.assertTrue(any("## Risk" in e for e in found))
        self.assertTrue(any("close an issue" in e for e in found))

    def test_high_risk_needs_rollback(self) -> None:
        found = errors("fix: x (R1)", BODY + "Risk Tier: T3\n## Rollback\n- How to safely disable or revert\n")
        self.assertTrue(any("rollback" in e for e in found))

    def check_pr(self, association: str | None, title: str, body: str) -> subprocess.CompletedProcess[str]:
        env = os.environ.copy()
        env.pop("PR_AUTHOR_ASSOCIATION", None)
        if association is not None:
            env["PR_AUTHOR_ASSOCIATION"] = association
        env.update(PR_TITLE=title, PR_BODY=body)
        return subprocess.run([sys.executable, str(CHECKER)], env=env, capture_output=True, text=True, check=False)

    def test_outside_pr_accepts_short_policy(self) -> None:
        for association in ("CONTRIBUTOR", "FIRST_TIME_CONTRIBUTOR", "NONE"):
            with self.subTest(association=association):
                result = self.check_pr(association, SHORT_TITLE, CONTRIBUTOR_BODY)
                self.assertEqual(0, result.returncode, result.stdout + result.stderr)

    def test_full_policy_requires_ticket_id(self) -> None:
        for association in ("OWNER", "MEMBER", "COLLABORATOR", None, ""):
            with self.subTest(association=association):
                result = self.check_pr(association, SHORT_TITLE, BODY)
                self.assertEqual(1, result.returncode)
                self.assertIn("ending in the ticket ID", result.stdout)

    def test_outside_pr_rejects_invalid_title_or_body(self) -> None:
        cases = (
            ("Short summary", CONTRIBUTOR_BODY, "Title must be a Conventional Commit"),
            ("fix: WIP summary", CONTRIBUTOR_BODY, "WIP/DNM markers"),
            ("fix: DNM summary", CONTRIBUTOR_BODY, "WIP/DNM markers"),
            ("fix: Do Not Merge", CONTRIBUTOR_BODY, "WIP/DNM markers"),
            (SHORT_TITLE, "", "Description is too short"),
            (SHORT_TITLE, f" <!-- {CONTRIBUTOR_BODY} --> {CONTRIBUTOR_BODY[:-1]} ", "Description is too short"),
        )
        for title, body, message in cases:
            with self.subTest(title=title, body=body):
                result = self.check_pr("CONTRIBUTOR", title, body)
                self.assertEqual(1, result.returncode)
                self.assertIn(message, result.stdout)


if __name__ == "__main__":
    unittest.main()
