package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The add flow previews an entry before saving. That draft must live outside the day ledger:
 * totals read committed entries only, and a draft can never change them.
 */
class DayLedgerTest {
    @Test
    fun totalsIgnoreAPendingDraft() {
        val committed = listOf(
            NutrientAmounts(energyKcal = 1_501.6, proteinG = 60.0),
            NutrientAmounts(energyKcal = 493.7, proteinG = 20.0),
        )
        val ledger = DayLedger(
            committed = committed,
            pending = NutrientAmounts(energyKcal = 93.7, proteinG = 4.0),
        )

        assertEquals(1_995.3, ledger.totals.energyKcal)
        assertEquals(80.0, ledger.totals.proteinG)
        // The draft is only ever a preview; it never becomes part of the day's committed total.
        assertEquals(2_089.0, ledger.preview.energyKcal)
        assertEquals(84.0, ledger.preview.proteinG)
    }

    @Test
    fun aDraftAloneDoesNotMakeADayWithEntries() {
        val ledger = DayLedger(pending = NutrientAmounts(energyKcal = 93.7))

        assertEquals(null, ledger.totals.energyKcal)
        assertFalse(ledger.hasEntries)
        assertEquals(93.7, ledger.preview.energyKcal)
    }

    @Test
    fun committedEntriesAreStillTheWholeTotal() {
        val ledger = DayLedger(committed = listOf(NutrientAmounts(energyKcal = 1_995.3)))

        assertTrue(ledger.hasEntries)
        assertEquals(1_995.3, ledger.totals.energyKcal)
        assertEquals(1_995.3, ledger.preview.energyKcal)
    }
}
