import importlib.util
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

path = Path(__file__).resolve().parents[1] / "check_i18n.py"
spec = importlib.util.spec_from_file_location("sg_i18n", path)
i18n = importlib.util.module_from_spec(spec)
spec.loader.exec_module(i18n)


class BilingualContract(unittest.TestCase):
    def test_formats(self):
        sig = i18n.signature
        self.assertEqual(sig("%1$s: %2$d%%"), sig("%2$d%% (%1$s)"))
        self.assertNotEqual(sig("%1$s %2$d"), sig("%1$d %2$s"))
        self.assertEqual(sig("%1$s / %<s"), sig("%s"))
        self.assertNotEqual(sig("Count {count}"), sig("Count {name}"))
        self.assertEqual(sig("%1$tF %n"), sig("%tF"))

    def test_both_shapes(self):
        with TemporaryDirectory() as d:
            res = Path(d)
            def put(lang, data):
                p = res / lang
                p.mkdir(exist_ok=True)
                (p/"strings.xml").write_text("<resources>"+data+"</resources>")
            put("values", '<plurals name="days"><item quantity="other">%d 天</item></plurals>')
            self.assertTrue(i18n.parity(res))
            put("values-en", '<plurals name="days"><item quantity="one">%d day</item><item quantity="other">%d days</item></plurals>')
            self.assertEqual(i18n.parity(res), [])
            put("values-en", '<plurals name="days"><item quantity="other">%s days</item></plurals>')
            self.assertTrue(i18n.parity(res))
            put("values", '<string name="a">A</string><string name="b">B</string>')
            put("values-en", '<string name="a">A</string>')
            self.assertTrue(i18n.parity(res))
            put("values-en", '<string name="a">A</string><string name="b">B</string>')
            put("values-zh", '<string name="a">甲</string><string name="b">乙</string>')
            self.assertEqual(i18n.parity(res), [])

    def test_multiline_and_boundaries(self):
        src = '''// Text("comment")
                if (rule == "推荐") logger.debug("未命中")
                Text(
                    """Count today"""
                )
                icon(contentDescription =
                  "返回"
                )
                Text(stringResource(R.string.some_id))
                Text(userSuppliedTitle)
                '''
        self.assertEqual([r[1] for r in i18n.raw_sinks(src)], ["Text", "contentDescription"])

    def test_product_tree_has_bilingual_resources_and_no_direct_copy(self):
        self.assertEqual(i18n.check(i18n.ROOT), [], "run python3 scripts/check_i18n.py for file:line findings")
