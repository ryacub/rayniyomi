from __future__ import annotations

import unittest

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


if __name__ == "__main__":
    unittest.main()
