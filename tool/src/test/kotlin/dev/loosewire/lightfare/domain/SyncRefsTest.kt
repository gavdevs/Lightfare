package dev.loosewire.lightfare.domain

import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SyncRefsTest {
    @Test
    fun aDerivedRefIsStableAndNamesTheRow() {
        val ref = SyncRefs.derived(42, 1_765_468_800_000)
        assertEquals("lf:42:1765468800000", ref)
        assertEquals(ref, SyncRefs.derived(42, 1_765_468_800_000))
        assertTrue(ref.length <= SyncRefs.MAX_LENGTH)
    }

    @Test
    fun distinctRowsDeriveDistinctRefs() {
        val first = SyncRefs.derived(1, 100)
        val second = SyncRefs.derived(2, 100)
        val third = SyncRefs.derived(1, 101)
        assertEquals(3, setOf(first, second, third).size)
    }

    @Test
    fun aNewEntryRefIsAUuidAndNotReserved() {
        val ref = SyncRefs.newEntryRef()
        assertEquals(ref, UUID.fromString(ref).toString())
        assertFalse(SyncRefs.isReserved(ref))
        assertTrue(ref.length <= SyncRefs.MAX_LENGTH)
    }

    @Test
    fun waterAndWeightRefsCarryTheDay() {
        assertEquals("water:2026-12-11", SyncRefs.water("2026-12-11"))
        assertEquals("weight:2026-12-11", SyncRefs.weight("2026-12-11"))
    }

    @Test
    fun onlySyncPrefixesAreReserved() {
        assertTrue(SyncRefs.isReserved(SyncRefs.ORIGIN))
        assertTrue(SyncRefs.isReserved(SyncRefs.rejection("abc")))
        assertFalse(SyncRefs.isReserved("lf:1:2"))
        assertFalse(SyncRefs.isReserved("water:2026-12-11"))
    }
}
