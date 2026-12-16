#!/usr/bin/env python3
"""Check that preview and debug builds skip google-services and release keeps it.

app/build.gradle.kts applies google-services from the task names of the whole
Gradle invocation, so each build gets its own `./gradlew -m` dry run.
"""

from __future__ import annotations

import re
import subprocess
import sys
from dataclasses import dataclass
from pathlib import Path
from typing import Callable

ROOT = Path(__file__).resolve().parents[1]
TASK_LINE = re.compile(r"^:app:(\S+) SKIPPED$")
TAIL_LINES = 30
OK = "OK: task graphs match for stablePreview, stableRelease, stableDebug"

Runner = Callable[[list[str]], tuple[int, str]]


@dataclass(frozen=True)
class Build:
    name: str
    task: str
    forbidden: tuple[str, ...] = ()
    required: tuple[str, ...] = ()


BUILDS = (
    Build(
        "stablePreview",
        ":app:assembleStablePreview",
        forbidden=(r"GoogleServices$", r"^uploadCrashlyticsMappingFile"),
    ),
    Build(
        "stableRelease",
        ":app:assembleStableRelease",
        required=("processStableReleaseGoogleServices", "injectCrashlyticsMappingFileIdStableRelease"),
    ),
    Build(
        "stableDebug",
        ":app:assembleStableDebug",
        forbidden=(r"GoogleServices$",),
    ),
)


def check_dry_run(build: Build, exit_code: int, output: str) -> list[str]:
    """Return one FAIL message per broken rule; an empty list means the graph matches."""
    if exit_code != 0:
        tail = "\n".join(output.splitlines()[-TAIL_LINES:])
        return [f"FAIL {build.name}: dry run './gradlew -m {build.task}' exited {exit_code}", tail]

    tasks = [match.group(1) for line in output.splitlines() if (match := TASK_LINE.match(line.rstrip()))]
    if not tasks:
        return [f"FAIL {build.name}: no :app: tasks found in the dry-run output"]

    failures = [
        f"FAIL {build.name}: forbidden task :app:{task} is in the dry-run task graph"
        for task in tasks
        if any(re.search(pattern, task) for pattern in build.forbidden)
    ]
    failures += [
        f"FAIL {build.name}: required task :app:{task} is missing from the dry-run task graph"
        for task in build.required
        if task not in tasks
    ]
    return failures


def run_gradle(command: list[str]) -> tuple[int, str]:
    result = subprocess.run(command, cwd=ROOT, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    return result.returncode, result.stdout


def main(runner: Runner = run_gradle) -> int:
    failures: list[str] = []
    for build in BUILDS:
        exit_code, output = runner(["./gradlew", "-m", build.task])
        failures += check_dry_run(build, exit_code, output)

    if failures:
        for failure in failures:
            print(failure, file=sys.stderr)
        return 1
    print(OK)
    return 0


if __name__ == "__main__":
    sys.exit(main())
