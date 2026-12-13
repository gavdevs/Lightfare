package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** When the day bar draws its one sync action, and what it reads while it runs. */
class SyncDayActionTest {
    @Test
    fun anEmptyDayWithSyncOnOffersTheAction() {
        assertTrue(SyncDayAction.shown(loaded = true, syncOn = true, entries = 0))
    }

    @Test
    fun syncOffNeverOffersIt() {
        assertFalse(SyncDayAction.shown(loaded = true, syncOn = false, entries = 0))
    }

    @Test
    fun aDayWithEntriesDrawsNoControlAtAll() {
        // Absent, not disabled: there is no third state to grey out.
        assertFalse(SyncDayAction.shown(loaded = true, syncOn = true, entries = 1))
        assertFalse(SyncDayAction.shown(loaded = false, syncOn = true, entries = 0))
    }

    @Test
    fun theLabelSaysWhatItIsDoing() {
        assertEquals("SYNC DAY", SyncDayAction.label(syncing = false))
        assertEquals("SYNCING", SyncDayAction.label(syncing = true))
    }
}
