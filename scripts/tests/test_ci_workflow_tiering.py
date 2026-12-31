from __future__ import annotations

import os
import re
import subprocess
import tempfile
import textwrap
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]

MODULE_TEST_COMMAND = (
    "./gradlew :domain:testDebugUnitTest :core:common:testDebugUnitTest "
    ":lightnovel-contract:testDebugUnitTest :presentation-widget:testDebugUnitTest "
    ":lightnovel-plugin:testDebugUnitTest --continue --build-cache"
)


def read_workflow(name: str) -> str:
    return (ROOT / ".github" / "workflows" / name).read_text(encoding="utf-8")


def read_job(workflow: str, job_id: str) -> str:
    match = re.search(rf"\n  {job_id}:\n(.*?)(?=\n  [a-z_]+:\n|\Z)", workflow, re.DOTALL)
    assert match is not None, f"job {job_id} is missing"
    return match.group(1)


def read_step(job: str, name: str) -> str:
    match = re.search(rf"\n      - name: {re.escape(name)}\n(.*?)(?=\n      - name: |\Z)", job, re.DOTALL)
    assert match is not None, f"step {name} is missing"
    return match.group(1)


class CiWorkflowTieringTest(unittest.TestCase):
    def test_branch_push_ci_only_runs_on_main(self) -> None:
        workflow = read_workflow("build_push.yml")

        self.assertIn("branches:\n      - main", workflow)
        self.assertNotIn("branches:\n      - '*'", workflow)

    def test_pr_jobs_restore_the_native_library_that_main_saves(self) -> None:
        main = read_workflow("test_library_cache.yml")
        saved = read_step(read_job(main, "save"), "Restore or save the library")
        place = re.search(r"          path: .*\n          key: .*", saved)
        assert place is not None

        self.assertIn("branches:\n      - main", main)
        pull_request = read_workflow("build_pull_request.yml")
        for job_id in ("preview_screenshots", "test"):
            job = read_job(pull_request, job_id)
            restored = read_step(job, "Restore the Robolectric native library")
            self.assertIn(place.group(0), restored)
            self.assertLess(job.index("Restore the Robolectric"), job.index("run: ./gradlew"))
            installed = read_step(job, "Read the Robolectric native library from disk")
            self.assertIn("cp .github/gradle/robolectric_library.init.gradle ~/.gradle/init.d/", installed)
            self.assertLess(job.index("Read the Robolectric native"), job.index("run: ./gradlew"))

        folder = re.search(r"path: ~/\.gradle/(.*)", saved)
        assert folder is not None
        init_script = ROOT / ".github" / "gradle" / "robolectric_library.init.gradle"
        self.assertIn(f"'{folder.group(1)}'", init_script.read_text(encoding="utf-8"))

    def test_emulator_workflows_are_removed(self) -> None:
        self.assertFalse((ROOT / ".github" / "workflows" / "theme_instrumentation_pr.yml").exists())

    def test_plugin_compatibility_validates_its_own_workflow(self) -> None:
        workflow = read_workflow("plugin_compatibility.yml")

        self.assertIn("'.github/workflows/plugin_compatibility.yml'", workflow)

    def test_gitleaks_scans_pull_request_head_history(self) -> None:
        workflow = read_workflow("secret_scan.yml")

        self.assertIn("ref: ${{ github.event.pull_request.head.sha || github.sha }}", workflow)
        self.assertIn("fetch-depth: 0", workflow)

    def test_pr_build_skips_gradle_for_non_android_changes(self) -> None:
        workflow = read_workflow("build_pull_request.yml")

        self.assertIn("Classify PR changes", workflow)
        self.assertIn("android_changed=false", workflow)
        self.assertIn("docs/**|.github/**|scripts/tests/**|*.md", workflow)
        self.assertIn("if: needs.classify_pr_changes.outputs.android_changed == 'true'", workflow)

    def test_pr_build_runs_gate_script_suite(self) -> None:
        workflow = read_workflow("build_pull_request.yml")

        self.assertIn(
            "python3 -m unittest discover -s scripts/tests -p 'test_*.py'",
            workflow,
        )

    def test_pr_build_verifies_preview_screenshots_in_a_parallel_job(self) -> None:
        workflow = read_workflow("build_pull_request.yml")
        preview_job = read_job(workflow, "preview_screenshots")
        test_job = read_job(workflow, "test")

        self.assertIn("name: Verify preview screenshots", preview_job)
        self.assertIn("needs: [classify_pr_changes]", preview_job)
        self.assertIn("if: needs.classify_pr_changes.outputs.android_changed == 'true'", preview_job)
        self.assertIn("python3 scripts/check_preview_determinism.py", preview_job)
        self.assertIn("-Proborazzi.test.verify=true", preview_job)
        self.assertIn("-Prayniyomi.previewScreenshots=true", preview_job)
        self.assertIn("--tests '*RoborazziPreviewParameterizedTests*'", preview_job)
        self.assertIn("app/build/outputs/roborazzi/", preview_job)
        self.assertIn("presentation-core/build/outputs/roborazzi/", preview_job)
        self.assertNotIn("Verify shared Compose screenshots", test_job)

    def test_pr_build_runs_code_lint_gates(self) -> None:
        workflow = read_workflow("build_pull_request.yml")
        spotless_job = read_job(workflow, "spotless")
        branding_job = read_job(workflow, "branding_guardrail")

        self.assertIn("./gradlew checkNullAssertions", spotless_job)
        self.assertIn("./gradlew checkCancellationCatches", spotless_job)
        self.assertIn("./gradlew :app:checkBlockingCalls", spotless_job)
        self.assertIn("python3 scripts/check_coroutine_rules.py", branding_job)

    def test_pr_build_checks_build_variant_task_graphs(self) -> None:
        job = read_job(read_workflow("build_pull_request.yml"), "build")

        # The whole step, with no `if:` or `continue-on-error:`, right before Build app.
        self.assertIn(
            "      - name: Check build variant task graphs\n"
            "        run: python3 scripts/check_build_variant_task_graph.py\n"
            "\n"
            "      - name: Build app\n",
            job,
        )

    def test_main_runs_the_unit_tests_whose_libraries_pull_requests_restore(self) -> None:
        tasks = {}
        for name in ("build_pull_request.yml", "build_push.yml"):
            step = read_step(read_job(read_workflow(name), "test"), "Run unit tests")
            tasks[name] = re.findall(r":[\w:-]+", step.split("./gradlew", 1)[1])

        self.assertEqual(tasks["build_pull_request.yml"], tasks["build_push.yml"])

    def test_a_failed_unit_test_job_prints_the_suppressed_crash(self) -> None:
        for name in ("build_pull_request.yml", "build_push.yml"):
            with self.subTest(workflow=name), tempfile.TemporaryDirectory() as folder:
                step = read_step(read_job(read_workflow(name), "test"), "Show crashes that the test log leaves out")
                self.assertIn("        if: failure()\n", step)
                command = textwrap.dedent(step.split("run: |\n", 1)[1])

                empty = subprocess.run(["bash", "-e", "-c", command], cwd=folder, capture_output=True, text=True)
                self.assertEqual((0, "No suppressed crash in the test reports.\n"), (empty.returncode, empty.stdout))

                report = Path(folder) / "app/build/test-results/unit/TEST-SampleTest.xml"
                report.parent.mkdir(parents=True)
                report.write_text("<failure>first\n\tSuppressed: java.lang.RuntimeException: cause\n\t\tat A.kt:1\n")
                found = subprocess.run(["bash", "-e", "-c", command], cwd=folder, capture_output=True, text=True)
                self.assertEqual(0, found.returncode)
                self.assertIn("TEST-SampleTest.xml", found.stdout)
                self.assertIn("java.lang.RuntimeException: cause", found.stdout)
                self.assertIn("at A.kt:1", found.stdout)

    def test_module_unit_tests_run_on_pull_requests_and_main(self) -> None:
        job_condition = re.compile(r"^    if: .*$", re.MULTILINE)

        for name in ("build_pull_request.yml", "build_push.yml"):
            with self.subTest(workflow=name):
                workflow = read_workflow(name)
                job = read_job(workflow, "module_tests")
                step = read_step(job, "Run module unit tests")

                self.assertIn("    name: Run module unit tests\n", job)
                self.assertEqual(job_condition.findall(read_job(workflow, "test")), job_condition.findall(job))
                self.assertEqual(f"run: {MODULE_TEST_COMMAND}", step.strip())
                self.assertNotIn("continue-on-error", job)
                self.assertNotIn("|| true", job)

        pr_job = read_job(read_workflow("build_pull_request.yml"), "module_tests")
        self.assertIn("    needs: [classify_pr_changes]\n", pr_job)

    def test_release_waits_for_module_unit_tests(self) -> None:
        release_job = read_job(read_workflow("build_push.yml"), "release")
        needs = re.search(r"\n    needs:\n((?:      - .*\n)+)", release_job)

        self.assertIsNotNone(needs)
        self.assertIn("module_tests", re.findall(r"- (\w+)", needs.group(1)))

    def test_every_module_with_unit_tests_is_in_a_pull_request_job(self) -> None:
        tracked_files = subprocess.run(
            ["git", "ls-files"],
            cwd=ROOT,
            capture_output=True,
            text=True,
            check=True,
        ).stdout.splitlines()
        test_file = re.compile(r"(.+?)/src/(?:test|androidHostTest)/.+\.(?:kt|java)")
        matches = [test_file.fullmatch(path) for path in tracked_files]
        modules = sorted({":" + match.group(1).replace("/", ":") for match in matches if match})

        commands = re.findall(r"^ +run: (\./gradlew .*)$", read_workflow("build_pull_request.yml"), re.MULTILINE)
        tasks = [word for command in commands for word in command.split()]
        missing = [module for module in modules if not any(task.startswith(f"{module}:test") for task in tasks)]

        self.assertGreaterEqual(len(modules), 12)
        self.assertEqual([], missing)

    def test_release_checks_user_agent_freshness(self) -> None:
        release_job = read_job(read_workflow("build_push.yml"), "release")

        self.assertIn("python3 scripts/check_user_agent_freshness.py", release_job)

    def test_release_job_creates_a_draft(self) -> None:
        release_job = read_job(read_workflow("build_push.yml"), "release")
        step = read_step(release_job, "Create Release")

        self.assertIn("\n          draft: true\n", step)
        self.assertIn("\n          prerelease: false\n", step)
        self.assertIn("\n          body_path: /tmp/changelog_section.md\n", step)
        self.assertIn(
            "\n          files: |\n"
            "            rayniyomi-${{ env.VERSION_TAG }}.apk\n"
            "            rayniyomi-arm64-v8a-${{ env.VERSION_TAG }}.apk\n"
            "            rayniyomi-armeabi-v7a-${{ env.VERSION_TAG }}.apk\n"
            "            rayniyomi-x86-${{ env.VERSION_TAG }}.apk\n"
            "            rayniyomi-x86_64-${{ env.VERSION_TAG }}.apk\n"
            "          draft:",
            step,
        )
        self.assertIn("    name: Create draft release\n", release_job)
        self.assertNotIn("git push", release_job)
        self.assertNotIn("VERSION_BUMP_TOKEN", release_job)

    def test_release_job_checks_for_a_published_release_before_it_signs(self) -> None:
        release_job = read_job(read_workflow("build_push.yml"), "release")
        names = re.findall(r"\n      - name: (.*)", release_job)

        self.assertEqual(["Clone repo", "Stop if this tag has a published release"], names[:2])
        self.assertIn("Sign APK", names[2:])

    def test_published_release_check_reads_the_http_status(self) -> None:
        release_job = read_job(read_workflow("build_push.yml"), "release")
        step = read_step(release_job, "Stop if this tag has a published release")
        script = textwrap.dedent(step.split("        run: |\n", 1)[1])

        cases = (
            ("HTTP/2.0 200 OK", 0, 1, "already has a published release"),
            ("HTTP/2.0 404 Not Found", 1, 0, "has no published release"),
            ("HTTP/2.0 401 Unauthorized", 1, 1, "Could not check"),
            ("", 1, 1, "Could not check"),
        )
        with tempfile.TemporaryDirectory() as tmp:
            fake_gh = Path(tmp) / "gh"
            fake_gh.write_text(
                "#!/bin/sh\nprintf '%s\\n' \"$FAKE_STATUS_LINE\"\nexit \"$FAKE_EXIT\"\n",
                encoding="utf-8",
            )
            fake_gh.chmod(0o755)
            for status_line, gh_exit, expected_exit, message in cases:
                with self.subTest(status_line=status_line):
                    result = subprocess.run(
                        ["bash", "-e", "-c", script],
                        env={
                            **os.environ,
                            "PATH": f"{tmp}{os.pathsep}{os.environ['PATH']}",
                            "GITHUB_REPOSITORY": "ryacub/rayniyomi",
                            "TAG": "v1.0.2",
                            "FAKE_STATUS_LINE": status_line,
                            "FAKE_EXIT": str(gh_exit),
                        },
                        capture_output=True,
                        text=True,
                        check=False,
                    )
                    self.assertEqual(expected_exit, result.returncode, result.stderr)
                    self.assertIn(message, result.stdout)

    def test_changelog_workflow_runs_after_an_app_release_is_published(self) -> None:
        self.assertTrue((ROOT / ".github" / "workflows" / "app_release_changelog.yml").exists())
        workflow = read_workflow("app_release_changelog.yml")
        job = read_job(workflow, "update_changelog")
        tag_step = read_step(job, "Check the release tag")
        checkout_step = read_step(job, "Checkout main")
        move_step = read_step(job, "Move the released entries on main")

        self.assertIn("\non:\n  release:\n    types: [published]\n\n", workflow)
        self.assertIn("\npermissions:\n  contents: read\n\n", workflow)
        self.assertIn("      cancel-in-progress: false\n", job)
        self.assertIn(
            "    if: >-\n"
            "      github.repository == 'ryacub/rayniyomi' &&\n"
            "      startsWith(github.event.release.tag_name, 'v') &&\n"
            "      !github.event.release.prerelease\n",
            job,
        )
        self.assertEqual(
            ["Check the release tag", "Checkout main", "Move the released entries on main"],
            re.findall(r"\n      - name: (.*)", job),
        )
        self.assertIn("          ref: main\n", checkout_step)
        self.assertIn("          token: ${{ secrets.VERSION_BUMP_TOKEN }}\n", checkout_step)

        # The tag reaches the scripts through env only.
        self.assertIn("      RELEASE_TAG: ${{ github.event.release.tag_name }}\n", job)
        self.assertNotIn("${{", tag_step)
        self.assertNotIn("${{", move_step)
        self.assertIn(r"^v[0-9]+(\.[0-9]+)+$", tag_step)
        self.assertIn("--released-changelog", move_step)

    def test_user_agent_freshness_runs_before_tagging(self) -> None:
        workflow = read_workflow("user_agent_freshness.yml")

        self.assertIn("schedule:", workflow)
        self.assertIn("- main", workflow)
        self.assertIn("python3 scripts/check_user_agent_freshness.py", read_job(workflow, "check"))

    def test_screenshot_script_matches_ci_verify_command(self) -> None:
        script = (ROOT / "scripts" / "screenshots.sh").read_text(encoding="utf-8")
        preview_job = read_job(read_workflow("build_pull_request.yml"), "preview_screenshots")

        for fragment in ("-Prayniyomi.previewScreenshots=true", "--tests '*RoborazziPreviewParameterizedTests*'"):
            self.assertIn(fragment, script)
            self.assertIn(fragment, preview_job)


if __name__ == "__main__":
    unittest.main()
