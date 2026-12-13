import os
import stat
import subprocess
import tempfile
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]
SCRIPT = ROOT / "scripts/verify-local.sh"


class VerifyLocalScriptTest(unittest.TestCase):
    def _run(self, *args: str, env: dict[str, str] | None = None) -> subprocess.CompletedProcess[str]:
        return subprocess.run(
            ["bash", str(SCRIPT), *args],
            cwd=ROOT,
            env=env,
            text=True,
            capture_output=True,
        )

    def test_help_lists_modes_and_flags(self):
        result = self._run("--help")
        self.assertEqual(result.returncode, 0, msg=result.stderr)
        for token in (
            "--mode fast",
            "--mode quality",
            "--mode build",
            "--mode full",
            "--doctor",
            "--offline",
            "--smoke",
            "--dry-run",
            "--gradlew",
        ):
            self.assertIn(token, result.stdout)

    def test_invalid_mode_fails(self):
        result = self._run("--mode", "unknown")
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Invalid mode", result.stderr)

    def test_fast_mode_dry_run_includes_unit_tests_and_debug_builds(self):
        result = self._run("--fast", "--dry-run")
        self.assertEqual(result.returncode, 0, msg=result.stderr)
        for token in (
            "git diff --check",
            "--configuration-cache",
            ":selector:jvmTest",
            ":app:testGkdDebugUnitTest",
            ":app:assembleGkdDebug",
            ":app:assemblePlayDebug",
        ):
            self.assertIn(token, result.stdout)
        self.assertNotIn(":app:assembleGkdRelease", result.stdout)

    def test_quality_mode_dry_run_matches_ci_quality_steps(self):
        result = self._run("--quality", "--dry-run")
        self.assertEqual(result.returncode, 0, msg=result.stderr)
        for token in (
            "python3 -m unittest discover -s scripts/tests",
            "scripts/test-verify-release-metadata.sh",
            "scripts/test-generate-update-manifest.sh",
            "scripts/generate-security-dependency-report.sh",
            ":selector:jvmTest",
            ":app:testGkdDebugUnitTest",
            ":app:lintGkdDebug",
            ":app:lintPlayDebug",
            "scripts/verify-security-dependency-report.py",
        ):
            self.assertIn(token, result.stdout)

    def test_full_mode_dry_run_covers_quality_and_all_four_variants(self):
        result = self._run("--full", "--dry-run")
        self.assertEqual(result.returncode, 0, msg=result.stderr)
        for token in (
            "git diff --check",
            "scripts/generate-security-dependency-report.sh",
            ":app:lintGkdDebug",
            ":app:lintPlayDebug",
            ":app:assembleGkdDebug",
            ":app:assemblePlayDebug",
            ":app:assembleGkdRelease",
            ":app:assemblePlayRelease",
        ):
            self.assertIn(token, result.stdout)
        self.assertNotIn("run-release-apk-smoke-emulator.sh", result.stdout)

    def test_full_mode_with_smoke_and_offline_dry_run(self):
        result = self._run("--full", "--smoke", "--offline", "--dry-run")
        self.assertEqual(result.returncode, 0, msg=result.stderr)
        self.assertIn("--offline", result.stdout)
        self.assertIn("scripts/run-release-apk-smoke-emulator.sh", result.stdout)
        self.assertIn("app/build/outputs/apk/gkd/release/app-gkd-release.apk", result.stdout)
        self.assertIn("app/build/outputs/apk/play/release/app-play-release.apk", result.stdout)

    def test_gradlew_passthrough_dry_run(self):
        result = self._run("--offline", "--dry-run", "--gradlew", ":selector:jvmTest")
        self.assertEqual(result.returncode, 0, msg=result.stderr)
        self.assertIn("./gradlew --offline :selector:jvmTest", result.stdout)

    def test_dry_run_does_not_start_java(self):
        with tempfile.TemporaryDirectory() as directory:
            jdk = Path(directory)
            java = jdk / "bin/java"
            java.parent.mkdir()
            java.write_text('#!/bin/sh\ntouch "$JAVA_HOME/probed"\n', encoding="utf-8")
            java.chmod(0o700)

            result = self._run("--full", "--dry-run", env={**os.environ, "JAVA_HOME": directory})
            self.assertEqual(result.returncode, 0, msg=result.stderr)
            self.assertIn(":app:assemblePlayRelease", result.stdout)
            self.assertFalse((jdk / "probed").exists())

    def test_doctor_uses_explicit_java_21_and_android_sdk(self):
        with tempfile.TemporaryDirectory() as tmpdir:
            tmp = Path(tmpdir)
            fake_jdk = tmp / "jdk21"
            fake_java = fake_jdk / "bin" / "java"
            fake_java.parent.mkdir(parents=True)
            fake_java.write_text(
                '#!/usr/bin/env bash\necho \'openjdk version "21.0.99" 2026-01-01\' >&2\n',
                encoding="utf-8",
            )
            fake_java.chmod(fake_java.stat().st_mode | stat.S_IXUSR)

            fake_sdk = tmp / "android-sdk"
            (fake_sdk / "platforms" / "android-37.0").mkdir(parents=True)
            fake_adb = fake_sdk / "platform-tools" / "adb"
            fake_adb.parent.mkdir(parents=True)
            fake_adb.write_text("#!/usr/bin/env bash\nexit 0\n", encoding="utf-8")
            fake_adb.chmod(fake_adb.stat().st_mode | stat.S_IXUSR)

            env = os.environ.copy()
            env["JAVA_HOME"] = str(fake_jdk)
            env["ANDROID_HOME"] = str(fake_sdk)
            env.pop("ANDROID_SDK_ROOT", None)

            result = self._run("--doctor", env=env)
            self.assertEqual(result.returncode, 0, msg=result.stderr)
            self.assertIn(f"JAVA_HOME={fake_jdk}", result.stdout)
            self.assertIn("JAVA_MAJOR=21", result.stdout)
            self.assertIn(f"ANDROID_HOME={fake_sdk}", result.stdout)
            self.assertIn("ANDROID_PLATFORM_37=PRESENT", result.stdout)
            self.assertIn("ANDROID_ADB=PRESENT", result.stdout)
            self.assertIn("ANDROID_EMULATOR_SMOKE=INCOMPLETE", result.stdout)


if __name__ == "__main__":
    unittest.main()
