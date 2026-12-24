from __future__ import annotations

import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


SCRIPT = Path(__file__).resolve().parents[1] / "finalize_changelog_release.py"
DATE = "2026-02-03"

OLD_SECTION = """\
## [1.0.1] - 2026-01-01

### Added
- old entry
"""

TAG_BODY = """\
### Added

- first released entry (#1).

### Fixed

- second released entry (#2).
  It has a second line.

### CI"""

MAIN_BODY = """\
### Added

- first released entry (#1).
- later entry under an existing heading (#3).

### Fixed

- second released entry (#2).
  It has a second line.

### Improved

- later entry under a new heading (#4).

### CI"""

LATER_BODY = """\
### Added

- later entry under an existing heading (#3).

### Fixed

### Improved

- later entry under a new heading (#4).

### CI"""


def changelog(unreleased: str, sections: str = OLD_SECTION) -> str:
    return f"# Changelog\n\n## Unreleased\n\n{unreleased}\n\n\n{sections}"


def released(version: str, body: str, date: str = DATE) -> str:
    return f"## [{version}] - {date}\n\n{body}\n\n\n{OLD_SECTION}"


class FinalizeChangelogReleaseTest(unittest.TestCase):
    def _finalize(self, target: str, tag: str | None = None, version: str = "1.0.2") -> str:
        with tempfile.TemporaryDirectory() as tmp:
            target_file = Path(tmp) / "CHANGELOG.md"
            target_file.write_text(target, encoding="utf-8")
            command = [sys.executable, str(SCRIPT), version, "--date", DATE, "--file", str(target_file)]
            if tag is not None:
                tag_file = Path(tmp) / "released.md"
                tag_file.write_text(tag, encoding="utf-8")
                command += ["--released-changelog", str(tag_file)]
            result = subprocess.run(command, capture_output=True, text=True, check=False)
            self.assertEqual(0, result.returncode, result.stderr)
            return target_file.read_text(encoding="utf-8")

    def test_without_the_option_every_entry_moves(self) -> None:
        self.assertEqual(
            changelog("### Added\n\n### Fixed\n\n### Improved\n\n### CI", released("1.0.2", MAIN_BODY)),
            self._finalize(changelog(MAIN_BODY)),
        )

    def test_only_entries_of_the_tag_move(self) -> None:
        self.assertEqual(
            changelog(LATER_BODY, released("1.0.2", TAG_BODY)),
            self._finalize(changelog(MAIN_BODY), tag=changelog(TAG_BODY)),
        )

    def test_an_entry_with_only_one_equal_line_stays_whole(self) -> None:
        edited = TAG_BODY.replace("  It has a second line.", "  An edit after the tag.")
        self.assertEqual(
            changelog(
                "### Added\n\n### Fixed\n\n- second released entry (#2).\n  An edit after the tag.\n\n### CI",
                released("1.0.2", TAG_BODY),
            ),
            self._finalize(changelog(edited), tag=changelog(TAG_BODY)),
        )

    def test_the_version_section_of_the_tag_is_the_released_body(self) -> None:
        tag = changelog(
            "### Added\n\n- later entry under an existing heading (#3).",
            released("1.0.2", TAG_BODY, date="2026-02-01"),
        )
        self.assertEqual(
            changelog(LATER_BODY, released("1.0.2", TAG_BODY)),
            self._finalize(changelog(MAIN_BODY), tag=tag),
        )

    def test_nothing_changes_when_the_target_has_the_version(self) -> None:
        target = changelog(LATER_BODY, released("1.0.2", TAG_BODY))
        self.assertEqual(target, self._finalize(target, tag=changelog(TAG_BODY)))

    def test_the_next_version_has_the_entries_of_a_rejected_version(self) -> None:
        # 1.0.2 had TAG_BODY and was rejected, so nothing ran on main for it.
        self.assertEqual(
            changelog("### Added\n\n### Fixed\n\n### Improved\n\n### CI", released("1.0.3", MAIN_BODY)),
            self._finalize(changelog(MAIN_BODY), tag=changelog(MAIN_BODY), version="1.0.3"),
        )

    def test_empty_bodies_get_the_default_text(self) -> None:
        self.assertEqual(
            changelog(
                "### Added\n\n### Fixed\n\n### Changed\n\n### CI\n\n### Other",
                released("1.0.2", "### Other\n\n- No user-facing changes."),
            ),
            self._finalize(changelog(""), tag=changelog("")),
        )


if __name__ == "__main__":
    unittest.main()
