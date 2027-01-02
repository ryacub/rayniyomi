"""CI runs a hand-written preview test only when build_pull_request.yml names it."""

from __future__ import annotations

import fnmatch
import re
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]
TESTS = ROOT / "app" / "src" / "test" / "previewTester" / "kotlin"
WORKFLOW = ROOT / ".github" / "workflows" / "build_pull_request.yml"

PACKAGE = re.compile(r"^package ([\w.]+)", re.MULTILINE)
TOP_LEVEL_CLASS = re.compile(r"^((?:(?:abstract|internal|open|public|sealed) )*)class (\w+)", re.MULTILINE)
TEST_ANNOTATION = re.compile(r"^\s*@(?:Test|ParameterizedTest)\b", re.MULTILINE)


def test_classes(source: str) -> list[str]:
    package = PACKAGE.search(source)
    assert package is not None, "a preview test file has no package"
    classes = list(TOP_LEVEL_CLASS.finditer(source))
    ends = [found.start() for found in classes[1:]] + [len(source)]
    return [
        f"{package.group(1)}.{found.group(2)}"
        for found, end in zip(classes, ends)
        if "abstract" not in found.group(1) and TEST_ANNOTATION.search(source, found.start(), end)
    ]


def not_run(classes: list[str], workflow: str) -> list[str]:
    patterns = re.findall(r"--tests '([^']+)'", workflow)
    return [name for name in classes if not any(fnmatch.fnmatchcase(name, pattern) for pattern in patterns)]


class PreviewTestListTest(unittest.TestCase):
    def test_ci_names_each_preview_test_class(self) -> None:
        classes = [
            name
            for path in sorted(TESTS.rglob("*.kt"))
            for name in test_classes(path.read_text(encoding="utf-8"))
        ]
        self.assertGreater(len(classes), 50, "the preview tests moved, so this check finds none")

        missing = not_run(classes, WORKFLOW.read_text(encoding="utf-8"))

        self.assertEqual([], missing, f"add each class to the --tests list in {WORKFLOW.name}")

    def test_each_class_of_a_file_is_found_except_an_abstract_one(self) -> None:
        source = (
            "package a.b\n\n"
            "abstract class Base {\n    @Test\n    fun shared() = Unit\n}\n\n"
            "internal class FirstTest : Base() {\n    @Test\n    fun one() = Unit\n}\n\n"
            "class Helper\n\n"
            "class SecondTest {\n    @Test\n    fun two() = Unit\n}\n"
        )

        self.assertEqual(["a.b.FirstTest", "a.b.SecondTest"], test_classes(source))

    def test_a_pattern_must_match_the_whole_class_name(self) -> None:
        workflow = "--tests '*SheetTest' --tests '*Parameterized*'"

        self.assertEqual(
            ["a.SheetGroupTest"],
            not_run(["a.SheetTest", "a.SheetGroupTest", "a.ParameterizedTests"], workflow),
        )


if __name__ == "__main__":
    unittest.main()
