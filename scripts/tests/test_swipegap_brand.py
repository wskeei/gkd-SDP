"""Guard the actual Android launch resources, not just filenames or Gradle ids."""
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

MAIN = Path(__file__).resolve().parents[2] / "app/src/main"
RES = MAIN / "res"
ANDROID = "{http://schemas.android.com/apk/res/android}"


def drawable(reference):
    return ET.parse(RES / (reference.removeprefix("@") + ".xml")).getroot()


class SwipeGapBrandTest(unittest.TestCase):
    def test_launcher_theme_points_to_wordmark_in_both_modes(self):
        app = ET.parse(MAIN / "AndroidManifest.xml").find("application")
        launcher = next(
            entry for entry in app.findall("activity")
            if any(category.get(ANDROID + "name") == "android.intent.category.LAUNCHER"
                   for category in entry.findall("intent-filter/category"))
        )
        theme = launcher.get(ANDROID + "theme").removeprefix("@style/")
        styles = ET.parse(RES / "values/themes.xml")
        for directory in ("values", "values-night"):
            with self.subTest(directory=directory):
                alias = ET.parse(RES / directory / "themes.xml").find(f"style[@name='{theme}']")
                parent = alias.get("parent")
                splash = styles.find(f"style[@name='{parent}']")
                self.assertEqual("Theme.SplashScreen", splash.get("parent"))
                reference = splash.find("item[@name='windowSplashScreenAnimatedIcon']").text
                self.assertTrue(reference.startswith("@drawable/"), reference)
                icon = drawable(reference)
                self.assertEqual("vector", icon.tag)
                letters = icon.find(f".//path[@{ANDROID}name='SwipeGap']")
                self.assertTrue(letters.get(ANDROID + "pathData"))

    def test_launcher_status_and_about_share_the_splash_symbol(self):
        app = ET.parse(MAIN / "AndroidManifest.xml").find("application")
        self.assertEqual(app.get(ANDROID + "icon"), app.get(ANDROID + "roundIcon"))
        adaptive = drawable(app.get(ANDROID + "icon"))
        foreground = adaptive.find("foreground").get(ANDROID + "drawable")
        self.assertEqual(foreground, adaptive.find("monochrome").get(ANDROID + "drawable"))
        for resource in (foreground, "@drawable/ic_status", "@drawable/ic_anim_logo",
                         "@drawable/ic_swipegap_splash"):
            with self.subTest(resource=resource):
                paths = [p.get(ANDROID + "pathData") for p in drawable(resource).iter("path")]
                self.assertEqual(2, paths.count("@string/swipegap_sweep_path"))

    def test_system_app_and_accessibility_labels_are_branded(self):
        app = ET.parse(MAIN / "AndroidManifest.xml").find("application")
        self.assertEqual("@string/app_name", app.get(ANDROID + "label"))
        description = ET.parse(RES / "xml/ab_desc.xml").getroot().get(ANDROID + "description")
        self.assertEqual("@string/a11y_desc", description)
        for directory in ("values", "values-en"):
            with self.subTest(directory=directory):
                strings = ET.parse(RES / directory / "strings.xml")
                self.assertEqual("SwipeGap", strings.find("string[@name='app_name']").text)
                self.assertIn("SwipeGap", strings.find("string[@name='a11y_desc']").text)
