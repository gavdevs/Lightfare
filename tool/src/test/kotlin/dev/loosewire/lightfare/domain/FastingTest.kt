package dev.loosewire.lightfare.domain

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FastingTest {
    @Test
    fun elapsedComesFromTimestamps() {
        assertEquals(4_000L, Fasting.elapsedMillis(1_000L, null, 5_000L))
        assertEquals(4_000L, Fasting.elapsedMillis(1_000L, 5_000L, 9_000L))
        assertEquals(0L, Fasting.elapsedMillis(5_000L, null, 1_000L))
    }

    @Test
    fun targetEndAndRemainingUseThePresetWindow() {
        val start = 1_000_000L
        assertEquals(start + 16 * 3_600_000L, Fasting.targetEndMillis(start, 16))
        assertEquals(16 * 3_600_000L - 3_600_000L, Fasting.remainingMillis(start, 16, start + 3_600_000L))
        assertEquals(0L, Fasting.remainingMillis(start, 16, start + 20 * 3_600_000L))
        assertNull(Fasting.targetEndMillis(start, 0))
        assertNull(Fasting.remainingMillis(start, 0, start))
    }

    @Test
    fun elapsedFormatting() {
        assertEquals("12H 40M", Fasting.formatElapsed(12 * 3_600_000L + 40 * 60_000L))
        assertEquals("45M", Fasting.formatElapsed(45 * 60_000L))
        assertEquals("0M", Fasting.formatElapsed(59_000L))
        assertEquals("16H 0M", Fasting.formatElapsed(16 * 3_600_000L))
    }

    @Test
    fun alertIsPerFastAtTheWindowEnd() {
        val start = 1_000_000L
        assertEquals("fast-7", Fasting.alertId(7))
        assertEquals(
            start + 16 * 3_600_000L,
            Fasting.alertTriggerMillis(start, 16),
        )
        assertEquals("16H · EATING WINDOW OPEN", Fasting.alertText(16))
        assertNull(Fasting.alertTriggerMillis(start, 0))
    }

    @Test
    fun theWindowChoicesAreTheDocumentedPresets() {
        assertEquals(
            listOf(12, 14, 16, 18, 20),
            FastingPreset.entries.filter { it != FastingPreset.CUSTOM }.map { it.hours },
        )
        assertEquals("18:6", Fasting.windowLabel(18))
        assertEquals("17:7", Fasting.windowLabel(17))
    }

    @Test
    fun activeWindowDependsOnEnd() {
        assertTrue(FastWindow(1L).isActive)
        assertFalse(FastWindow(1L, 2L).isActive)
    }
}

class DayTotalsTest {
    @Test
    fun sumsWhatIsKnownAndLeavesUnknownNull() {
        val totals = DayTotals.sum(
            listOf(
                NutrientAmounts(energyKcal = 100.0, proteinG = 10.0, sodiumMg = 50.0),
                NutrientAmounts(energyKcal = 250.0, proteinG = null, sodiumMg = 25.0),
                NutrientAmounts(energyKcal = null, proteinG = 5.0, sodiumMg = null),
            ),
        )
        assertEquals(350.0, totals.energyKcal)
        assertEquals(15.0, totals.proteinG)
        assertEquals(75.0, totals.sodiumMg)
        assertNull(totals.fatG)
        assertNull(totals.vitaminDMcg)
    }

    @Test
    fun emptyDayHasNoValues() {
        val totals = DayTotals.sum(emptyList())
        assertNull(totals.energyKcal)
        assertEquals(0, Nutrients.trackedMicroCount(totals))
    }

    @Test
    fun remainingCaloriesAndKetosisCheck() {
        val totals = NutrientAmounts(energyKcal = 760.0, carbohydrateG = 20.0, fibreG = 5.0)
        assertEquals(1240.0, DayTotals.remainingKcal(2000.0, totals))
        assertTrue(DayTotals.underNetCarbCeiling(totals.netCarbsG, 30.0) == true)
        assertFalse(DayTotals.underNetCarbCeiling(96.0, 30.0) == true)
        assertNull(DayTotals.underNetCarbCeiling(null, 30.0))
        assertNull(DayTotals.underNetCarbCeiling(10.0, null))
    }
}

class NutrientsTest {
    @Test
    fun perHundredGramsScalesToServing() {
        val per100g = NutrientAmounts(energyKcal = 143.0, proteinG = 12.6, fatG = 9.5)
        val serving = per100g.forGrams(152.0)
        assertEquals(217.36, serving.energyKcal!!, 1e-9)
        assertEquals(19.152, serving.proteinG!!, 1e-9)
        assertEquals(14.44, serving.fatG!!, 1e-9)
    }

    @Test
    fun netCarbsAreDerivedOnTheVector() {
        val amounts = NutrientAmounts(carbohydrateG = 30.0, fibreG = 8.0)
        assertEquals(22.0, amounts.netCarbsG)
        assertNull(NutrientAmounts(carbohydrateG = 30.0).netCarbsG)
    }

    @Test
    fun microsRankKnownPercentagesAndPutUnknownsLast() {
        val amounts = NutrientAmounts(
            ironMg = 9.0,
            calciumMg = 1300.0,
            vitaminCMg = 45.0,
        )
        val ranked = Nutrients.rankedMicros(amounts)
        assertEquals(12, ranked.size)
        assertEquals(Nutrient.CALCIUM, ranked[0].definition.nutrient)
        assertEquals(Nutrient.IRON, ranked[1].definition.nutrient)
        assertEquals(Nutrient.VITAMIN_C, ranked[2].definition.nutrient)
        assertEquals(Nutrient.FOLATE, ranked.last().definition.nutrient)
        assertNull(ranked.last().percentOfDailyValue)
        assertEquals("unknown", Nutrients.formatAmount(ranked.last()))
        assertEquals(3, Nutrients.trackedMicroCount(amounts))
    }

    @Test
    fun dailyValuePercentIsExact() {
        val status = Nutrients.status(NutrientAmounts(ironMg = 9.0), Nutrient.IRON)
        assertEquals(50.0, status.percentOfDailyValue!!, 1e-9)
        assertEquals("9.0", Nutrients.formatAmount(status))
        assertEquals("9.1", Nutrients.formatAmount(Nutrients.status(NutrientAmounts(ironMg = 9.1), Nutrient.IRON)))
    }
}

class DayKeyTest {
    @Test
    fun todayUsesTheGivenClock() {
        val zone = ZoneId.of("UTC")
        val clock = Clock.fixed(Instant.parse("2026-12-09T23:30:00Z"), zone)
        assertEquals("2026-12-09", DayKey.today(zone, clock))
        assertTrue(DayKey.isToday("2026-12-09", zone, clock))
        assertFalse(DayKey.isToday("2026-12-08", zone, clock))
    }

    @Test
    fun shiftAndLabel() {
        assertEquals("2026-12-10", DayKey.shift("2026-12-09", 1))
        assertEquals("2026-12-08", DayKey.shift("2026-12-09", -1))
        assertEquals("WED 9", DayKey.shortLabel("2026-12-09"))
        assertEquals("WED 9 · TODAY", DayKey.kicker("2026-12-09", "2026-12-09"))
        assertEquals("TUE 8", DayKey.kicker("2026-12-08", "2026-12-09"))
    }
}
