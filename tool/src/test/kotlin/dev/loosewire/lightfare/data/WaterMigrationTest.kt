package dev.loosewire.lightfare.data

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Room cannot run on a JVM test, so these apply the v6 migration's own SQL to a real SQLite
 * database: legacy per-press rows collapse into one daily total, and the new primary key means
 * rewriting the same day can never accumulate a second row.
 */
class WaterMigrationTest {
    @Test
    fun legacyPerPressRowsBecomeOneDailyTotal() {
        val output = run(
            """
            import sqlite3, sys
            db = sqlite3.connect(':memory:')
            db.execute('CREATE TABLE water (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, '
                       'date TEXT NOT NULL, millilitres REAL NOT NULL, created_at INTEGER NOT NULL)')
            ${settingsTable()}
            db.execute('INSERT INTO settings VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)',
                       ('IMPERIAL', 178.0, 75.0, 30, 'MALE', 'MODERATE', 70.0, -0.25,
                        'KETO', 2500.0, 18, 'GRAM', 12, 1, 45.0))
            for created_at in (1, 2, 3):
                db.execute('INSERT INTO water (date, millilitres, created_at) '
                           "VALUES ('2026-12-09', 250.0, ?)", (created_at,))
            db.execute('INSERT INTO water (date, millilitres, created_at) '
                       "VALUES ('2026-12-10', 500.0, 9)")
            for sql in sys.argv[1:]:
                db.execute(sql)
            rows = db.execute('SELECT date, millilitres, updated_at FROM water '
                              'ORDER BY date').fetchall()
            print(';'.join('%s|%s|%s' % row for row in rows))
            container, goal = db.execute('SELECT water_container_ml, water_goal_ml '
                                         'FROM settings').fetchone()
            print('%s|%s' % (container, goal))
            """.trimIndent(),
            WaterMigrationV6.CREATE_TOTAL_TABLE,
            WaterMigrationV6.SUM_LEGACY,
            WaterMigrationV6.DROP_LEGACY,
            WaterMigrationV6.RENAME,
            WaterMigrationV6.ADD_CONTAINER,
        )

        assertEquals(
            "2026-12-09|750.0|3;2026-12-10|500.0|9\n250.0|2500.0",
            output,
        )
    }

    @Test
    fun writingTheSameDayTwiceKeepsOneRowWithTheLastTotal() {
        val output = run(
            """
            import sqlite3, sys
            db = sqlite3.connect(':memory:')
            db.execute('CREATE TABLE water (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, '
                       'date TEXT NOT NULL, millilitres REAL NOT NULL, created_at INTEGER NOT NULL)')
            ${settingsTable()}
            db.execute('INSERT INTO settings VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)',
                       ('METRIC', 178.0, 75.0, 30, 'MALE', 'MODERATE', 70.0, -0.25,
                        'BALANCED', 2500.0, 16, 'SERVING', 1, 0, None))
            for sql in sys.argv[1:]:
                db.execute(sql)
            upsert = ('INSERT INTO water (date, millilitres, updated_at) VALUES (?, ?, ?) '
                      'ON CONFLICT(date) DO UPDATE SET '
                      'millilitres = excluded.millilitres, updated_at = excluded.updated_at')
            db.execute(upsert, ('2026-12-09', 500.0, 10))
            db.execute(upsert, ('2026-12-09', 750.0, 11))
            count, millilitres, updated_at = db.execute(
                "SELECT COUNT(*), millilitres, updated_at FROM water WHERE date = '2026-12-09'"
            ).fetchone()
            print('%s|%s|%s' % (count, millilitres, updated_at))
            """.trimIndent(),
            WaterMigrationV6.CREATE_TOTAL_TABLE,
            WaterMigrationV6.SUM_LEGACY,
            WaterMigrationV6.DROP_LEGACY,
            WaterMigrationV6.RENAME,
            WaterMigrationV6.ADD_CONTAINER,
        )

        assertEquals("1|750.0|11", output)
    }

    private fun run(script: String, vararg sql: String): String {
        val process = ProcessBuilder("python3", "-c", script, *sql)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
        assertEquals(0, process.waitFor(), output)
        return output
    }

    /** One line: the surrounding script is indent-sensitive and this block is interpolated. */
    private fun settingsTable(): String =
        "db.execute('CREATE TABLE settings (id INTEGER PRIMARY KEY NOT NULL, ' " +
            "'unit_system TEXT NOT NULL, height_cm REAL NOT NULL, weight_kg REAL NOT NULL, ' " +
            "'age INTEGER NOT NULL, sex TEXT NOT NULL, activity TEXT NOT NULL, ' " +
            "'goal_weight_kg REAL NOT NULL, goal_rate_kg_per_week REAL NOT NULL, ' " +
            "'diet_preset TEXT NOT NULL, water_goal_ml REAL NOT NULL, ' " +
            "'fasting_preset_hours INTEGER NOT NULL, ' " +
            "\"default_unit TEXT NOT NULL DEFAULT 'SERVING', updated_at INTEGER NOT NULL, \" " +
            "'fasting_enabled INTEGER NOT NULL DEFAULT 0, net_carb_ceiling_g REAL)')"
}
