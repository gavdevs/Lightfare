package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TargetsTest {
    private val male = BodyStats(
        heightCm = 180.0,
        weightKg = 80.0,
        age = 30,
        sex = Sex.MALE,
        activity = ActivityLevel.SEDENTARY,
    )

    private val female = BodyStats(
        heightCm = 165.0,
        weightKg = 60.0,
        age = 30,
        sex = Sex.FEMALE,
        activity = ActivityLevel.MODERATE,
    )

    @Test
    fun mifflinStJeorBmr() {
        assertEquals(1780.0, Targets.bmr(male), 1e-9)
        assertEquals(1320.25, Targets.bmr(female), 1e-9)
    }

    @Test
    fun activityMultipliesBmr() {
        assertEquals(2136.0, Targets.tdee(male), 1e-9)
        assertEquals(2046.3875, Targets.tdee(female), 1e-9)
    }

    @Test
    fun goalRateMovesCaloriesByWeeklyMass() {
        assertEquals(1586.0, Targets.goalKcal(male, -0.5), 1e-9)
        assertEquals(2686.0, Targets.goalKcal(male, 0.5), 1e-9)
        assertEquals(2136.0, Targets.goalKcal(male, 0.0), 1e-9)
    }

    @Test
    fun dailyTargetsCombinePresetAndGoal() {
        val targets = Targets.daily(male, -0.5, DietPreset.BALANCED)
        assertEquals(1586.0, targets.kcal, 1e-9)
        assertEquals(118.95, targets.proteinG, 1e-9)
        assertEquals(158.6, targets.carbohydrateG, 1e-9)
        assertEquals(52.8666666667, targets.fatG, 1e-6)
        assertNull(targets.netCarbCeilingG)
    }

    @Test
    fun ketoCarriesItsCeiling() {
        val targets = Targets.daily(male, -0.5, DietPreset.KETO)
        assertEquals(30.0, targets.netCarbCeilingG)
    }
}

class PresetsTest {
    @Test
    fun splitsAreTheDocumentedPercentages() {
        assertEquals(MacroSplit(30, 40, 30), Presets.split(DietPreset.BALANCED))
        assertEquals(MacroSplit(40, 30, 30), Presets.split(DietPreset.HIGH_PROTEIN))
        assertEquals(MacroSplit(25, 5, 70), Presets.split(DietPreset.KETO))
        assertEquals(MacroSplit(20, 45, 35), Presets.split(DietPreset.MEDITERRANEAN))
    }

    @Test
    fun onlyKetoSetsADefaultCeiling() {
        assertEquals(30.0, Presets.defaultCeiling(DietPreset.KETO))
        assertNull(Presets.defaultCeiling(DietPreset.BALANCED))
        assertNull(Presets.defaultCeiling(DietPreset.HIGH_PROTEIN))
        assertNull(Presets.defaultCeiling(DietPreset.MEDITERRANEAN))
    }

    @Test
    fun customCeilingOverridesThePresetAndUnsetFallsBack() {
        assertEquals(45.0, Presets.effectiveCeiling(45.0, DietPreset.KETO))
        assertEquals(45.0, Presets.effectiveCeiling(45.0, DietPreset.BALANCED))
        assertEquals(30.0, Presets.effectiveCeiling(null, DietPreset.KETO))
        assertNull(Presets.effectiveCeiling(null, DietPreset.BALANCED))
    }

    @Test
    fun macroGramsUseFourFourNine() {
        val balanced = Presets.macroGrams(2000.0, DietPreset.BALANCED)
        assertEquals(150.0, balanced.proteinG, 1e-9)
        assertEquals(200.0, balanced.carbohydrateG, 1e-9)
        assertEquals(66.6666666667, balanced.fatG, 1e-9)

        val keto = Presets.macroGrams(2000.0, DietPreset.KETO)
        assertEquals(125.0, keto.proteinG, 1e-9)
        assertEquals(25.0, keto.carbohydrateG, 1e-9)
        assertEquals(155.5555555556, keto.fatG, 1e-9)

        val mediterranean = Presets.macroGrams(2000.0, DietPreset.MEDITERRANEAN)
        assertEquals(100.0, mediterranean.proteinG, 1e-9)
        assertEquals(225.0, mediterranean.carbohydrateG, 1e-9)
        assertEquals(77.7777777778, mediterranean.fatG, 1e-9)
    }
}

class NetCarbsTest {
    @Test
    fun subtractsFibreAndFloorsAtZero() {
        assertEquals(7.0, NetCarbs.netCarbohydrateG(10.0, 3.0))
        assertEquals(0.0, NetCarbs.netCarbohydrateG(2.0, 5.0))
        assertEquals(0.0, NetCarbs.netCarbohydrateG(3.0, 3.0))
    }

    @Test
    fun unknownInputStaysUnknown() {
        assertNull(NetCarbs.netCarbohydrateG(null, 3.0))
        assertNull(NetCarbs.netCarbohydrateG(10.0, null))
        assertNull(NetCarbs.netCarbohydrateG(null, null))
    }
}
