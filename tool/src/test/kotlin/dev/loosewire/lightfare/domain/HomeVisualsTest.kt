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

class WaterScaleTest {
    @Test
    fun steppingAddsOneContainerAndFillsOneGlyph() {
        assertEquals(250.0, Water.step(0.0, 250.0, 1), 1e-9)

        var total = 0.0
        repeat(8) { total = Water.step(total, 250.0, 1) }
        assertEquals(2000.0, total, 1e-9)

        val scale = Water.scale(total, goalMl = 2500.0, containerMl = 250.0)
        assertEquals(10, scale.blocks.size)
        assertEquals(8, scale.blocks.count { it.isFull })
        assertEquals(7, scale.cursor)
        assertEquals(0, scale.overflow)
    }

    @Test
    fun steppingBackCannotGoBelowEmpty() {
        assertEquals(0.0, Water.step(100.0, 250.0, -1), 1e-9)
        assertEquals(0.0, Water.step(0.0, 250.0, -1), 1e-9)
    }

    @Test
    fun selectingAGlassJumpsToThatAmount() {
        assertEquals(1250.0, Water.jump(250.0, 4), 1e-9)

        val scale = Water.scale(1250.0, goalMl = 2500.0, containerMl = 250.0)
        assertEquals(5, scale.blocks.count { it.isFull })
        assertEquals(4, scale.cursor)
    }

    @Test
    fun aHalfGlassStaysPartial() {
        val scale = Water.scale(125.0, goalMl = 2500.0, containerMl = 250.0)
        assertTrue(scale.blocks[0].isPartial)
        assertEquals(0.5f, scale.blocks[0].fill, 1e-6f)
        assertEquals(0, scale.cursor)
        assertTrue(scale.blocks.drop(1).all { it.isEmpty })
    }

    @Test
    fun theRowStopsAtTwelveAndCountsTheOverflow() {
        val scale = Water.scale(3250.0, goalMl = 3000.0, containerMl = 250.0)
        assertEquals(12, scale.blocks.size)
        assertTrue(scale.blocks.all { it.isFull })
        assertEquals(1, scale.overflow)
        assertEquals(0, Water.scale(3000.0, 3000.0, 250.0).overflow)
    }

    @Test
    fun theGlyphCountFollowsGoalAndContainer() {
        assertEquals(10, Water.scale(0.0, 2500.0, 250.0).blocks.size)
        assertEquals(6, Water.scale(0.0, 2500.0, Water.BOTTLE_ML).blocks.size)
        assertEquals(0, Water.scale(0.0, 0.0, 250.0).blocks.size)
    }

    @Test
    fun anUnusableContainerFallsBackToTheGlass() {
        val scale = Water.scale(250.0, 2500.0, 0.0)
        assertEquals(Water.DEFAULT_CONTAINER_ML, scale.containerMl)
        assertTrue(scale.blocks.first().isFull)
        assertEquals(250.0, Water.step(0.0, Double.NaN, 1), 1e-9)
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
