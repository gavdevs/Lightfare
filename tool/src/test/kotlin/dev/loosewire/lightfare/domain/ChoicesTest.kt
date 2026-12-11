package dev.loosewire.lightfare.domain

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every set lists its values once, in a stable order, and marks the current one. */
class ChoicesTest {
    @Test
    fun theUnitSystemListsBothValuesInOrder() {
        val set = Choices.unitSystems(Units.UnitSystem.METRIC)

        assertEquals(listOf(Units.UnitSystem.METRIC, Units.UnitSystem.IMPERIAL), set.values)
        assertEquals(listOf("METRIC", "IMPERIAL"), set.labels)
        assertEquals(0, set.selectedIndex)
        assertEquals(1, Choices.unitSystems(Units.UnitSystem.IMPERIAL).selectedIndex)
    }

    @Test
    fun theDefaultFoodUnitOffersOnlyGramsAndServing() {
        val grams = Choices.foodUnits(Units.ServingUnit.GRAM)
        val serving = Choices.foodUnits(Units.ServingUnit.SERVING)

        assertEquals(listOf(Units.ServingUnit.GRAM, Units.ServingUnit.SERVING), grams.values)
        assertEquals(listOf("GRAMS", "SERVING"), grams.labels)
        assertEquals(0, grams.selectedIndex)
        assertEquals(1, serving.selectedIndex)
        assertEquals(-1, Choices.foodUnits(Units.ServingUnit.OUNCE).selectedIndex)
    }

    @Test
    fun sexListsEveryValueOnceInDeclarationOrder() {
        val set = Choices.sexes(Sex.FEMALE)

        assertEquals(Sex.entries, set.values)
        assertEquals(set.values.size, set.values.toSet().size)
        assertEquals(0, set.values.indexOf(Sex.MALE))
        assertEquals(1, set.values.indexOf(Sex.FEMALE))
        assertEquals(1, set.selectedIndex)
    }

    @Test
    fun activityListsEveryLevelOnceInDeclarationOrder() {
        val set = Choices.activities(ActivityLevel.MODERATE)

        assertEquals(ActivityLevel.entries, set.values)
        assertEquals(ActivityLevel.entries.map { it.label.uppercase(Locale.US) }, set.labels)
        assertEquals(2, set.selectedIndex)
        for (level in ActivityLevel.entries) {
            assertEquals(level, set.values[Choices.activities(level).selectedIndex])
        }
    }

    @Test
    fun dietPresetListsEveryPresetOnceInDeclarationOrder() {
        val set = Choices.dietPresets(DietPreset.KETO)

        assertEquals(DietPreset.entries, set.values)
        assertEquals(DietPreset.entries.size, set.values.toSet().size)
        for (preset in DietPreset.entries) {
            assertEquals(preset, set.values[Choices.dietPresets(preset).selectedIndex])
        }
    }

    @Test
    fun theSelectedIndexRoundTripsToTheValue() {
        for (system in Units.UnitSystem.entries) {
            val set = Choices.unitSystems(system)
            assertEquals(system, set.values[set.selectedIndex])
        }
        for (sex in Sex.entries) {
            val set = Choices.sexes(sex)
            assertEquals(sex, set.values[set.selectedIndex])
        }
        for (level in ActivityLevel.entries) {
            val set = Choices.activities(level)
            assertEquals(level, set.values[set.selectedIndex])
        }
        for (preset in DietPreset.entries) {
            val set = Choices.dietPresets(preset)
            assertEquals(preset, set.values[set.selectedIndex])
        }
    }

    @Test
    fun goalRatesCarryMagnitudesNotSigns() {
        val system = Units.UnitSystem.METRIC
        val set = Choices.goalRates(-GoalRate.stepsKgPerWeek[1], system)

        assertEquals(GoalRate.stepsKgPerWeek, set.values)
        assertEquals(1, set.selectedIndex)
        assertEquals(set.values[1], set.values[set.selectedIndex])
        assertTrue(set.labels.all { it == it.uppercase() })
        assertEquals(-1, Choices.goalRates(-0.1, system).selectedIndex)
    }

    @Test
    fun everyGoalRateRoundTrips() {
        for (rate in GoalRate.stepsKgPerWeek) {
            val set = Choices.goalRates(rate, Units.UnitSystem.IMPERIAL)
            assertEquals(rate, set.values[set.selectedIndex])
        }
    }

    @Test
    fun waterContainersOfferTheTwoStoredSizes() {
        val glass = Choices.waterContainers(Water.DEFAULT_CONTAINER_ML)
        val bottle = Choices.waterContainers(Water.BOTTLE_ML)
        val custom = Choices.waterContainers(123.0)

        assertEquals(listOf(Water.DEFAULT_CONTAINER_ML, Water.BOTTLE_ML), glass.values)
        assertEquals(listOf("GLASS 8 FL OZ", "BOTTLE 16 FL OZ"), glass.labels)
        assertEquals(0, glass.selectedIndex)
        assertEquals(1, bottle.selectedIndex)
        assertEquals(-1, custom.selectedIndex)
    }

    @Test
    fun fastingWindowsOfferTheFivePresets() {
        val set = Choices.fastingWindows(16)
        val custom = Choices.fastingWindows(15)

        assertEquals(listOf(12, 14, 16, 18, 20), set.values)
        assertEquals(listOf("12:12", "14:10", "16:8", "18:6", "20:4"), set.labels)
        assertEquals(2, set.selectedIndex)
        assertEquals(-1, custom.selectedIndex)
        for (hours in set.values) {
            val selected = Choices.fastingWindows(hours)
            assertEquals(hours, selected.values[selected.selectedIndex])
        }
    }

    @Test
    fun entryUnitsListPortionsAfterTheFixedUnits() {
        val portions = listOf(
            FoodPortion("1 pork chop", 85.0),
            FoodPortion("1 cup, sliced", 70.0),
        )
        val set = Choices.entryUnits(servingGrams = 85.0, portions = portions)

        assertEquals(5, set.values.size)
        assertEquals(EntryUnit.Gram, set.values[0])
        assertEquals(EntryUnit.Ounce, set.values[1])
        assertEquals(EntryUnit.Serving, set.values[2])
        assertEquals(portions[0], (set.values[3] as EntryUnit.Portion).portion)
        assertEquals(portions[1], (set.values[4] as EntryUnit.Portion).portion)
        assertEquals(
            listOf("GRAMS", "OUNCES", "SERVING", "1 PORK CHOP - 85 G", "1 CUP, SLICED - 70 G"),
            set.labels,
        )
    }

    @Test
    fun aFoodWithoutPortionsListsThreeUnits() {
        val set = Choices.entryUnits(servingGrams = 100.0, portions = emptyList())

        assertEquals(listOf(EntryUnit.Gram, EntryUnit.Ounce, EntryUnit.Serving), set.values)
        assertEquals(listOf("GRAMS", "OUNCES", "SERVING"), set.labels)
    }

    @Test
    fun theSecondPortionStartsWithItsOwnMeasure() {
        val portions = listOf(
            FoodPortion("1 pork chop", 85.0),
            FoodPortion("1 cup, sliced", 70.0),
        )
        val set = Choices.entryUnits(servingGrams = 85.0, portions = portions)
        val second = set.values[4] as EntryUnit.Portion

        assertEquals(70.0, second.gramsFor(1.0, servingGrams = 85.0), 0.0)
        assertEquals(1.0, second.countFor(70.0, servingGrams = 85.0), 0.0)
    }
}
