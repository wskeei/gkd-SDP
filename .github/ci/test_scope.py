import unittest
from scope import identify, scopes


class PathRouting(unittest.TestCase):
    def test_website(self):
        self.assertEqual(scopes([b'website/app/page.jsx']), (False, True, False))

    def test_website_workflow_also_scanned_by_codeql_actions(self):
        self.assertEqual(scopes([b'.github/workflows/website.yml']), (False, True, True))

    def test_android(self):
        self.assertEqual(scopes([b'app/build.gradle.kts']), (True, False, True))
        self.assertEqual(scopes([b'gradle/version.properties']), (True, False, True))

    def test_mixed_or_rename(self):
        self.assertEqual(scopes([b'website/a', b'app/a']), (True, True, True))

    def test_shared_gate_and_unknown_paths_fail_safe(self):
        self.assertEqual(scopes([b'.github/ci/scope.py']), (True, True, True))
        self.assertEqual(scopes([b'new/path']), (True, False, True))
        self.assertEqual(identify({}, 'workflow_dispatch', ''), (True, True, True))
        self.assertEqual(identify({'before': '0'*40}, 'push', '2'*40), (True, True, True))
