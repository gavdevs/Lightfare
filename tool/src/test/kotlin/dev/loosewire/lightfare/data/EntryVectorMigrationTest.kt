package dev.loosewire.lightfare.data

import kotlin.test.Test
import kotlin.test.assertEquals

/** The v12 column is additive: a real SQLite database proves no entry lost a value to it. */
class EntryVectorMigrationTest {
    @Test
    fun theVectorColumnArrivesNullableAndLeavesEveryOldRowAlone() {
        val script = """
            import sqlite3, sys
            db = sqlite3.connect(':memory:')
            db.execute('CREATE TABLE entries (id INTEGER PRIMARY KEY NOT NULL, '
                       'date TEXT NOT NULL, meal TEXT NOT NULL, grams REAL NOT NULL, '
                       'energy_kcal REAL, created_at INTEGER NOT NULL)')
            db.execute('INSERT INTO entries VALUES (1, ?, ?, ?, ?, ?)',
                       ('2026-12-07', 'DINNER', 30.0, 60.9, 1765468800000))
            db.execute('INSERT INTO entries VALUES (2, ?, ?, ?, ?, ?)',
                       ('2026-12-07', 'LUNCH', 60.0, 0.0, 1765468800001))
            db.execute(sys.argv[1])
            columns = {row[1]: row for row in db.execute('PRAGMA table_info(entries)')}
            rows = list(db.execute('SELECT id, date, meal, grams, energy_kcal, created_at, per100g_json '
                                   'FROM entries ORDER BY id'))
            zero = db.execute('SELECT energy_kcal FROM entries WHERE id = 2').fetchone()[0]
            print('per100g_json' in columns, columns['per100g_json'][3])
            print('|'.join(str(value) for value in rows[0]))
            print('|'.join(str(value) for value in rows[1]))
            print(type(zero).__name__, zero)
        """.trimIndent()

        val process = ProcessBuilder(
            "python3",
            "-c",
            script,
            EntryVectorMigrationV12.ADD_COLUMN,
        ).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
        assertEquals(0, process.waitFor(), output)

        val lines = output.lines()
        // Present, and not NOT NULL: every existing row answers it with nothing.
        assertEquals("True 0", lines[0])
        assertEquals("1|2026-12-07|DINNER|30.0|60.9|1765468800000|None", lines[1])
        assertEquals("2|2026-12-07|LUNCH|60.0|0.0|1765468800001|None", lines[2])
        // A measured zero survives the new column instead of turning into "missing".
        assertEquals("float 0.0", lines[3])
    }
}
