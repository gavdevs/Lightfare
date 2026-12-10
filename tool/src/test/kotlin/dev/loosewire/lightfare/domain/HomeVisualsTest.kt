package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MacroSharesTest {
    @Test
    fun sharesAreEnergyProportions() {
        val shares = Macros.energyShares(proteinG = 142.0, carbohydrateG = 68.0, fatG = 134.0)
        val protein = assertNotNull(shares.protein)
        val carbohydrate = assertNotNull(shares.carbohydrate)
        val fat = assertNotNull(shares.fat)

        assertEquals(568.0 / 2046.0, protein, 1e-12)
        assertEquals(272.0 / 2046.0, carbohydrate, 1e-12)
        assertEquals(1206.0 / 2046.0, fat, 1e-12)
        assertEquals(1.0, protein + carbohydrate + fat, 1e-12)
    }

    @Test
    fun missingMacroIsNullNotZero() {
        val shares = Macros.energyShares(proteinG = null, carbohydrateG = 10.0, fatG = 10.0)
        assertNull(shares.protein)
        assertEquals(40.0 / 130.0, assertNotNull(shares.carbohydrate), 1e-12)
        assertEquals(90.0 / 130.0, assertNotNull(shares.fat), 1e-12)
    }

    @Test
    fun noKnownEnergyHasNoShares() {
        val shares = Macros.energyShares(null, null, null)
        assertNull(shares.protein)
        assertNull(shares.carbohydrate)
        assertNull(shares.fat)
        assertTrue(!shares.known)

        val zero = Macros.energyShares(0.0, 0.0, 0.0)
        assertNull(zero.protein)
    }
}

class WaterBlocksTest {
    @Test
    fun eightBlocksCoverTheGoal() {
        assertEquals(8, Water.blocks(0.0, 2500.0).size)
        assertTrue(Water.blocks(0.0, 2500.0).all { it.isEmpty })
        assertTrue(Water.blocks(2500.0, 2500.0).all { it.isFull })
        assertTrue(Water.blocks(5000.0, 2500.0).all { it.isFull })
    }

    @Test
    fun partialGlassKeepsItsFraction() {
        val blocks = Water.blocks(waterMl = 1375.0, goalMl = 2500.0)
        assertEquals(4, blocks.count { it.isFull })
        val partial = blocks[4]
        assertTrue(partial.isPartial)
        assertEquals(0.4f, partial.fill, 1e-6f)
        assertTrue(blocks.drop(5).all { it.isEmpty })
    }

    @Test
    fun unusableGoalDrawsEmptyBlocks() {
        assertTrue(Water.blocks(1000.0, 0.0).all { it.isEmpty })
        assertTrue(Water.blocks(1000.0, Double.NaN).all { it.isEmpty })
    }
}

class FastingProgressTest {
    @Test
    fun targetFractionClampsToTheWindow() {
        val start = 1_000_000L
        val hour = 3_600_000L
        assertEquals(0.5f, assertNotNull(Fasting.targetFraction(start, 16, start + 8 * hour)), 1e-6f)
        assertEquals(1f, assertNotNull(Fasting.targetFraction(start, 16, start + 20 * hour)), 1e-6f)
        assertEquals(0f, assertNotNull(Fasting.targetFraction(start, 16, start - hour)), 1e-6f)
        assertNull(Fasting.targetFraction(start, 0, start + hour))
    }

    @Test
    fun targetMetOnlyAtOrAfterTheEnd() {
        val start = 1_000_000L
        val hour = 3_600_000L
        assertEquals(false, Fasting.isTargetMet(start, 16, start + 15 * hour))
        assertEquals(true, Fasting.isTargetMet(start, 16, start + 16 * hour))
        assertNull(Fasting.isTargetMet(start, 0, start + hour))
    }
}

class SparklineTest {
    @Test
    fun weekEndsAtTodayOldestFirst() {
        val dates = Sparkline.datesEnding("2026-12-09")
        assertEquals(7, dates.size)
        assertEquals("2026-12-03", dates.first())
        assertEquals("2026-12-09", dates.last())

        val week = Sparkline.week(
            today = "2026-12-09",
            kcalByDate = mapOf("2026-12-03" to 1800.0, "2026-12-09" to 900.0),
        )
        assertEquals(1800.0, week.first().kcal)
        assertNull(week[1].kcal)
        assertEquals(900.0, week.last().kcal)
        assertNull(week[3].kcal)
    }

    @Test
    fun ceilingUsesGoalOrHighestDay() {
        val points = listOf(
            SparkPoint("2026-12-03", 2500.0),
            SparkPoint("2026-12-04", null),
            SparkPoint("2026-12-05", 1200.0),
        )
        assertEquals(2500.0, Sparkline.ceiling(points, 2400.0))
        assertEquals(3000.0, Sparkline.ceiling(points, 3000.0))
        assertEquals(0.0, Sparkline.ceiling(listOf(SparkPoint("2026-12-04", null)), 0.0))
        assertEquals(0.96f, assertNotNull(Sparkline.goalFraction(2500.0, 2400.0)), 1e-6f)
    }

    @Test
    fun gapIsNullNotZero() {
        val ceiling = 2500.0
        assertNull(Sparkline.fraction(SparkPoint("2026-12-04", null), ceiling))
        assertEquals(0.5f, assertNotNull(Sparkline.fraction(SparkPoint("2026-12-05", 1250.0), ceiling)), 1e-6f)
        assertNull(Sparkline.fraction(SparkPoint("2026-12-05", 1250.0), 0.0))
        assertNull(Sparkline.goalFraction(0.0, 2400.0))
        assertEquals(0.96f, assertNotNull(Sparkline.goalFraction(ceiling, 2400.0)), 1e-6f)
    }
}

class HomeSectionOrderTest {
    @Test
    fun orderMatchesTheVisualContract() {
        assertEquals(
            listOf(
                HomeSection.REMAINING,
                HomeSection.MACROS,
                HomeSection.WATER,
                HomeSection.FASTING,
                HomeSection.MICRONUTRIENTS,
                HomeSection.WEEK,
            ),
            HomeSection.ORDER,
        )
        assertTrue(
            HomeSection.ORDER.indexOf(HomeSection.MICRONUTRIENTS) >
                HomeSection.ORDER.indexOf(HomeSection.WATER),
        )
        assertTrue(
            HomeSection.ORDER.indexOf(HomeSection.MICRONUTRIENTS) >
                HomeSection.ORDER.indexOf(HomeSection.FASTING),
        )
    }

    @Test
    fun fastingSectionOnlyExistsWhenEnabled() {
        assertFalse(HomeSection.order(fastingEnabled = false).contains(HomeSection.FASTING))
        assertTrue(HomeSection.order(fastingEnabled = true).contains(HomeSection.FASTING))
        assertEquals(HomeSection.ORDER, HomeSection.order(fastingEnabled = true))
    }
}
