package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class QuantityDraftTest {
    @Test
    fun aStepClampsAtTheMinimumAndReDerivesGrams() {
        val clamped = QuantityDraft(
            quantity = 0.25,
            unit = EntryUnit.Gram,
            servingGrams = 50.0,
            grams = 0.25,
        ).changeQuantity(-1.0)

        assertEquals(0.25, clamped.quantity, 0.0)
        assertEquals(0.25, clamped.grams, 0.0)

        val stepped = QuantityDraft(
            quantity = 1.0,
            unit = EntryUnit.Serving,
            servingGrams = 50.0,
            grams = 50.0,
        ).changeQuantity(0.5)

        assertEquals(1.5, stepped.quantity, 0.0)
        assertEquals(75.0, stepped.grams, 0.0)
    }

    @Test
    fun aTypedValueReDerivesGrams() {
        val typed = QuantityDraft(
            quantity = 1.0,
            unit = EntryUnit.Serving,
            servingGrams = 50.0,
            grams = 50.0,
        ).setQuantity(2.0)

        assertEquals(2.0, typed.quantity, 0.0)
        assertEquals(100.0, typed.grams, 0.0)
    }

    @Test
    fun choosingAPortionStartsAtOneAndItsOwnWeight() {
        val portion = EntryUnit.Portion(FoodPortion(label = "CUP", grams = 30.0))
        val chosen = QuantityDraft.of(
            grams = 100.0,
            unit = EntryUnit.Gram,
            units = EntryDetail.unitChoices(50.0, listOf(portion.portion)),
            servingGrams = 50.0,
        ).chooseUnit(portion)

        assertEquals(portion, chosen.unit)
        assertEquals(1.0, chosen.quantity, 0.0)
        assertEquals(30.0, chosen.grams, 0.0)
    }

    @Test
    fun choosingGramsKeepsTheCanonicalGrams() {
        val grams = QuantityDraft.of(
            grams = 75.0,
            unit = EntryUnit.Serving,
            units = EntryDetail.standardUnits,
            servingGrams = 50.0,
        ).chooseUnit(EntryUnit.Gram)

        assertEquals(EntryUnit.Gram, grams.unit)
        assertEquals(75.0, grams.quantity, 0.0)
        assertEquals(75.0, grams.grams, 0.0)
    }

    @Test
    fun anyEditClearsTheNotice() {
        val refused = QuantityDraft(
            quantity = 1.0,
            unit = EntryUnit.Gram,
            servingGrams = 50.0,
            grams = 1.0,
        ).refuse("ENTER AN AMOUNT ABOVE ZERO")

        assertNull(refused.changeQuantity(1.0).notice)
        assertNull(refused.setQuantity(2.0).notice)
        assertNull(refused.chooseUnit(EntryUnit.Ounce).notice)
    }

    @Test
    fun equivalentsListTheOtherStandardUnitsOnly() {
        val other = equivalents(grams = 100.0, servingGrams = 50.0, unit = EntryUnit.Serving)

        assertEquals(listOf("GRAMS", "OUNCES"), other.map { it.label })
        assertEquals(100.0, other.first { it.label == "GRAMS" }.count, 0.0)
        assertEquals(3.53, other.first { it.label == "OUNCES" }.count, 0.0)
    }
}
