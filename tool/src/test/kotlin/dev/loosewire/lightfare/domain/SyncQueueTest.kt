package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SyncQueueTest {
    private fun mark(ref: String, state: SyncState, at: Long = 0) =
        SyncMark(ref = ref, kind = SyncKind.ENTRY, state = state, at = at, rowId = 1)

    private fun weightMark(date: String, state: SyncState, at: Long = 0) =
        SyncMark(ref = SyncRefs.weight(date), kind = SyncKind.WEIGHT, state = state, at = at, rowId = null)

    @Test
    fun pendingIsQueuedPlusTombstone() {
        val marks = listOf(
            mark("a", SyncState.QUEUED),
            mark("b", SyncState.TOMBSTONE),
            mark("c", SyncState.PUSHED),
            mark("d", SyncState.TOMBSTONE_PUSHED),
            mark("e", SyncState.REJECTED),
            mark("f", SyncState.SET),
        )
        assertEquals(listOf("a", "b"), SyncQueue.pending(marks).map { it.ref })
    }

    @Test
    fun anEditAlwaysQueuesTheRowAgain() {
        assertEquals(SyncState.QUEUED, SyncQueue.edited())
    }

    @Test
    fun unmarkedWeightsSelectOnlyDatesWithNoMarkOfAnyStateOldestFirst() {
        val marks = listOf(
            weightMark("2026-12-10", SyncState.QUEUED),
            weightMark("2026-12-11", SyncState.REJECTED),
            weightMark("2026-12-12", SyncState.PUSHED),
            mark("an-entry", SyncState.QUEUED),
        )
        val dates = listOf("2026-12-12", "2026-12-09", "2026-12-10", "2026-12-11", "2026-12-13")

        assertEquals(
            listOf("2026-12-09", "2026-12-13"),
            SyncQueue.unmarkedWeights(dates, marks, limit = 10),
        )
    }

    @Test
    fun unmarkedWeightsAreBoundedAndContinueFromTheEarliest() {
        val dates = listOf("2026-12-11", "2026-12-09", "2026-12-12", "2026-12-10")

        val first = SyncQueue.unmarkedWeights(dates, emptyList(), limit = 2)
        assertEquals(listOf("2026-12-09", "2026-12-10"), first)

        // The next attempt sees the marks the first wrote and continues, skipping nothing.
        val marks = first.map { weightMark(it, SyncState.PUSHED) }
        assertEquals(
            listOf("2026-12-11", "2026-12-12"),
            SyncQueue.unmarkedWeights(dates, marks, limit = 2),
        )
    }

    @Test
    fun aZeroLimitSelectsNothing() {
        assertTrue(SyncQueue.unmarkedWeights(listOf("2026-12-09"), emptyList(), limit = 0).isEmpty())
    }

    @Test
    fun anOrphanWeightMarkIsDroppedAndAStoredOneIsKept() {
        val marks = listOf(
            weightMark("2026-12-09", SyncState.QUEUED),
            weightMark("2026-12-10", SyncState.PUSHED),
        )

        assertEquals(
            listOf("weight:2026-12-10"),
            SyncQueue.orphanWeightRefs(marks, storedDates = setOf("2026-12-09")),
        )
        assertTrue(
            SyncQueue.orphanWeightRefs(
                marks,
                storedDates = setOf("2026-12-09", "2026-12-10"),
            ).isEmpty(),
        )
    }

    @Test
    fun tombstonesPruneOnlyAMonthAfterTheyWerePushed() {
        val now = 10_000_000_000L
        val old = mark("old", SyncState.TOMBSTONE_PUSHED, now - SyncQueue.RETENTION_MS - 1)
        val fresh = mark("fresh", SyncState.TOMBSTONE_PUSHED, now - SyncQueue.RETENTION_MS + 1)
        val queued = mark("queued", SyncState.QUEUED, 0)
        val pruned = SyncQueue.prunable(listOf(old, fresh, queued), now)
        assertEquals(listOf("old"), pruned.map { it.ref })
        assertTrue(SyncQueue.prunable(listOf(fresh), now).isEmpty())
    }
}
