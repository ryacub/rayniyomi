from __future__ import annotations

import contextlib
import io
import unittest

from scripts.check_build_variant_task_graph import BUILDS, check_dry_run, main

PREVIEW, RELEASE, DEBUG = BUILDS

# Task lines measured with `./gradlew -m` on main (issue #1640), trimmed to the
# GoogleServices and Crashlytics tasks plus one ordinary task per build.
MAIN_OUTPUT = {
    PREVIEW: """
:app:preBuild SKIPPED
:app:injectCrashlyticsMappingFileIdStablePreview SKIPPED
:app:injectCrashlyticsVersionControlInfoStablePreview SKIPPED
:app:assembleStablePreview SKIPPED

BUILD SUCCESSFUL in 2s
""",
    RELEASE: """
:app:preBuild SKIPPED
:app:injectCrashlyticsMappingFileIdStableRelease SKIPPED
:app:injectCrashlyticsVersionControlInfoStableRelease SKIPPED
:app:processStableReleaseGoogleServices SKIPPED
:app:uploadCrashlyticsMappingFileStableRelease SKIPPED
:app:assembleStableRelease SKIPPED
""",
    DEBUG: """
:app:preBuild SKIPPED
:app:injectCrashlyticsMappingFileIdStableDebug SKIPPED
:app:injectCrashlyticsVersionControlInfoStableDebug SKIPPED
:app:assembleStableDebug SKIPPED
""",
}


def with_line(output: str, line: str) -> str:
    return output + line + "\n"


def without_line(output: str, task: str) -> str:
    return "".join(line for line in output.splitlines(keepends=True) if f":app:{task} " not in line)


class CheckDryRunTest(unittest.TestCase):
    def test_main_state_passes_for_every_build(self) -> None:
        for build in BUILDS:
            with self.subTest(build=build.name):
                self.assertEqual([], check_dry_run(build, 0, MAIN_OUTPUT[build]))

    def test_preview_with_google_services_task_fails(self) -> None:
        output = with_line(MAIN_OUTPUT[PREVIEW], ":app:processStablePreviewGoogleServices SKIPPED")

        self.assertEqual(
            [
                "FAIL stablePreview: forbidden task :app:processStablePreviewGoogleServices "
                "is in the dry-run task graph"
            ],
            check_dry_run(PREVIEW, 0, output),
        )

    def test_preview_with_mapping_upload_task_fails(self) -> None:
        output = with_line(MAIN_OUTPUT[PREVIEW], ":app:uploadCrashlyticsMappingFileStablePreview SKIPPED")

        self.assertEqual(
            [
                "FAIL stablePreview: forbidden task :app:uploadCrashlyticsMappingFileStablePreview "
                "is in the dry-run task graph"
            ],
            check_dry_run(PREVIEW, 0, output),
        )

    def test_preview_reports_every_forbidden_task(self) -> None:
        output = with_line(MAIN_OUTPUT[PREVIEW], ":app:processStablePreviewGoogleServices SKIPPED")
        output = with_line(output, ":app:uploadCrashlyticsMappingFileStablePreview SKIPPED")

        self.assertEqual(2, len(check_dry_run(PREVIEW, 0, output)))

    def test_debug_with_google_services_task_fails(self) -> None:
        output = with_line(MAIN_OUTPUT[DEBUG], ":app:processStableDebugGoogleServices SKIPPED")

        self.assertEqual(
            [
                "FAIL stableDebug: forbidden task :app:processStableDebugGoogleServices "
                "is in the dry-run task graph"
            ],
            check_dry_run(DEBUG, 0, output),
        )

    def test_release_without_google_services_task_fails(self) -> None:
        output = without_line(MAIN_OUTPUT[RELEASE], "processStableReleaseGoogleServices")

        self.assertEqual(
            [
                "FAIL stableRelease: required task :app:processStableReleaseGoogleServices "
                "is missing from the dry-run task graph"
            ],
            check_dry_run(RELEASE, 0, output),
        )

    def test_release_without_mapping_file_id_task_fails(self) -> None:
        output = without_line(MAIN_OUTPUT[RELEASE], "injectCrashlyticsMappingFileIdStableRelease")

        self.assertEqual(
            [
                "FAIL stableRelease: required task :app:injectCrashlyticsMappingFileIdStableRelease "
                "is missing from the dry-run task graph"
            ],
            check_dry_run(RELEASE, 0, output),
        )

    def test_empty_output_fails(self) -> None:
        for build in BUILDS:
            with self.subTest(build=build.name):
                self.assertEqual(
                    [f"FAIL {build.name}: no :app: tasks found in the dry-run output"],
                    check_dry_run(build, 0, "BUILD SUCCESSFUL in 1s\n"),
                )

    def test_preview_mapping_file_id_task_is_allowed(self) -> None:
        output = ":app:injectCrashlyticsMappingFileIdStablePreview SKIPPED\n"

        self.assertEqual([], check_dry_run(PREVIEW, 0, output))

    def test_trailing_whitespace_on_task_lines_is_ignored(self) -> None:
        output = ":app:processStablePreviewGoogleServices SKIPPED  \r\n"

        self.assertEqual(
            [
                "FAIL stablePreview: forbidden task :app:processStablePreviewGoogleServices "
                "is in the dry-run task graph"
            ],
            check_dry_run(PREVIEW, 0, output),
        )

    def test_non_zero_exit_fails_with_gradle_tail(self) -> None:
        lines = [f"line {n}" for n in range(40)]
        lines.append("> Google-Services plugin not configured properly.")
        output = "\n".join(lines) + "\n"

        failures = check_dry_run(PREVIEW, 1, output)

        self.assertEqual(
            "FAIL stablePreview: dry run './gradlew -m :app:assembleStablePreview' exited 1",
            failures[0],
        )
        tail = failures[1].splitlines()
        self.assertEqual(30, len(tail))
        self.assertEqual("> Google-Services plugin not configured properly.", tail[-1])
        self.assertNotIn("line 10", tail)


