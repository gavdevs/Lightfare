package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SyncReconcileTest {
    private val date = "2026-12-11"

    private fun server(ref: String, updatedAt: Long, grams: Double = 60.0) = ServerEntry(
        ref = ref,
        date = date,
        meal = "breakfast",
        name = "Oats",
        grams = grams,
        totals = null,
        updatedAt = updatedAt,
    )

    private fun local(id: Long, ref: String, updatedAt: Long, queued: Boolean) =
        LocalEntry(id = id, ref = ref, updatedAt = updatedAt, queued = queued)

    private fun day(
        entries: List<ServerEntry> = emptyList(),
        deleted: List<String> = emptyList(),
        water: Double? = null,
        weight: Double? = null,
    ) = ServerDay(date, entries, deleted, water, weight)

    @Test
    fun anUnknownRefInserts() {
        val decision = SyncReconcile.decide(emptyList(), day(entries = listOf(server("a", 10))), emptyList())
        assertEquals(listOf("a"), decision.insert.map { it.ref })
    }

    @Test
    fun aQueuedLocalRowWins() {
        val decision = SyncReconcile.decide(
            local = listOf(local(1, "a", 10, queued = true)),
            day = day(entries = listOf(server("a", 99))),
            marks = emptyList(),
        )
        assertEquals(emptyList(), decision.insert)
        assertEquals(emptyList(), decision.adopt)
    }

    @Test
    fun aNewerServerRowIsAdopted() {
        val newer = SyncReconcile.decide(
            local = listOf(local(1, "a", 10, queued = false)),
            day = day(entries = listOf(server("a", 11))),
            marks = emptyList(),
        )
        assertEquals(listOf(1L to server("a", 11)), newer.adopt)

        val older = SyncReconcile.decide(
            local = listOf(local(1, "a", 10, queued = false)),
            day = day(entries = listOf(server("a", 10))),
            marks = emptyList(),
        )
        assertEquals(emptyList(), older.adopt)
    }

    @Test
    fun aServerDeleteDropsOnlyAPushedLocalRow() {
        val pushed = SyncReconcile.decide(
            local = listOf(local(1, "a", 10, queued = false)),
            day = day(deleted = listOf("a")),
            marks = emptyList(),
        )
        assertEquals(listOf(1L), pushed.deleteIds)

        val queued = SyncReconcile.decide(
            local = listOf(local(1, "a", 10, queued = true)),
            day = day(deleted = listOf("a")),
            marks = emptyList(),
        )
        assertEquals(emptyList(), queued.deleteIds)
    }

    @Test
    fun waterAndWeightAreAdoptedOnlyWithoutAQueuedMark() {
        val waterMark = SyncMark("water:$date", SyncKind.WATER, SyncState.QUEUED, 5, null)
        val queued = SyncReconcile.decide(
            local = emptyList(),
            day = day(water = 1750.0, weight = 84.2),
            marks = listOf(waterMark),
        )
        assertNull(queued.waterAdopt)
        assertEquals(84.2, queued.weightAdopt)

        val clean = SyncReconcile.decide(
            local = emptyList(),
            day = day(water = 1750.0, weight = 84.2),
            marks = emptyList(),
        )
        assertEquals(1750.0, clean.waterAdopt)
        assertEquals(84.2, clean.weightAdopt)
    }
}
