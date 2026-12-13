package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The window is a property of what asked for the pull; only an explicit sync takes the month. */
class SyncWindowTest {
    private val today = "2026-12-11"

    @Test
    fun theAutomaticAttemptKeepsItsWeek() {
        val range = SyncWindow.range(SyncTrigger.AUTOMATIC, today)
        assertEquals("2026-12-05", range.from)
        assertEquals(today, range.to)
        assertEquals(7, range.days)
        assertEquals(SyncWindow.AUTOMATIC_DAYS, range.days)
    }

    @Test
    fun anExplicitSyncAsksForTheContractsWholeWindow() {
        val range = SyncWindow.range(SyncTrigger.EXPLICIT, today)
        assertEquals("2026-11-11", range.from)
        assertEquals(today, range.to)
        assertEquals(31, range.days)
        assertEquals(SyncWindow.EXPLICIT_DAYS, range.days)
    }

    @Test
    fun oneDayIsFromAndToTheSameDate() {
        val range = SyncWindow.range(SyncTrigger.DAY, today, openDate = "2026-12-07")
        assertEquals("2026-12-07", range.from)
        assertEquals("2026-12-07", range.to)
        assertEquals(1, range.days)
        assertTrue(range.singleDay)
        // Without an open date the day pull is today, never an empty range.
        assertEquals(SyncRange(today, today), SyncWindow.range(SyncTrigger.DAY, today))
    }

    @Test
    fun noAutomaticPathEverExceedsSevenDays() {
        for (offset in 0L..3L) {
            val day = DayKey.shift(today, offset)
            val range = SyncWindow.range(SyncTrigger.AUTOMATIC, day)
            assertTrue(range.days <= SyncWindow.AUTOMATIC_DAYS, "offset $offset asked for ${range.days}")
            assertTrue(range.days <= 7, "offset $offset asked for ${range.days}")
        }
    }

    @Test
    fun onlyAnExplicitSyncReachesTheCapAndNothingExceedsIt() {
        SyncTrigger.entries.forEach { trigger ->
            val range = SyncWindow.range(trigger, today, openDate = "2026-12-07")
            assertTrue(range.days in 1..SyncWindow.EXPLICIT_DAYS, "$trigger asked for ${range.days}")
        }
    }
}
