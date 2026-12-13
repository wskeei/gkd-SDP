import re
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "app/src/main"
CODE = SOURCE / "kotlin/io/github/wskeei/swipegap"
ANDROID = "{http://schemas.android.com/apk/res/android}"


class SwipeGapPublicRoutesTest(unittest.TestCase):
    def test_notifications_widgets_use_swipegap_for_all_new_routes(self):
        sources = (
            "notif/Notif.kt", "service/StatusService.kt", "widget/UsageGuardReviewWidget.kt",
        )
        expected = {"", "/1", "/2", "/3", "/4"}
        for path in sources:
            text = (CODE / path).read_text(encoding="utf-8")
            self.assertNotIn("gkd://", text, path)
            paths = re.findall(r"swipegap://page(/\d+)?", text)
            self.assertTrue(paths, path)
            self.assertLessEqual(set(paths), expected, path)

    def test_manifest_and_receiver_keep_existing_shortcuts_compatible(self):
        manifest = ET.parse(SOURCE / "AndroidManifest.xml")
        links = next(a for a in manifest.findall("./application/activity")
                     if a.get(ANDROID + "name", "").endswith("OpenSchemeActivity"))
        schemes = {d.get(ANDROID + "scheme") for d in links.findall("./intent-filter/data")}
        self.assertLessEqual({"swipegap", "gkd"}, schemes)
        source = (CODE / "MainViewModel.kt").read_text(encoding="utf-8")
        self.assertRegex(source, r'uri != null && \(uri.scheme == "swipegap" \|\| uri.scheme == "gkd"\)')
