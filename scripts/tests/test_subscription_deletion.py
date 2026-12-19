"""Exercise the Room deletion guard with a real SQLite database and release schema."""
import json
import re
import sqlite3
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CODE = ROOT / "app/src/main/kotlin/io/github/wskeei/swipegap"
SCHEMAS = ROOT / "app/schemas/io.github.wskeei.swipegap.db.AppDb"
NOW = 7500


def room_query():
    source = (CODE / "data/SubsItem.kt").read_text(encoding="utf-8")
    # Match the query attached to this method, not a copy of its SQL in the test.
    declaration = source.index("suspend fun userDeletableIds(")
    annotation = source[:declaration].rsplit("@Query(", 1)[1]
    match = re.fullmatch(r'\s*"""([\s\S]+?)"""\s*,?\s*\)\s*', annotation)
    if match is None:
        raise AssertionError("Could not locate the Room userDeletableIds SQL")
    return match.group(1)


class SubscriptionDeletionTest(unittest.TestCase):
    def setUp(self):
        self.db = sqlite3.connect(":memory:")
        self.addCleanup(self.db.close)
        schema_file = max(SCHEMAS.glob("[0-9]*.json"), key=lambda p: int(p.stem))
        schema = json.loads(schema_file.read_text(encoding="utf-8"))["database"]
        for t in schema["entities"]:
            name = t["tableName"]
            if name in ("subs_item", "constraint_config"):
                self.db.execute(t["createSql"].replace("${TABLE_NAME}", name))
        self.db.executemany(
            "INSERT INTO subs_item(id,ctime,mtime,enable,enable_update,`order`) "
            "VALUES (?,0,0,1,1,0)", [(i,) for i in (-2, -1, 10, 11, 12, 13, 14, 15, 16, 17)]
        )
        self.db.executemany(
            "INSERT INTO constraint_config(target_type,subs_id,app_id,group_key,lock_end_time,"
            "enable_intercept) VALUES (?,?,?,?,?,?)",
            [
                (1, 10, None, None, NOW + 1, 0),       # subscription
                (0, 11, "test.app", None, NOW + 1, 0), # app
                (2, 12, "test.app", 5, NOW + 1, 0),    # per-app rule
                (2, 13, None, 7, NOW + 1, 0),          # global rule
                (1, 14, None, None, NOW - 1, 0),       # expired
                (0, 15, "test.app", None, NOW, 0),     # exactly expired
                (2, 16, None, 7, 0, 1),                # pause config, not a lock
            ],
        )

    def eligible(self, *ids):
        # Room expands collection parameters before binding; preserve scalar binds.
        bindings = {"localId": -2, "now": NOW}
        slots = []
        for n, value in enumerate(ids):
            key = "candidate" + str(n)
            bindings[key] = value
            slots.append(":" + key)
        sql = re.sub(r":ids\b", ",".join(slots) if slots else "NULL", room_query())
        return sorted(row[0] for row in self.db.execute(sql, bindings))

    def test_only_selected_unlocked_existing_ids_are_returned(self):
        self.assertEqual(self.eligible(-2, -1, 10, 11, 12, 13, 14, 15, 16, 999), [-1, 14, 15, 16])
        self.assertEqual(self.eligible(10, 11, 12, 13, -2, 999), [])
        self.assertEqual(self.eligible(), [])
        self.assertEqual(self.eligible(17, 17), [17])

    def test_a_new_lock_changes_the_result_at_confirmation_time(self):
        self.assertEqual(self.eligible(14), [14])
        self.db.execute(
            "INSERT INTO constraint_config(target_type,subs_id,app_id,group_key,"
            "lock_end_time,enable_intercept) VALUES (2,14,NULL,7,?,0)", (NOW + 1,)
        )
        self.assertEqual(self.eligible(14), [])

    def test_user_removal_rechecks_inside_transaction(self):
        source = (CODE / "util/SubsState.kt").read_text(encoding="utf-8")
        start = source.index("fun removeSubscriptions(")
        # Scope to the removal function so an unrelated transaction cannot pass.
        body = re.split(r"\n(?:private |internal )?(?:suspend )?fun ", source[start:], maxsplit=1)[0]
        self.assertRegex(body, r"DbSet\.withTransaction\s*\{[\s\S]*?userDeletableIds\([\s\S]*?deleteById\(")
