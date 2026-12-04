#!/usr/bin/env python3
"""Validate a PR title and body against the repository's PR policy (CI job validate-pr).

Run locally before opening a PR:
  python3 scripts/check_pr_text.py --title "fix: short summary (R123)" --body-file body.md
"""

from __future__ import annotations

import argparse
import os
import re
import sys
from pathlib import Path

TITLE_PREFIX = r"^(feat|fix|docs|chore|refactor|test|build|ci|perf|revert)(\([^)]+\))?:\s"
MAINTAINER_TITLE = re.compile(TITLE_PREFIX + r".+\(R\d+\)$", re.I)
CONTRIBUTOR_TITLE = re.compile(TITLE_PREFIX + r".+$", re.I)
MAINTAINER_ASSOCIATIONS = {"OWNER", "MEMBER", "COLLABORATOR"}
MARKERS = re.compile(r"\b(wip|dnm|do not merge)\b", re.I)
REQUIRED_SECTIONS = ("## Objective", "## Scope", "## Verification", "## Risk", "## Release Notes")
CLOSES = re.compile(
    r"\b(close[sd]?|fix(e[sd])?|resolve[sd]?)\s+((?:[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+)?#\d+"
    r"|https?://github\.com/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+/issues/\d+)\b",
    re.I,
)
HIGH_RISK = re.compile(r"\b(Priority:\s*P0|Risk\s*Tier:\s*T3)\b", re.I)


def errors(title: str, body: str, author_association: str = "") -> list[str]:
    association = author_association.strip()
    use_full_policy = not association or association in MAINTAINER_ASSOCIATIONS
    found = []
    if use_full_policy:
        if not MAINTAINER_TITLE.match(title):
            found.append("Title must be a Conventional Commit ending in the ticket ID, e.g. `fix: short summary (R123)`.")
    elif not CONTRIBUTOR_TITLE.match(title):
        found.append("Title must be a Conventional Commit, e.g. `fix: short summary`.")
    if MARKERS.search(title):
        found.append("Title cannot contain WIP/DNM markers.")
    body = re.sub(r"<!--[\s\S]*?-->", "", body).strip()
    if len(body) < 50:
        found.append("Description is too short. Use .github/pull_request_template.md.")
    if not use_full_policy:
        return found

    found += [f"Description is missing required section: {s}" for s in REQUIRED_SECTIONS if s not in body]
    if not CLOSES.search(body):
        found.append("Description must close an issue, e.g. `Closes #123`.")
    if HIGH_RISK.search(body):
        rollback = body.split("## Rollback", 1)[1].split("##", 1)[0].strip() if "## Rollback" in body else ""
        if len(rollback) < 20 or "How to safely disable or revert" in rollback:
            found.append("P0 or T3 PRs need concrete rollback notes under ## Rollback.")
    return found


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--title", default=os.environ.get("PR_TITLE", ""))
    parser.add_argument("--body-file", type=Path)
    args = parser.parse_args(argv)
    body = args.body_file.read_text(encoding="utf-8") if args.body_file else os.environ.get("PR_BODY", "")
    found = errors(args.title, body, os.environ.get("PR_AUTHOR_ASSOCIATION", ""))
    for error in found:
        print(f"- {error}")
    if not found:
        print("PR policy checks passed.")
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main())