class MainTest(unittest.TestCase):
    def _run(self, results: dict[str, tuple[int, str]]) -> tuple[int, list[list[str]], str, str]:
        calls: list[list[str]] = []

        def runner(command: list[str]) -> tuple[int, str]:
            calls.append(command)
            return results[command[-1]]

        stdout, stderr = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(stdout), contextlib.redirect_stderr(stderr):
            code = main(runner)
        return code, calls, stdout.getvalue(), stderr.getvalue()

    def test_runs_one_invocation_per_build_and_prints_ok(self) -> None:
        results = {build.task: (0, MAIN_OUTPUT[build]) for build in BUILDS}

        code, calls, stdout, stderr = self._run(results)

        self.assertEqual(0, code)
        self.assertEqual(
            [
                ["./gradlew", "-m", ":app:assembleStablePreview"],
                ["./gradlew", "-m", ":app:assembleStableRelease"],
                ["./gradlew", "-m", ":app:assembleStableDebug"],
            ],
            calls,
        )
        self.assertEqual("OK: task graphs match for stablePreview, stableRelease, stableDebug\n", stdout)
        self.assertEqual("", stderr)

    def test_reports_failures_from_every_build_and_exits_one(self) -> None:
        results = {build.task: (0, MAIN_OUTPUT[build]) for build in BUILDS}
        results[PREVIEW.task] = (0, with_line(MAIN_OUTPUT[PREVIEW], ":app:processStablePreviewGoogleServices SKIPPED"))
        results[RELEASE.task] = (1, "FAILURE: Build failed with an exception.\n")

        code, calls, stdout, stderr = self._run(results)

        self.assertEqual(1, code)
        self.assertEqual(3, len(calls))
        self.assertEqual("", stdout)
        self.assertIn("FAIL stablePreview: forbidden task :app:processStablePreviewGoogleServices", stderr)
        self.assertIn("FAIL stableRelease: dry run './gradlew -m :app:assembleStableRelease' exited 1", stderr)


if __name__ == "__main__":
    unittest.main()
