package dev.loosewire.lightfare.data

import kotlin.test.Test
import kotlin.test.assertEquals

/** The migration is its own SQL, so a real SQLite database can prove it in a JVM test. */
class SyncMigrationTest {
    @Test
    fun theMigrationAddsTheQueueAndLeavesEveryOldRowAlone() {
        val script = """
            import sqlite3, sys
            db = sqlite3.connect(':memory:')
            db.execute('CREATE TABLE entries (id INTEGER PRIMARY KEY NOT NULL, '
                       'date TEXT NOT NULL, created_at INTEGER NOT NULL)')
            db.execute('INSERT INTO entries VALUES (1, ?, ?)', ('2026-12-11', 1765468800000))
            db.execute('CREATE TABLE water (date TEXT PRIMARY KEY NOT NULL, '
                       'millilitres REAL NOT NULL, updated_at INTEGER NOT NULL)')
            db.execute('INSERT INTO water VALUES (?, ?, ?)', ('2026-12-11', 1750.0, 1765468800000))
            db.execute('CREATE TABLE weights (date TEXT PRIMARY KEY NOT NULL, '
                       'kg REAL NOT NULL, created_at INTEGER NOT NULL)')
            db.execute('INSERT INTO weights VALUES (?, ?, ?)', ('2026-12-11', 84.2, 1765468800000))
            db.execute('CREATE TABLE settings (id INTEGER PRIMARY KEY NOT NULL, unit_system TEXT NOT NULL)')
            db.execute('INSERT INTO settings VALUES (1, ?)', ('METRIC',))
            db.execute('CREATE TABLE targets (id INTEGER PRIMARY KEY NOT NULL, kcal REAL NOT NULL)')
            db.execute('INSERT INTO targets VALUES (1, 2100.0)')
            db.execute(sys.argv[1])
            db.execute(sys.argv[2])
            tables = [row[0] for row in db.execute(
                "SELECT name FROM sqlite_master WHERE type='table' ORDER BY name")]
            indexes = [row[0] for row in db.execute(
                "SELECT name FROM sqlite_master WHERE type='index' AND tbl_name='sync_marks'")]
            db.execute("INSERT INTO sync_marks VALUES (?, ?, ?, ?, ?, ?)",
                       ('lf:1:1765468800000', 'entry', 'queued', 1765468800000, 1, None))
            found = db.execute('SELECT ref, kind, state, row_id FROM sync_marks WHERE row_id = 1').fetchone()
            counts = (
                db.execute('SELECT COUNT(*) FROM entries').fetchone()[0],
                db.execute('SELECT COUNT(*) FROM water').fetchone()[0],
                db.execute('SELECT COUNT(*) FROM weights').fetchone()[0],
                db.execute('SELECT COUNT(*) FROM settings').fetchone()[0],
                db.execute('SELECT COUNT(*) FROM targets').fetchone()[0],
            )
            print('sync_marks' in tables, 'index_sync_marks_row_id' in indexes)
            print('|'.join(str(value) for value in found))
            print('|'.join(str(value) for value in counts))
        """.trimIndent()

        val process = ProcessBuilder(
            "python3",
            "-c",
            script,
            SyncMarksMigrationV11.CREATE_TABLE,
            SyncMarksMigrationV11.CREATE_INDEX,
        ).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
        assertEquals(0, process.waitFor(), output)

        val lines = output.lines()
        assertEquals("True True", lines[0])
        assertEquals("lf:1:1765468800000|entry|queued|1", lines[1])
        assertEquals("1|1|1|1|1", lines[2])
    }
}
