package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SyncGateTest {
    private val hour = 60L * 60L * 1_000L

    @Test
    fun nothingHappensWhileSyncIsOffOrAnOriginIsMissing() {
        assertFalse(SyncGate.shouldAttempt(false, true, pending = 5, lastAttemptAt = null, now = 100))
        assertFalse(SyncGate.shouldAttempt(true, false, pending = 5, lastAttemptAt = null, now = 100))
    }

    @Test
    fun pendingWorkAlwaysTries() {
        assertTrue(SyncGate.shouldAttempt(true, true, pending = 1, lastAttemptAt = 100, now = 101))
    }

    @Test
    fun anHourlyPullHappensWithNothingQueued() {
        assertTrue(SyncGate.shouldAttempt(true, true, pending = 0, lastAttemptAt = null, now = 100))
        assertTrue(
            SyncGate.shouldAttempt(true, true, pending = 0, lastAttemptAt = 100, now = 100 + hour + 1),
        )
        assertFalse(
            SyncGate.shouldAttempt(true, true, pending = 0, lastAttemptAt = 100, now = 100 + hour),
        )
    }

    @Test
    fun theSixtySecondDebounceCoversTheGapAcrossScreens() {
        assertTrue(SyncGate.shouldStartAfterRecentAttempt(null, now = 100))
        assertFalse(SyncGate.shouldStartAfterRecentAttempt(100, now = 100 + 30_000))
        assertTrue(SyncGate.shouldStartAfterRecentAttempt(100, now = 100 + 60_000))
    }
}
