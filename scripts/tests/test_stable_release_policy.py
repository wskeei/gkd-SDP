import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]


class StableReleasePolicyTest(unittest.TestCase):
    def read(self, relative_path: str) -> str:
        return (ROOT / relative_path).read_text(encoding="utf-8")

    def test_metadata_verifier_requires_stable_version_names(self) -> None:
        source = self.read("scripts/verify-release-metadata.sh")
        self.assertIn("versionName must be stable SemVer X.Y.Z", source)

    def test_update_manifest_requires_stable_tags(self) -> None:
        source = self.read("scripts/generate-update-manifest.sh")
        self.assertIn("tag must be stable vX.Y.Z", source)

    def test_android_build_requires_a_stable_version_name(self) -> None:
        source = self.read("app/build.gradle.kts")
        version_guard = next(
            line for line in source.splitlines()
            if "require(sdpVersionName.matches" in line
        )
        self.assertNotRegex(version_guard, r"alpha|beta|rc")

    def test_release_workflow_creates_a_plain_stable_draft(self) -> None:
        workflow = self.read(".github/workflows/release.yml")
        self.assertNotIn("--prerelease", workflow)
        draft = workflow.split("Create draft release and upload immutable assets", 1)[1]
        draft, auto = draft.split("Verify uploaded draft and publish automatically", 1)
        self.assertNotIn("--latest", draft)
        self.assertIn("--draft", draft)
        self.assertIn("inputs.automatic", auto)
        self.assertIn("--draft=false --latest", auto)
        self.assertLess(auto.index("sha256sum --strict --check"), auto.index("gh release edit"))
        self.assertLess(auto.index("gh attestation verify"), auto.index("gh release edit"))

    def test_release_guide_marks_latest_only_when_publishing(self) -> None:
        guide = self.read("docs/releasing.md")
        self.assertIn(
            "gh release edit <tag> --draft=false --prerelease=false --latest",
            guide,
        )

    def test_ci_runs_both_release_tooling_contracts(self) -> None:
        workflow = self.read(".github/workflows/ci.yml")
        self.assertIn("bash scripts/test-verify-release-metadata.sh", workflow)
        self.assertIn("bash scripts/test-generate-update-manifest.sh", workflow)

    def test_readme_badge_excludes_prereleases(self) -> None:
        readme = self.read("README.md")
        self.assertNotIn("include_prereleases", readme)


if __name__ == "__main__":
    unittest.main()
