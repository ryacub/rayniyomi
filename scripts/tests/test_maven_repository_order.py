from __future__ import annotations

import subprocess
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]
MIRROR = "https://maven-central.storage-download.googleapis.com/maven2/"
CENTRAL = "mavenCentral()"
GOOGLE = "google()"


def gradle_files() -> list[str]:
    output = subprocess.run(
        ["git", "ls-files", "*.gradle.kts"],
        cwd=ROOT,
        check=True,
        capture_output=True,
        text=True,
    ).stdout
    return output.splitlines()


def repository_blocks(text: str) -> list[str]:
    blocks = []
    start = text.find("repositories {")
    while start != -1:
        depth = 0
        for end in range(text.index("{", start), len(text)):
            if text[end] == "{":
                depth += 1
            elif text[end] == "}":
                depth -= 1
                if depth == 0:
                    break
        blocks.append(text[start : end + 1])
        start = text.find("repositories {", end)
    return blocks


def central_blocks() -> list[tuple[str, str]]:
    return [
        (path, block)
        for path in gradle_files()
        for block in repository_blocks((ROOT / path).read_text(encoding="utf-8"))
        if CENTRAL in block
    ]


class MavenRepositoryOrderTest(unittest.TestCase):
    def test_every_central_block_lists_mirror_first(self) -> None:
        for path, block in central_blocks():
            with self.subTest(path=path, block=block):
                self.assertIn(MIRROR, block)
                self.assertLess(block.index(MIRROR), block.index(CENTRAL))

    def test_google_before_mirror(self) -> None:
        for path, block in central_blocks():
            with self.subTest(path=path, block=block):
                self.assertIn(MIRROR, block)
                self.assertIn(GOOGLE, block)
                self.assertLess(block.index(GOOGLE), block.index(MIRROR))

    def test_found_expected_blocks(self) -> None:
        self.assertGreaterEqual(len(central_blocks()), 3)


if __name__ == "__main__":
    unittest.main()
