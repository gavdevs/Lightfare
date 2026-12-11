package dev.loosewire.lightfare.data

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Room cannot run on a JVM test, so this applies the migration's own SQL to a real SQLite
 * database (the same way [dev.loosewire.lightfare.domain.SeedDatabaseTest] reads the shipped
 * catalogue's parts) and checks that a v3 settings row survives with fasting off and no custom
 * ceiling.
 */
class SettingsMigrationTest {
    @Test
    fun aVersionThreeSettingsRowSurvivesWithFastingOff() {
        val script = """
            import sqlite3, sys
            db = sqlite3.connect(':memory:')
            v3 = ('CREATE TABLE settings (id INTEGER PRIMARY KEY NOT NULL, '
                  'unit_system TEXT NOT NULL, height_cm REAL NOT NULL, weight_kg REAL NOT NULL, '
                  'age INTEGER NOT NULL, sex TEXT NOT NULL, activity TEXT NOT NULL, '
                  'goal_weight_kg REAL NOT NULL, goal_rate_kg_per_week REAL NOT NULL, '
                  'diet_preset TEXT NOT NULL, water_goal_ml REAL NOT NULL, '
                  'fasting_preset_hours INTEGER NOT NULL, '
                  "default_unit TEXT NOT NULL DEFAULT 'SERVING', updated_at INTEGER NOT NULL)")
            db.execute(v3)
            db.execute('INSERT INTO settings VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)',
                       ('IMPERIAL', 178.0, 75.0, 30, 'MALE', 'MODERATE', 70.0, -0.25,
                        'KETO', 2500.0, 18, 'GRAM', 12))
            db.execute(sys.argv[1])
            db.execute(sys.argv[2])
            row = db.execute('SELECT fasting_enabled, net_carb_ceiling_g, unit_system, '
                             'fasting_preset_hours, default_unit, updated_at '
                             'FROM settings WHERE id = 1').fetchone()
            print('|'.join('NULL' if value is None else str(value) for value in row))
        """.trimIndent()

        val process = ProcessBuilder(
            "python3",
            "-c",
            script,
            SettingsMigrationV4.ADD_FASTING_ENABLED,
            SettingsMigrationV4.ADD_NET_CARB_CEILING,
        ).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
        assertEquals(0, process.waitFor(), output)

        assertEquals("0|NULL|IMPERIAL|18|GRAM|12", output)
    }

    @Test
    fun anExistingSettingsRowReadsBackWithOnlineSearchOff() {
        val script = """
            import sqlite3, sys
            db = sqlite3.connect(':memory:')
            db.execute(
                'CREATE TABLE settings (id INTEGER PRIMARY KEY NOT NULL, '
                'unit_system TEXT NOT NULL, height_cm REAL NOT NULL, weight_kg REAL NOT NULL, '
                'age INTEGER NOT NULL, sex TEXT NOT NULL, activity TEXT NOT NULL, '
                'goal_weight_kg REAL NOT NULL, goal_rate_kg_per_week REAL NOT NULL, '
                'diet_preset TEXT NOT NULL, water_goal_ml REAL NOT NULL, '
                'water_container_ml REAL NOT NULL DEFAULT 250.0, '
                'fasting_preset_hours INTEGER NOT NULL, '
                "default_unit TEXT NOT NULL DEFAULT 'SERVING', "
                'updated_at INTEGER NOT NULL, '
                'fasting_enabled INTEGER NOT NULL DEFAULT 0, net_carb_ceiling_g REAL)')
            db.execute('INSERT INTO settings VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)',
                       ('IMPERIAL', 178.0, 75.0, 30, 'MALE', 'MODERATE', 70.0, -0.25,
                        'KETO', 2500.0, 250.0, 18, 'GRAM', 12, 1, None))
            db.execute(sys.argv[1])
            row = db.execute('SELECT fatsecret_enabled, fasting_enabled, unit_system, '
                             'fasting_preset_hours FROM settings WHERE id = 1').fetchone()
            print('|'.join('NULL' if value is None else str(value) for value in row))
        """.trimIndent()

        val process = ProcessBuilder(
            "python3",
            "-c",
            script,
            OnlineSearchMigrationV9.ADD_FAT_SECRET_ENABLED,
        ).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
        assertEquals(0, process.waitFor(), output)

        assertEquals("0|1|IMPERIAL|18", output)
    }

    @Test
    fun aVersionNineRowReadsTheFastingFeatureOnAndKeepsAlarmAndWindow() {
        val script = """
            import sqlite3, sys
            db = sqlite3.connect(':memory:')
            db.execute(
                'CREATE TABLE settings (id INTEGER PRIMARY KEY NOT NULL, '
                'fasting_preset_hours INTEGER NOT NULL, '
                'fasting_enabled INTEGER NOT NULL DEFAULT 0, '
                'fatsecret_enabled INTEGER NOT NULL DEFAULT 0)')
            db.execute('INSERT INTO settings VALUES (1, 18, 1, 0)')
            db.execute(sys.argv[1])
            row = db.execute('SELECT fasting_feature_on, fasting_enabled, '
                             'fasting_preset_hours FROM settings WHERE id = 1').fetchone()
            print('|'.join('NULL' if value is None else str(value) for value in row))
        """.trimIndent()

        val process = ProcessBuilder(
            "python3",
            "-c",
            script,
            FastingFeatureMigrationV10.ADD_FASTING_FEATURE_ON,
        ).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
        assertEquals(0, process.waitFor(), output)

        assertEquals("1|1|18", output)
    }
}
