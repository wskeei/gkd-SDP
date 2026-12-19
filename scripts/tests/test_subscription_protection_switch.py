"""An active child lock protects its parent switch without inventing an enabled state."""
import re
import sqlite3
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2] / "app/src/main/kotlin/io/github/wskeei/swipegap"


class SubscriptionProtectionSwitchTest(unittest.TestCase):
    def test_room_guard_for_parent_child_and_stale_toggles(self):
        source = (ROOT / "data/SubsItem.kt").read_text()
        annotation = source.split("suspend fun canTurnOff(", 1)[0].rsplit("@Query(", 1)[1]
        sql = re.fullmatch(r'\s*"""(.*?)"""\s*\)\s*', annotation, re.S)[1]
        with sqlite3.connect(":memory:") as db:
            db.executescript("""
                CREATE TABLE subs_item(id INTEGER, enable INTEGER);
                CREATE TABLE constraint_config(subs_id INTEGER, target_type INTEGER, lock_end_time INTEGER);
                INSERT INTO subs_item VALUES(8, 1), (9, 0);
                INSERT INTO constraint_config VALUES(99, 0, 1000);
            """)
            def allowed(sub, now):
                return bool(db.execute(sql, {"id": sub, "now": now}).fetchone()[0])

            self.assertTrue(allowed(8, 100))
            self.assertFalse(allowed(9, 100))   # Already off: do not consume quota.
            self.assertFalse(allowed(404, 100))
            for target in [0, 1, 2]:            # app, subscription, rule group
                with self.subTest(target=target):
                    db.execute("INSERT INTO constraint_config VALUES(8, ?, 110)", (target,))
                    self.assertFalse(allowed(8, 109))
                    self.assertTrue(allowed(8, 110))
                    db.execute("DELETE FROM constraint_config WHERE subs_id=8")

    def test_ui_keeps_actual_state_and_quota_guard(self):
        row = (ROOT / "ui/component/SubsItemCard.kt").read_text()
        self.assertIn("checked = subsItem.enable,", row)
        self.assertIn("enabled = !subsItem.enable || !isLocked,", row)
        page = (ROOT / "ui/home/SubsManagePage.kt").read_text()
        self.assertRegex(page, r"if \(checked\) \{\s*DbSet.subsItemDao.updateEnable\(subItem.id, true\)")
        self.assertRegex(page, r"(?s)DbSet.withTransaction \{\s*if \(!DbSet.subsItemDao.canTurnOff\(.*?"
                               r"return@withTransaction.*?tryConsumeForDisable\(\).*?if \(!attempt.allowed\).*?"
                               r"return@withTransaction.*?updateEnable\(subItem.id, false\)")
