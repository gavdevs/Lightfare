package dev.loosewire.lightfare.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class QuickAddTest {
    @Test
    fun theRingFitsInsideTheReservedStrip() {
        assertEquals(
            QUICK_ADD_RESERVE_UNITS,
            CONTROL_GLYPH_UNITS + 2 * QUICK_ADD_RING_INSET_UNITS,
        )
        assertTrue(QUICK_ADD_TOUCH_UNITS >= CONTROL_GLYPH_UNITS)
    }

    @Test
    fun theRowsKeepTheMealOrderWithWeightLast() {
        assertEquals(
            listOf("BREAKFAST", "LUNCH", "DINNER", "SNACKS", "WEIGHT"),
            QuickAdd.rows.map { row ->
                when (row) {
                    is QuickAddRow.Meal -> row.meal
                    QuickAddRow.Weight -> "WEIGHT"
                }
            },
        )
    }

    @Test
    fun everyRowCarriesItsOwnMark() {
        assertEquals(
            listOf(
                Glyph.BREAKFAST,
                Glyph.LUNCH,
                Glyph.DINNER,
                Glyph.SNACKS,
                Glyph.WEIGHT,
            ),
            QuickAdd.rows.map { it.glyph },
        )
    }
}
