package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EntryDetailTest {
    @Test
    fun aFoodWithSeveralPortionsOffersEveryOne() {
        val portions = listOf(
            FoodPortion("1 pork chop", 85.0),
            FoodPortion("1 cup, sliced", 70.0),
        )
        val choices = EntryDetail.unitChoices(servingGrams = 85.0, portions = portions)

        val listed = choices.filterIsInstance<EntryUnit.Portion>()
        assertEquals(2, listed.size)
        assertEquals("1 pork chop", listed[0].portion.label)
        assertEquals(85.0, listed[0].portion.grams, 0.0)
        assertEquals("1 cup, sliced", listed[1].portion.label)
        assertEquals(70.0, listed[1].portion.grams, 0.0)
    }

    @Test
    fun choosingAPortionMultipliesItsGramWeightByTheCount() {
        val chop = EntryUnit.Portion(FoodPortion("1 pork chop", 85.0))

        assertEquals(85.0, chop.gramsFor(1.0, servingGrams = 100.0), 0.0)
        assertEquals(170.0, chop.gramsFor(2.0, servingGrams = 100.0), 0.0)
        assertEquals(1.5, chop.countFor(127.5, servingGrams = 100.0), 0.0)
    }

    @Test
    fun aFoodWithoutPortionsFallsBackToGramsOuncesAndServing() {
        val choices = EntryDetail.unitChoices(servingGrams = 100.0, portions = emptyList())

        assertEquals(listOf(EntryUnit.Gram, EntryUnit.Ounce, EntryUnit.Serving), choices)
        assertTrue(choices.none { it is EntryUnit.Portion })
    }

    @Test
    fun switchingUnitOnlyChangesTheDisplayedNumber() {
        val grams = 16.0
        val servingGrams = 16.0

        assertEquals(0.56, ServingEdit.displayQuantity(grams, Units.ServingUnit.OUNCE, servingGrams), 1e-9)
        assertEquals(1.0, ServingEdit.displayQuantity(grams, Units.ServingUnit.SERVING, servingGrams), 1e-9)
        assertEquals(16.0, ServingEdit.displayQuantity(grams, Units.ServingUnit.GRAM, servingGrams), 1e-9)
        // The round trip returns the canonical grams because no step writes a converted value back.
        assertEquals(16.0, Units.gramsFor(16.0, Units.ServingUnit.GRAM, servingGrams), 1e-9)
    }

    @Test
    fun doublingGramsDoublesEveryAmountAndKeepsUnknownUnknown() {
        val per100g = NutrientAmounts(
            energyKcal = 588.0,
            proteinG = 25.0,
            fatG = 50.0,
            sodiumMg = 300.0,
        )
        val sixteen = per100g.forGrams(16.0)
        val thirtyTwo = sixteen.scaledBy(2.0)

        assertEquals(sixteen.energyKcal!! * 2, thirtyTwo.energyKcal!!, 1e-9)
        assertEquals(sixteen.proteinG!! * 2, thirtyTwo.proteinG!!, 1e-9)
        assertEquals(sixteen.fatG!! * 2, thirtyTwo.fatG!!, 1e-9)
        assertEquals(sixteen.sodiumMg!! * 2, thirtyTwo.sodiumMg!!, 1e-9)
        assertNull(thirtyTwo.vitaminDMcg)
        assertNull(thirtyTwo.netCarbsG)
    }

    @Test
    fun aCustomEntryScalesBackToItsOwnPer100g() {
        val per100g = NutrientAmounts(energyKcal = 588.0, proteinG = 25.0, sodiumMg = 300.0)
        val recovered = EntryDetail.per100g(per100g.forGrams(16.0), 16.0)

        assertEquals(588.0, recovered.energyKcal!!, 1e-6)
        assertEquals(25.0, recovered.proteinG!!, 1e-6)
        assertEquals(300.0, recovered.sodiumMg!!, 1e-6)
    }

    @Test
    fun aMissingNutrientStaysUnknownAndCarriesNoPercent() {
        val status = Nutrients.status(NutrientAmounts(energyKcal = 100.0), Nutrient.VITAMIN_D)

        assertNull(status.amount)
        assertNull(status.percentOfDailyValue)
        assertEquals("unknown", Nutrients.formatAmount(status))
    }

    @Test
    fun aKnownNutrientCarriesItsPercentOfDailyValue() {
        val status = Nutrients.status(NutrientAmounts(proteinG = 25.0), Nutrient.PROTEIN)

        assertEquals(50.0, status.percentOfDailyValue!!, 1e-9)
    }

    @Test
    fun theTableIsTheWholeFoodMacrosFirstThenMicros() {
        val table = EntryDetail.table(NutrientAmounts())

        assertEquals(19, table.size)
        assertEquals(Nutrient.ENERGY, table.first().definition.nutrient)
        assertEquals(Nutrient.NET_CARBS, table[7].definition.nutrient)
        assertEquals(Nutrient.SODIUM, table[8].definition.nutrient)
        assertEquals(Nutrient.FOLATE, table.last().definition.nutrient)
    }

    @Test
    fun aGramStepsByOneAndSmallerUnitsByAQuarter() {
        assertEquals(1.0, EntryDetail.stepFor(EntryUnit.Gram), 1e-9)
        assertEquals(0.25, EntryDetail.stepFor(EntryUnit.Ounce), 1e-9)
        assertEquals(0.25, EntryDetail.stepFor(EntryUnit.Serving), 1e-9)
        assertEquals(
            0.25,
            EntryDetail.stepFor(EntryUnit.Portion(FoodPortion("1 pork chop", 85.0))),
            1e-9,
        )
    }

    @Test
    fun theSourceNamesTheCatalogueOrTheCustomFood() {
        assertEquals(EntryDetail.BUNDLED_SOURCE, EntryDetail.source(foodId = 1234L))
        assertEquals(EntryDetail.CUSTOM_SOURCE, EntryDetail.source(foodId = null))
        assertEquals(
            EntryDetail.FAT_SECRET_SOURCE,
            EntryDetail.source(foodId = null, remoteFoodId = "42"),
        )
    }
}
