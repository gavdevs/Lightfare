package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The typed amount's parse, the unit steps, and the stepper's floor. */
class AmountEditTest {
    @Test
    fun aPositiveDecimalIsAccepted() {
        assertEquals(AmountResult.Accepted(50.0), AmountEdit.parse("50"))
        assertEquals(AmountResult.Accepted(50.5), AmountEdit.parse(" 50.5 "))
        assertEquals(AmountResult.Accepted(0.5), AmountEdit.parse(".5"))
    }

    @Test
    fun zeroAndNegativeAreRefusedAsNotPositive() {
        assertEquals(AmountResult.Refused(AmountEdit.NOT_POSITIVE), AmountEdit.parse("0"))
        assertEquals(AmountResult.Refused(AmountEdit.NOT_POSITIVE), AmountEdit.parse("-5"))
        assertEquals(AmountResult.Refused(AmountEdit.NOT_POSITIVE), AmountEdit.parse("-0.0"))
    }

    @Test
    fun textAndNonFiniteAreRefusedAsNotANumber() {
        assertEquals(AmountResult.Refused(AmountEdit.NOT_A_NUMBER), AmountEdit.parse(""))
        assertEquals(AmountResult.Refused(AmountEdit.NOT_A_NUMBER), AmountEdit.parse("   "))
        assertEquals(AmountResult.Refused(AmountEdit.NOT_A_NUMBER), AmountEdit.parse("abc"))
        assertEquals(AmountResult.Refused(AmountEdit.NOT_A_NUMBER), AmountEdit.parse("NaN"))
        assertEquals(AmountResult.Refused(AmountEdit.NOT_A_NUMBER), AmountEdit.parse("Infinity"))
    }

    @Test
    fun oneStepBelongsToEachUnit() {
        assertEquals(5.0, EntryUnit.Gram.step, 0.0)
        assertEquals(0.5, EntryUnit.Ounce.step, 0.0)
        assertEquals(0.5, EntryUnit.Serving.step, 0.0)
        assertEquals(1.0, EntryUnit.Portion(FoodPortion("1 pork chop", 85.0)).step, 0.0)
    }

    @Test
    fun tenGramPressesFromHundredReachFifty() {
        var quantity = 100.0
        repeat(10) { quantity = ServingEdit.stepperQuantity(quantity, -EntryUnit.Gram.step) }

        assertEquals(50.0, quantity, 0.0)
    }

    @Test
    fun theStepperNeverProducesAnEmptyAmount() {
        var quantity = 1.0
        repeat(100) { quantity = ServingEdit.stepperQuantity(quantity, -EntryUnit.Gram.step) }

        assertEquals(ServingEdit.MIN_QUANTITY, quantity, 0.0)
        assertTrue(quantity > 0.0)
    }

    @Test
    fun aTypedAmountLandsInGramsForStorage() {
        val parsed = AmountEdit.parse("120") as AmountResult.Accepted

        val grams = EntryUnit.Gram.gramsFor(parsed.value, servingGrams = 100.0)
        assertEquals(120.0, grams, 0.0)
    }

    @Test
    fun anOunceAmountKeepsGramsCanonical() {
        val parsed = AmountEdit.parse("2") as AmountResult.Accepted
        val grams = EntryUnit.Ounce.gramsFor(parsed.value, servingGrams = 100.0)

        assertEquals(2.0 * Units.GRAMS_PER_OUNCE, grams, 1e-9)
        assertEquals(2.0, EntryUnit.Ounce.countFor(grams, servingGrams = 100.0), 1e-9)
    }
}
