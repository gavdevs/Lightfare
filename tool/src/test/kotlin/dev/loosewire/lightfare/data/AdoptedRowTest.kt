package dev.loosewire.lightfare.data

import dev.loosewire.lightfare.domain.AdoptedRow
import dev.loosewire.lightfare.domain.NutrientAmounts
import dev.loosewire.lightfare.domain.ServerEntry
import dev.loosewire.lightfare.domain.SyncKind
import dev.loosewire.lightfare.domain.SyncMark
import dev.loosewire.lightfare.domain.SyncMicro
import dev.loosewire.lightfare.domain.SyncQueue
import dev.loosewire.lightfare.domain.SyncRefs
import dev.loosewire.lightfare.domain.SyncState
import dev.loosewire.lightfare.domain.SyncTotals
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * A row logged on the web arrives as totals and grams. It must become a row this phone can edit:
 * the vector is derived once and stored, the row is never looked up in the catalogue, and the
 * re-portion is pushed back on the reference the server already knows.
 */
class AdoptedRowTest {
    private val date = "2026-12-07"

    /** What the web row's numbers are per 100 g, so every portion below is self-consistent. */
    private val chicken = NutrientAmounts(
        energyKcal = 203.0,
        proteinG = 28.0,
        fatG = 11.0,
        carbohydrateG = 0.0,
        sugarsG = 0.0,
        sodiumMg = 90.0,
        ironMg = 1.0,
    )

    private fun totalsAt(grams: Double) = SyncTotals(
        kcal = chicken.forGrams(grams).energyKcal,
        proteinG = chicken.forGrams(grams).proteinG,
        carbsG = chicken.forGrams(grams).carbohydrateG,
        fatG = chicken.forGrams(grams).fatG,
        fiberG = null,
        sugarG = chicken.forGrams(grams).sugarsG,
        sodiumMg = chicken.forGrams(grams).sodiumMg,
        micros = mapOf("iron_mg" to SyncMicro("Iron", "mg", chicken.forGrams(grams).ironMg)),
    )

    private fun server(grams: Double = 30.0) = ServerEntry(
        ref = "9f2c-web",
        date = date,
        meal = "dinner",
        name = "Chicken thigh",
        grams = grams,
        totals = totalsAt(grams),
        updatedAt = 1_765_468_800_000L,
    )

    @Test
    fun anAdoptedRowIsDerivedOnceAndKeepsNoCatalogueId() {
        val adopted = server().toEntryEntity()

        assertNotNull(adopted)
        assertNull(adopted.foodId)
        assertNull(adopted.remoteFoodId)
        // Stored with the row, not recomputed from a food that does not exist on this phone.
        assertNotNull(adopted.per100gJson)
        val vector = adopted.per100g()
        assertNotNull(vector)
        assertEquals(203.0, vector.energyKcal!!, 1e-9)
        assertEquals(28.0, vector.proteinG!!, 1e-9)
        assertEquals(11.0, vector.fatG!!, 1e-9)
        // 0 is a measured zero here and survives as one; an unreported nutrient stays missing.
        assertEquals(0.0, vector.sugarsG!!, 1e-9)
        assertNull(vector.fibreG)
        assertNull(vector.vitaminDMcg)
        assertEquals(1.0, vector.ironMg!!, 1e-9)
        assertEquals(60.9, adopted.energyKcal!!, 1e-9)
        assertEquals(30.0, adopted.grams, 1e-9)
        assertEquals(30.0, adopted.quantity, 1e-9)
        assertEquals("GRAM", adopted.unit)
    }

    @Test
    fun aReprotionedRowScalesFromTheStoredVector() {
        val adopted = server(grams = 30.0).toEntryEntity()!!
        val vector = adopted.per100g()!!

        val fortyFive = AdoptedRow.totals(vector, 45.0)

        assertEquals(91.35, fortyFive.energyKcal!!, 1e-9)
        assertEquals(12.6, fortyFive.proteinG!!, 1e-9)
        assertEquals(4.95, fortyFive.fatG!!, 1e-9)
        assertEquals(40.5, fortyFive.sodiumMg!!, 1e-9)
        assertNull(fortyFive.fibreG)
        // The store is grams; the row's own totals are the vector times the new portion.
        assertEquals(60.9 * 1.5, fortyFive.energyKcal, 1e-9)
    }

    @Test
    fun aServerWriteDerivesANewVectorForItsOwnGrams() {
        val adopted = server(grams = 30.0).toEntryEntity()!!
        val rewritten = adopted.adopt(server(grams = 60.0))

        assertEquals(60.0, rewritten.grams, 1e-9)
        assertEquals(121.8, rewritten.energyKcal!!, 1e-9)
        assertEquals(203.0, rewritten.per100g()!!.energyKcal!!, 1e-9)
    }

    @Test
    fun aRowWithNoTotalsStoresNoVectorRatherThanZeros() {
        val adopted = server().copy(totals = null).toEntryEntity()!!

        assertNull(adopted.per100gJson)
        assertNull(adopted.energyKcal)
        assertNull(adopted.per100g())
    }

    @Test
    fun aRowWithNoGramsHasNoVectorToDerive() {
        assertNull(AdoptedRow.vector(NutrientAmounts(energyKcal = 60.9), 0.0))
    }

    @Test
    fun editingAnAdoptedRowQueuesOnePushOnTheSameRef() {
        val adopted = server().toEntryEntity()!!
        val pushed = SyncMark(
            ref = server().ref,
            kind = SyncKind.ENTRY,
            state = SyncState.PUSHED,
            at = server().updatedAt,
            rowId = 7,
        )

        val ref = SyncRefs.forEdit(pushed, entryId = 7, createdAt = adopted.createdAt)

        assertEquals(server().ref, ref)
        assertEquals(SyncState.QUEUED, SyncQueue.edited())
        // A row with no mark still gets a stable ref from its own identity.
        assertEquals(
            SyncRefs.derived(7, adopted.createdAt),
            SyncRefs.forEdit(null, entryId = 7, createdAt = adopted.createdAt),
        )
    }
}
