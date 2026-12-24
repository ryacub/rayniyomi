from __future__ import annotations

import re
import subprocess
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]
MIRROR = "https://maven-central.storage-download.googleapis.com/maven2/"
MIRROR_RE = re.compile(r'maven\s*\(\s*url\s*=\s*"' + re.escape(MIRROR) + '"')
CENTRAL_RE = re.compile(r"\bmavenCentral\s*[({]")
GOOGLE_RE = re.compile(r"\bgoogle\s*\(")
BLOCK_START_RE = re.compile(r"\brepositories\s*\{")
# `//` only starts a comment at line start or after whitespace, so `https://` is kept.
COMMENT_RE = re.compile(r"/\*.*?\*/|(?:^|(?<=\s))//[^\n]*", re.DOTALL | re.MULTILINE)


def gradle_files() -> list[str]:
    output = subprocess.run(
        ["git", "ls-files", "*.gradle.kts", "*.gradle"],
        cwd=ROOT,
        check=True,
        capture_output=True,
        text=True,
    ).stdout
    return output.splitlines()


def repository_blocks(text: str) -> list[str]:
    text = COMMENT_RE.sub("", text)
    blocks = []
    for match in BLOCK_START_RE.finditer(text):
        depth = 0
        for end in range(match.end() - 1, len(text)):
            if text[end] == "{":
                depth += 1
            elif text[end] == "}":
                depth -= 1
                if depth == 0:
                    break
        blocks.append(text[match.start() : end + 1])
    return blocks


def central_blocks() -> list[tuple[str, str]]:
    return [
        (path, block)
        for path in gradle_files()
        for block in repository_blocks((ROOT / path).read_text(encoding="utf-8"))
        if CENTRAL_RE.search(block)
    ]


def position(pattern: re.Pattern[str], block: str) -> int:
    match = pattern.search(block)
    return match.start() if match else -1


class MavenRepositoryOrderTest(unittest.TestCase):
    def test_every_central_block_lists_mirror_first(self) -> None:
        for path, block in central_blocks():
            with self.subTest(path=path, block=block):
                self.assertRegex(block, MIRROR_RE)
                self.assertLess(position(MIRROR_RE, block), position(CENTRAL_RE, block))

    def test_google_before_mirror(self) -> None:
        for path, block in central_blocks():
            with self.subTest(path=path, block=block):
                self.assertRegex(block, MIRROR_RE)
                self.assertRegex(block, GOOGLE_RE)
                self.assertLess(position(GOOGLE_RE, block), position(MIRROR_RE, block))

    def test_found_expected_blocks(self) -> None:
        self.assertGreaterEqual(len(central_blocks()), 3)

    def test_github_groups_resolve_exclusively_from_jitpack(self) -> None:
        verified = {
            "com.github.aniyomiorg",
            "com.github.Blatzar",
            "com.github.chrisbanes",
            "com.github.gpanther",
            "com.github.jmir1",
            "com.github.mihon",
            "com.github.mihonapp",
            "com.github.recloudstream.cloudstream",
            "com.github.requery",
            "com.github.tachiyomiorg",
            "com.github.TeamNewPipe",
            "com.github.teamnewpipe",
            "com.github.zhanghai.quickjs-java",
        }
        for path, block in central_blocks():
            with self.subTest(path=path, block=block):
                self.assertRegex(
                    block,
                    r'exclusiveContent\s*\{\s*forRepository\s*\{\s*'
                    r'maven\(url = "https://www\.jitpack\.io"\)\s*\}\s*'
                    r'filter\s*\{',
                )
                self.assertEqual(
                    verified,
                    set(re.findall(r'includeGroup\("([^"]+)"\)', block)),
                )
                self.assertNotRegex(block, r"includeGroupByRegex")
                self.assertNotIn("com.github.skydoves", block)

    def test_parser_ignores_comments_and_spacing(self) -> None:
        text = (
            "repositories{\n"
            f'    // maven(url = "{MIRROR}")\n'
            "    /* google() */\n"
            "    mavenCentral { content { includeGroup(\"x\") } }\n"
            "}\n"
        )
        [block] = repository_blocks(text)
        self.assertRegex(block, CENTRAL_RE)
        self.assertNotRegex(block, MIRROR_RE)
        self.assertNotRegex(block, GOOGLE_RE)
        kept = repository_blocks(f'repositories {{ maven(url = "{MIRROR}") }}')
        self.assertRegex(kept[0], MIRROR_RE)


if __name__ == "__main__":
    unittest.main()
