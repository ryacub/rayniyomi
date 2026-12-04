#!/usr/bin/env python3
"""Enforce coroutine dispatcher and virtual-time rules in Kotlin sources.

DISPATCHER: a main-source file that takes a `CoroutineDispatcher` parameter must not select a
real background dispatcher itself (`launchIO`, `launchNonCancellable`, `withIOContext`, or
`Dispatchers.IO/Default/Unconfined` passed to launch/async/withContext/flowOn). That work escapes
the test scheduler, so `advanceUntilIdle()` never runs it. A bare `launch {` stays on Main, which
VirtualTime.setUpMain already puts on the test scheduler, so it is allowed.

SLEEP: a test file that uses `runTest` must drive time with the scheduler
(`advanceUntilIdle()`, `advanceTimeBy(...)`), never with `Thread.sleep`.

WALLCLOCK: a test must not wait on the real clock with `runBlocking { withTimeout(...) }`. That
wait means production work escaped to a real dispatcher: inject the dispatcher instead.

How to write these tests: docs/coroutine-test-dispatchers.md.

Pre-existing sites live in scripts/coroutine_rules_baseline.txt as
`<rule>\t<path>\t<trimmed line>`. Never add an entry; delete entries the change fixes.
"""

from __future__ import annotations

import argparse
import re
import sys
from collections import Counter
from pathlib import Path
from typing import Iterator

BASELINE = Path("scripts/coroutine_rules_baseline.txt")

DISPATCHER_PARAM = re.compile(r"\b\w+\s*:\s*CoroutineDispatcher\b")
REAL_DISPATCHER = re.compile(
    r"\b(launchIO|launchNonCancellable|withIOContext)\s*\{"
    r"|\b(launch|async|withContext|flowOn)\s*\(\s*Dispatchers\.(IO|Default|Unconfined)\b",
)
RUN_TEST = re.compile(r"\brunTest\b")
THREAD_SLEEP = re.compile(r"\bThread\.sleep\s*\(")
WALL_CLOCK_WAIT = re.compile(r"\brunBlocking\s*(\([^)]*\))?\s*\{\s*withTimeout")
COMMENT_PREFIXES = ("import ", "//", "/*", "*")

FIX = {
    "DISPATCHER": "use the injected dispatcher: launch(ioDispatcher) { ... } / withContext(ioDispatcher) { ... }",
    "WALLCLOCK": "inject the model's dispatcher (vt.io) and assert under runTest(vt.scheduler) + advanceUntilIdle()",
    "SLEEP": "use runTest(vt.scheduler) with advanceUntilIdle()/advanceTimeBy(...) "
    "(app/src/test/java/eu/kanade/tachiyomi/test/VirtualTime.kt)",
}


def _code_lines(text: str) -> Iterator[str]:
    for line in text.splitlines():
        stripped = line.strip()
        if stripped and not stripped.startswith(COMMENT_PREFIXES):
            yield stripped


def find_sites(root: Path) -> list[tuple[str, str, str]]:
    sites: list[tuple[str, str, str]] = []
    for path in sorted(root.glob("**/src/*/**/*.kt")):
        relative = path.relative_to(root).as_posix()
        if "/build/" in f"/{relative}":
            continue
        source_set = relative.split("/src/", 1)[1].split("/", 1)[0]
        text = path.read_text(encoding="utf-8", errors="replace")
        is_test = source_set in {"test", "androidTest"} or source_set.endswith("Test")
        if not is_test and DISPATCHER_PARAM.search(text):
            sites += [
                ("DISPATCHER", relative, line)
                for line in _code_lines(text)
                if REAL_DISPATCHER.search(line)
            ]
        if is_test:
            sites += [("WALLCLOCK", relative, line) for line in _code_lines(text) if WALL_CLOCK_WAIT.search(line)]
        if is_test and RUN_TEST.search(text):
            sites += [("SLEEP", relative, line) for line in _code_lines(text) if THREAD_SLEEP.search(line)]
    return sites


def load_baseline(path: Path) -> Counter[tuple[str, str, str]]:
    entries: Counter[tuple[str, str, str]] = Counter()
    if not path.exists():
        return entries
    for raw in path.read_text(encoding="utf-8").splitlines():
        if raw.strip() and not raw.startswith("#"):
            rule, file, line = raw.split("\t", 2)
            entries[(rule, file, line)] += 1
    return entries


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--write-baseline", action="store_true", help=argparse.SUPPRESS)
    args = parser.parse_args(argv)
    root = args.root.resolve()

    sites = Counter(find_sites(root))
    if args.write_baseline:
        lines = sorted("\t".join(site) for site in sites.elements())
        (root / BASELINE).write_text("\n".join(lines) + "\n", encoding="utf-8")
        return 0

    baseline = load_baseline(root / BASELINE)
    new = sites - baseline
    stale = baseline - sites
    for rule, file, line in sorted(new.elements()):
        print(f"{rule}: {file}: {line}\n  fix: {FIX[rule]} (see docs/coroutine-test-dispatchers.md)")
    for rule, file, line in sorted(stale.elements()):
        print(f"STALE BASELINE ENTRY (delete it from {BASELINE}): {rule}\t{file}\t{line}")
    return 1 if new or stale else 0


if __name__ == "__main__":
    raise SystemExit(main())
