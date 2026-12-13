import json
import pathlib
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[2]
SCHEMA_DIR = ROOT / "app" / "schemas" / "io.github.wskeei.swipegap.db.AppDb"
APP_DB = ROOT / "app" / "src" / "main" / "kotlin" / "io" / "github" / "wskeei" / "swipegap" / "db" / "AppDb.kt"


class RoomSchema33Test(unittest.TestCase):
    def load(self, version: int):
        path = SCHEMA_DIR / f"{version}.json"
        self.assertTrue(path.is_file(), f"missing Room schema {path}")
        with path.open(encoding="utf-8") as stream:
            return json.load(stream)

    @staticmethod
    def table(schema, name):
        return next(
            table for table in schema["database"]["entities"]
            if table["tableName"] == name
        )

    def test_schema_32_is_present_and_unchanged_shape(self):
        schema = self.load(32)
        self.assertEqual(32, schema["database"]["version"])
        action_log = self.table(schema, "action_log")
        self.assertNotIn("outcome", {column["columnName"] for column in action_log["fields"]})

    def test_schema_33_contains_both_feature_shapes(self):
        schema_32 = self.load(32)
        schema = self.load(33)
        self.assertEqual(33, schema["database"]["version"])
        self.assertTrue(schema.get("formatVersion"))
        self.assertTrue(schema["database"].get("identityHash"))
        self.assertEqual(
            {table["tableName"] for table in schema_32["database"]["entities"]},
            {table["tableName"] for table in schema["database"]["entities"]},
        )

        action_log = self.table(schema, "action_log")
        action_columns = {column["columnName"]: column for column in action_log["fields"]}
        for name in (
            "outcome",
            "matched_at",
            "subs_name_snapshot",
            "group_name_snapshot",
            "rule_name_snapshot",
        ):
            self.assertIn(name, action_columns)
        self.assertTrue(action_columns["outcome"]["notNull"])
        self.assertEqual("1", action_columns["outcome"]["defaultValue"])
        for name in ("subs_name_snapshot", "group_name_snapshot", "rule_name_snapshot"):
            self.assertFalse(action_columns[name].get("notNull", False))

        usage_record = self.table(schema, "usage_guard_record")
        usage_column_map = {column["columnName"]: column for column in usage_record["fields"]}
        usage_columns = set(usage_column_map)
        self.assertIn("last_usage_ended_at", usage_columns)
        self.assertIn("request_gap_ms", usage_columns)
        self.assertFalse(usage_column_map["last_usage_ended_at"].get("notNull", False))
        self.assertFalse(usage_column_map["request_gap_ms"].get("notNull", False))

        for table_name in ("action_log", "usage_guard_record", "self_control_attempt_event"):
            old_table = self.table(schema_32, table_name)
            new_table = self.table(schema, table_name)
            self.assertEqual(
                {index["name"] for index in old_table.get("indices", [])},
                {index["name"] for index in new_table.get("indices", [])},
            )

    def test_schema_33_has_a_non_destructive_upgrade_path(self):
        source = APP_DB.read_text(encoding="utf-8")
        self.assertIn("version = 33", source)
        self.assertIn("val MIGRATION_32_33", source)
        self.assertIn("Migration(32, 33)", source)
        self.assertIn(".addMigrations(MIGRATION_32_33)", source)
        self.assertIn("fallbackToDestructiveMigration(false)", source)
        self.assertIn("last_usage_ended_at INTEGER DEFAULT NULL", source)
        self.assertIn("request_gap_ms INTEGER DEFAULT NULL", source)


if __name__ == "__main__":
    unittest.main()
