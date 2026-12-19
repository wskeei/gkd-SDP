import importlib.util
import unittest
from pathlib import Path

path = Path(__file__).resolve().parents[1] / "measure-liquid-glass.py"
spec = importlib.util.spec_from_file_location("glass_bench", path)
bench = importlib.util.module_from_spec(spec)
spec.loader.exec_module(bench)


class GlassMeasurement(unittest.TestCase):
    DUMP = """Total frames rendered: 120
Janky frames: 12 (10.00%)
Janky frames (legacy): 2 (1.67%)
95th percentile: 20ms
99th percentile: 32ms"""

    def test_modern_jank_not_legacy(self):
        self.assertEqual(bench.frame_stats(self.DUMP), dict(frames=120, janky=12,
                         jank_pct=10.0, p95_ms=20, p99_ms=32))

    def test_reject_empty_and_incomplete_samples(self):
        for bad in (self.DUMP.replace("120", "0"), self.DUMP.replace("120", "59"),
                    self.DUMP.split("99th")[0], self.DUMP.replace("12 (", "121 (")):
            with self.subTest(dump=bad), self.assertRaises(ValueError):
                bench.frame_stats(bad)

    def test_nested_tab_labels_and_scroll_bounds(self):
        pkg = bench.PACKAGE
        xml = f'''<hierarchy><node package="{pkg}" scrollable="true" bounds="[0,40][400,720]">
        <node package="{pkg}" clickable="true" bounds="[5,5][20,25]" text="分析"/>
        </node><node package="{pkg}" clickable="true" selected="false" bounds="[0,735][80,800]">
        <node package="{pkg}" text="首页"/></node>
        <node package="{pkg}" clickable="true" selected="true" bounds="[80,735][160,800]" text="分析"/>
        </hierarchy>UI hierarchy dumped to: /dev/tty'''
        nav, scroll = bench.inspect_nav(xml, pkg)
        self.assertEqual(nav, {"首页": (40, 767, False), "分析": (120, 767, True)})
        self.assertEqual(scroll, [(0, 40, 400, 720)])
        with self.assertRaises(ValueError):
            bench.inspect_nav(xml, pkg + ".debug")


if __name__ == "__main__":
    unittest.main()
