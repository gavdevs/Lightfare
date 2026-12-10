package dev.loosewire.lightfare.data

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Room cannot run on a JVM test, so this applies the v5 migration SQL to a real SQLite database
 * and exercises the skip round trip: skip reads back, unskip removes only the flag, and the
 * logged entry is untouched throughout.
 */
class MealSkipMigrationTest {
    @Test
    fun skippingAndUnskippingLeavesEntriesAlone() {
        val script = """
            import sqlite3, sys
            db = sqlite3.connect(':memory:')
            db.execute('CREATE TABLE entries (id INTEGER PRIMARY KEY, date TEXT, meal TEXT, name TEXT)')
            db.execute(sys.argv[1])
            db.execute("INSERT INTO entries VALUES (1, '2026-12-10', 'LUNCH', 'Soup')")
            db.execute("INSERT INTO meal_skips VALUES ('2026-12-10', 'LUNCH', 5)")
            skipped = db.execute("SELECT meal FROM meal_skips WHERE date = '2026-12-10' ORDER BY meal").fetchall()
            lunch_entries = db.execute("SELECT COUNT(*) FROM entries WHERE date = '2026-12-10'").fetchone()[0]
            breakfast = db.execute("SELECT COUNT(*) FROM meal_skips WHERE date = '2026-12-10' AND meal = 'BREAKFAST'").fetchone()[0]
            print('|'.join((str(skipped), str(lunch_entries), str(breakfast))))
            db.execute("DELETE FROM meal_skips WHERE date = '2026-12-10' AND meal = 'LUNCH'")
            print('|'.join((str(db.execute("SELECT COUNT(*) FROM meal_skips").fetchone()[0]),
                           str(db.execute("SELECT COUNT(*) FROM entries").fetchone()[0]))))
        """.trimIndent()

        val process = ProcessBuilder("python3", "-c", script, MealSkipMigrationV5.CREATE_TABLE)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
        assertEquals(0, process.waitFor(), output)

        assertEquals("[('LUNCH',)]|1|0\n0|1", output)
    }
}
