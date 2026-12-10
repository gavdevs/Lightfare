package dev.loosewire.lightfare.data

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Room cannot run on a JVM test, so these apply the v7 migration's own SQL to a real SQLite
 * database: an existing entry survives with a null remote id, and the new cache tables are usable.
 */
class RemoteFoodMigrationTest {
    @Test
    fun existingEntriesSurviveAndTheRemoteCacheIsUsable() {
        val script = """
            import sqlite3, sys
            db = sqlite3.connect(':memory:')
            db.execute('CREATE TABLE entries (id INTEGER PRIMARY KEY, date TEXT, meal TEXT, name TEXT)')
            db.execute("INSERT INTO entries VALUES (1, '2026-12-10', 'LUNCH', 'Rice')")
            for sql in sys.argv[1:]:
                db.execute(sql)
            db.execute("UPDATE entries SET remote_food_id = '42' WHERE id = 1")
            db.execute("INSERT INTO remote_foods VALUES "
                       "('42', 'Peanut Butter', 'Skippy', '{\"energyKcal\":588.0}', '[]', 1)")
            db.execute("INSERT INTO remote_barcodes VALUES "
                       "('012345678905', '42', 'Peanut Butter', 1)")
            print('|'.join(str(v) for v in db.execute(
                'SELECT id, name, remote_food_id FROM entries').fetchone()))
            print('%s|%s' % (
                db.execute('SELECT COUNT(*) FROM remote_foods').fetchone()[0],
                db.execute('SELECT COUNT(*) FROM remote_barcodes').fetchone()[0]))
        """.trimIndent()

        val process = ProcessBuilder(
            "python3",
            "-c",
            script,
            RemoteFoodMigrationV7.CREATE_FOODS,
            RemoteFoodMigrationV7.ADD_ENTRY_COLUMN,
            RemoteFoodMigrationV7.CREATE_BARCODES,
        ).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
        assertEquals(0, process.waitFor(), output)

        assertEquals("1|Rice|42\n1|1", output)
    }
}
