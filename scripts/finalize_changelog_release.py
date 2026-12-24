#!/usr/bin/env python3
"""
Finalize CHANGELOG.md for a tagged release by rolling Unreleased forward.

Behavior:
- If release section `## [<version>]` already exists: no-op.
- Move the first `## Unreleased` section body into `## [<version>] - <date>`.
- Recreate an empty `## Unreleased` template using existing subsection headings.
- With `--released-changelog`, move only the entries that the file of the tag gives to
  this version. Later entries stay in Unreleased.
"""

from __future__ import annotations

import argparse
import datetime as dt
import re
import sys
from pathlib import Path


DEFAULT_HEADINGS = [
    "### Added",
    "### Fixed",
    "### Changed",
    "### CI",
    "### Other",
]
ENTRY_OR_HEADING = re.compile(r"- |#{1,6} ")


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser()
    parser.add_argument("version", help="Release version, with or without leading 'v'")
    parser.add_argument(
        "--date",
        default=dt.date.today().isoformat(),
        help="Release date in YYYY-MM-DD format (default: today)",
    )
    parser.add_argument(
        "--file",
        default="CHANGELOG.md",
        help="Path to changelog file (default: CHANGELOG.md)",
    )
    parser.add_argument(
        "--released-changelog",
        default=None,
        help="Path to the CHANGELOG.md of the release tag. Only its entries move (default: move all)",
    )
    return parser.parse_args()


def find_section_end(lines: list[str], start: int) -> int:
    for i in range(start + 1, len(lines)):
        if lines[i].startswith("## "):
            return i
    return len(lines)


def find_unreleased_bounds(lines: list[str]) -> tuple[int, int]:
    for i, line in enumerate(lines):
        if line.strip() == "## Unreleased":
            return i, find_section_end(lines, i)
    raise ValueError("Could not find '## Unreleased' section.")


def find_version_start(lines: list[str], version: str) -> int | None:
    heading = re.compile(rf"## \[{re.escape(version)}\](?:\s|$)")
    return next((i for i, line in enumerate(lines) if heading.match(line)), None)


def read_released_body(lines: list[str], version: str) -> list[str]:
    """Return the version section of the tag's changelog, or its Unreleased body."""
    version_start = find_version_start(lines, version)
    if version_start is not None:
        return lines[version_start + 1 : find_section_end(lines, version_start)]
    start, end = find_unreleased_bounds(lines)
    return lines[start + 1 : end]


def find_entry_bounds(lines: list[str]) -> list[tuple[int, int]]:
    """Return the half-open line range of each `- ` entry with its continuation lines."""
    bounds: list[tuple[int, int]] = []
    for start, line in enumerate(lines):
        if not line.startswith("- "):
            continue
        end = start + 1
        while end < len(lines) and lines[end].strip() and not ENTRY_OR_HEADING.match(lines[end]):
            end += 1
        bounds.append((start, end))
    return bounds


def remove_released_entries(unreleased: list[str], released: list[str]) -> list[str]:
    released_entries = {tuple(released[start:end]) for start, end in find_entry_bounds(released)}
    remaining = list(unreleased)
    for start, end in reversed(find_entry_bounds(unreleased)):
        if tuple(unreleased[start:end]) in released_entries:
            del remaining[start:end]
    return remaining


def collapse_blank_lines(lines: list[str]) -> str:
    kept: list[str] = []
    for line in lines:
        if line.strip():
            kept.append(line)
        elif kept and kept[-1]:
            kept.append("")
    return "\n".join(kept).strip("\n")


def main() -> int:
    args = parse_args()
    version = args.version.lstrip("v")
    changelog_path = Path(args.file)
    lines = changelog_path.read_text(encoding="utf-8").splitlines()

    if find_version_start(lines, version) is not None:
        print(f"Version section [{version}] already exists; no changes.")
        return 0

    start, end = find_unreleased_bounds(lines)
    before = lines[:start]
    unreleased_body = lines[start + 1 : end]
    after = lines[end:]

    if args.released_changelog is None:
        released_body = unreleased_body
        remaining = "\n\n".join(line for line in unreleased_body if line.startswith("### "))
    else:
        released_lines = Path(args.released_changelog).read_text(encoding="utf-8").splitlines()
        released_body = read_released_body(released_lines, version)
        remaining = collapse_blank_lines(remove_released_entries(unreleased_body, released_body))

    unreleased_text = "## Unreleased\n\n" + (remaining or "\n\n".join(DEFAULT_HEADINGS)) + "\n"

    release_body = "\n".join(released_body).strip("\n")
    if not release_body:
        release_body = "### Other\n\n- No user-facing changes."
    release_text = f"## [{version}] - {args.date}\n\n{release_body}\n"

    before_text = "\n".join(before).rstrip("\n")
    after_text = "\n".join(after).lstrip("\n")
    pieces = [before_text, unreleased_text, release_text, after_text]
    new_text = "\n\n".join(p for p in pieces if p.strip()) + "\n"

    changelog_path.write_text(new_text, encoding="utf-8")
    print(f"Updated {changelog_path} for release {version} ({args.date}).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
