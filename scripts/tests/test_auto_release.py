import os
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


class AutoReleaseTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.repo = Path(tmp.name)
        self.git("init", "-q")
        self.git("config", "user.email", "release-test@example.invalid")
        self.git("config", "user.name", "Release Test")
        (self.repo / "gradle").mkdir()
        (self.repo / "scripts").mkdir()
        for name in ("verify-release-metadata.sh", "release-notes.py"):
            (self.repo / "scripts" / name).write_bytes((ROOT / "scripts" / name).read_bytes())
        self.base = self.commit_version("3.0.0", 106)
        self.git("tag", "-a", "v3.0.0", "-m", "Release 3.0.0")

    def git(self, *args):
        return subprocess.check_output(["git", *args], cwd=self.repo, text=True).strip()

    def commit_version(self, version, code, notes=True, retry=None):
        content = f"versionName={version}\nversionCode={code}\nupstreamBase=1.12.1\nupstreamVersionCode=92\n"
        if retry is not None:
            content += f"releaseRetry={retry}\n"
        (self.repo / "gradle/version.properties").write_text(content, encoding="utf-8")
        entry = f"## [{version}] - 2026-12-13\n\n- Release notes.\n" if notes else ""
        (self.repo / "CHANGELOG.md").write_text("# Changelog\n\n" + entry, encoding="utf-8")
        self.git("add", ".")
        self.git("commit", "-qm", f"Prepare {version}", "--allow-empty")
        sha = self.git("rev-parse", "HEAD")
        self.git("update-ref", "refs/remotes/origin/main", sha)
        return sha

    def run_script(self, script, candidate, env=None):
        return subprocess.run(
            ["bash", str(ROOT / "scripts" / script), candidate],
            cwd=self.repo, text=True, capture_output=True, env=env, check=False,
        )

    def plan(self, candidate):
        return self.run_script("plan-auto-release.sh", candidate)

    def test_normal_merge_never_cuts_a_release(self):
        ck = self.plan(self.commit_version("3.0.0", 106))
        self.assertEqual((ck.returncode, ck.stdout), (0, ""))

    def test_version_code_only_never_cuts_a_release(self):
        ck = self.plan(self.commit_version("3.0.0", 107))
        self.assertEqual((ck.returncode, ck.stdout), (0, ""))

    def test_explicit_retry_recuts_an_unpublished_release_once(self):
        self.commit_version("3.0.1", 107)
        candidate = self.commit_version("3.0.1", 108, retry="3.0.1")
        plan = self.plan(candidate)
        self.assertEqual((plan.returncode, plan.stdout.strip()), (0, "v3.0.1"), plan.stderr)
        unchanged = self.commit_version("3.0.1", 108, retry="3.0.1")
        self.assertEqual(self.plan(unchanged).stdout, "")

    def test_retry_requires_higher_code_and_never_replaces_existing_tag(self):
        original = self.commit_version("3.0.1", 107)
        same_code = self.commit_version("3.0.1", 107, retry="3.0.1")
        self.assertNotEqual(self.plan(same_code).returncode, 0)
        self.git("reset", "--hard", original)
        self.git("tag", "-a", "v3.0.1", "-m", "Already cut")
        candidate = self.commit_version("3.0.1", 108, retry="3.0.1")
        self.assertNotEqual(self.plan(candidate).returncode, 0)

    def test_release_cut_emits_one_tag_name(self):
        candidate = self.commit_version("3.0.1", 107)
        ck = self.plan(candidate)
        self.assertEqual((ck.returncode, ck.stdout.strip()), (0, "v3.0.1"), ck.stderr)
        self.git("tag", "-a", "v3.0.1", "-m", "Release 3.0.1")
        self.assertEqual(self.plan(candidate).stdout, "")

    def test_conflicting_or_lightweight_tag_fails(self):
        candidate = self.commit_version("3.0.1", 107)
        self.git("tag", "v3.0.1", self.base)
        self.assertNotEqual(self.plan(candidate).returncode, 0)

    def test_missing_notes_and_reused_code_fail(self):
        candidate = self.commit_version("3.0.1", 107, notes=False)
        self.assertNotEqual(self.plan(candidate).returncode, 0)
        self.git("reset", "--hard", self.base)  # disposable test repository only
        candidate = self.commit_version("3.0.1", 106)
        self.assertNotEqual(self.plan(candidate).returncode, 0)

    def test_stale_candidate_does_not_cut_release(self):
        candidate = self.commit_version("3.0.1", 107)
        self.git("update-ref", "refs/remotes/origin/main", self.base)
        ck = self.plan(candidate)
        self.assertEqual((ck.returncode, ck.stdout), (0, ""))

    def test_release_stops_if_codeql_pending_or_main_has_new_version(self):
        gh = self.repo / "gh"
        gh.write_text(
            "#!/usr/bin/env bash\n"
            'case "$*" in *"head_sha=$EXPECT_SHA"*"per_page=1"*) ;; *) exit 2;; esac\n'
            'if [[ "$*" == *codeql-java-kotlin.yml* ]]; then echo "$CODEQL"; '
            'else echo "completed:success"; fi\n',
            encoding="utf-8",
        )
        gh.chmod(0o755)
        candidate = self.commit_version("3.0.1", 107)
        env = dict(os.environ, PATH=f"{self.repo}:{os.environ['PATH']}",
                   GITHUB_REPOSITORY="test/repo", EXPECT_SHA=candidate, CODEQL="in_progress:")
        self.assertNotEqual(self.run_script("verify-auto-release-input.sh", candidate, env).returncode, 0)
        env["CODEQL"] = "completed:success"
        self.assertEqual(self.run_script("verify-auto-release-input.sh", candidate, env).returncode, 0)
        self.commit_version("3.1.0", 108)
        self.git("checkout", "--detach", candidate)
        self.assertNotEqual(self.run_script("verify-auto-release-input.sh", candidate, env).returncode, 0)
