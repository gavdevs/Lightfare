package dev.loosewire.lightfare.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class QuickAddTest {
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
