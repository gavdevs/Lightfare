package dev.loosewire.lightfare.data

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Room cannot run on a JVM test, so this applies the v8 migration's own SQL to a real SQLite
 * database: the table is created empty, and the primary key on the date means saving twice in a
 * day keeps one row with the later value.
 */
class WeightMigrationTest {
    @Test
    fun savingTheSameDayTwiceKeepsOneRowWithTheLastValue() {
        val output = run(
            """
            import sqlite3, sys
            db = sqlite3.connect(':memory:')
            db.execute(sys.argv[1])
            upsert = ('INSERT INTO weights (date, kg, created_at) VALUES (?, ?, ?) '
                      'ON CONFLICT(date) DO UPDATE SET kg = excluded.kg, created_at = excluded.created_at')
            db.execute(upsert, ('2026-12-09', 129.0, 9))
            db.execute(upsert, ('2026-12-10', 128.8, 10))
            db.execute(upsert, ('2026-12-10', 128.4, 11))
            rows = db.execute('SELECT date, kg, created_at FROM weights ORDER BY date').fetchall()
            print(';'.join('%s|%s|%s' % row for row in rows))
            """.trimIndent(),
            WeightMigrationV8.CREATE_TABLE,
        )

        assertEquals("2026-12-09|129.0|9;2026-12-10|128.4|11", output)
    }

    private fun run(script: String, vararg sql: String): String {
        val process = ProcessBuilder("python3", "-c", script, *sql)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
        assertEquals(0, process.waitFor(), output)
        return output
    }
}
