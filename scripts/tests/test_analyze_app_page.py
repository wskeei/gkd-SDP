import json
import unittest
from unittest.mock import patch

from scripts import analyze_app_page as pages


PKG = "example.shop"
ACTIVITY = "example.shop.Main"


def sample(*ids, selected=False):
    nodes = "".join(
        f'<node package="{PKG}" class="android.widget.FrameLayout" resource-id="{name}" />'
        for name in ids
    )
    return f"""<hierarchy><node package="{PKG}" class="android.view.View"
        text="private-note" content-desc="Home" clickable="true"
        selected="{str(selected).lower()}" bounds="[0,10][40,60]">{nodes}
        <node package="example.keyboard" resource-id="example.keyboard:id/secret" class="android.view.View"/>
        <node package="{PKG}" text="private-note" class="android.view.View" resource-id="https://example.org/path"/>
    </node></hierarchy>""".encode()


class AnalyzePageTest(unittest.TestCase):
    def read(self, *ids, selected=False):
        return pages.inspect_tree(sample(*ids, selected=selected), PKG, ACTIVITY, ["Home"])

    def test_only_repeatable_target_ids_survive_all_controls(self):
        base = self.read("example.shop:id/header", selected=True)
        after = self.read("example.shop:id/footer")
        feed = "example.feature:id/feed"
        first = self.read("example.shop:id/header", feed, "example.feature:id/ad")
        second = self.read("example.shop:id/footer", feed)
        result = pages.compare([base, after], [first, second])
        self.assertEqual(result["matches"], [
            'FrameLayout[id="example.feature:id/feed"][visibleToUser=true]'
        ])
        self.assertEqual(result["activityIds"], [ACTIVITY])
        self.assertNotIn("action", result)
        self.assertEqual(base["controls"][0]["center"], [20, 35])
        self.assertTrue(base["controls"][0]["selected"])
        self.assertFalse(first["controls"][0]["selected"])

    def test_no_raw_text_or_foreign_nodes_and_no_guess_on_identical_pages(self):
        page = self.read("example.shop:id/header")
        report = pages.compare([page], [page])
        self.assertEqual(report["matches"], [])
        rendered = json.dumps([page, report])
        for private in ("private-note", "keyboard", "https://", "secret"):
            self.assertNotIn(private, rendered)

    def test_rejects_wrong_package_malformed_tree_and_activity_change(self):
        for raw in (sample().split(b'</hierarchy>')[0], b'<hierarchy/>', b'private-note', b'<hierarchy><node package="other"/></hierarchy>'):
            with self.assertRaises(pages.CaptureError) as failure:
                pages.inspect_tree(raw, PKG, ACTIVITY, [])
            self.assertNotIn("private-note", str(failure.exception))
        with patch.object(pages, "activity", side_effect=[ACTIVITY, "example.shop.Other"]):
            with self.assertRaises(pages.CaptureError):
                pages.capture(lambda *cmd: sample(), PKG, [])

    def test_resumed_activity_expands_relative_names_and_rejects_other_apps(self):
        dump = b"topResumedActivity=ActivityRecord{abc u0 example.shop/.Main t12}"
        self.assertEqual(pages.activity(lambda *cmd: dump, PKG), ACTIVITY)
        with self.assertRaises(pages.CaptureError):
            pages.activity(lambda *cmd: dump, "example.other")
