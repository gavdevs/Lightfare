package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ServingEditTest {
    @Test
    fun switchingUnitOnlyChangesTheDisplayedAmount() {
        val grams = 100.0
        val ounces = ServingEdit.displayQuantity(grams, Units.ServingUnit.OUNCE, 50.0)
        assertEquals(3.53, ounces, 0.0)
        // The rounded display amount is not fed back into storage; grams is the canonical value.
        assertEquals(100.0, ServingEdit.displayQuantity(grams, Units.ServingUnit.GRAM, 50.0), 0.0)
        assertEquals(100.0, Units.gramsFor(100.0, Units.ServingUnit.GRAM, 50.0), 0.0)
    }

    @Test
    fun stepIsAQuarterAndNeverDropsBelowTheMinimum() {
        assertEquals(1.25, ServingEdit.stepperQuantity(1.0, 0.25), 0.0)
        assertEquals(0.25, ServingEdit.stepperQuantity(0.25, -0.25), 0.0)
        assertEquals(0.25, ServingEdit.stepperQuantity(0.1, 0.0), 0.0)
    }

    @Test
    fun changingAServingRecomputesGrams() {
        val grams = ServingEdit.gramsFor(2.25, Units.ServingUnit.SERVING, 50.0)
        assertEquals(112.5, grams, 1e-9)
        assertEquals(2.25, ServingEdit.displayQuantity(grams, Units.ServingUnit.SERVING, 50.0), 0.0)
    }

    @Test
    fun scalingAnEntryKeepsUnknownNutrientsUnknown() {
        val amounts = NutrientAmounts(energyKcal = 200.0, proteinG = 10.0)
        val half = amounts.scaledBy(0.5)
        assertEquals(100.0, half.energyKcal ?: -1.0, 0.0)
        assertEquals(5.0, half.proteinG ?: -1.0, 0.0)
        assertNull(half.fatG)
    }

    @Test
    fun previousUnitWrapsBackwards() {
        assertEquals(
            Units.ServingUnit.SERVING,
            Units.ServingUnit.GRAM.previous(),
        )
        assertEquals(
            Units.ServingUnit.entries[Units.ServingUnit.entries.size - 2],
            Units.ServingUnit.entries.last().previous(),
        )
    }
}
