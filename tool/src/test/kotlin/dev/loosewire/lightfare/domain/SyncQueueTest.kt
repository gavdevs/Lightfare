package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SyncQueueTest {
    private fun mark(ref: String, state: SyncState, at: Long = 0) =
        SyncMark(ref = ref, kind = SyncKind.ENTRY, state = state, at = at, rowId = 1)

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
        assertEquals(SyncState.QUEUED, SyncQueue.edited(SyncState.REJECTED))
        assertEquals(SyncState.QUEUED, SyncQueue.edited(SyncState.PUSHED))
        assertEquals(SyncState.QUEUED, SyncQueue.edited(SyncState.QUEUED))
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
