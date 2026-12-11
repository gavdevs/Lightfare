package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class FoodScreenTest {
    @Test
    fun eachRouteHasItsExactChrome() {
        assertEquals(
            FoodChrome(FoodKicker.ADD_CONTEXT, FoodFooter.ADD),
            foodChrome(FoodRoute.ADD),
        )
        assertEquals(
            FoodChrome(FoodKicker.LOGGED_CONTEXT, FoodFooter.SAVE_AND_DELETE),
            foodChrome(FoodRoute.LOGGED),
        )
    }

    @Test
    fun theTwoUsesDifferInBothParts() {
        val add = foodChrome(FoodRoute.ADD)
        val logged = foodChrome(FoodRoute.LOGGED)

        assertNotEquals(add.kicker, logged.kicker)
        assertNotEquals(add.footer, logged.footer)
    }

    @Test
    fun theRouteSetIsExactlyTheTwoPairs() {
        val expected = setOf(
            FoodChrome(FoodKicker.ADD_CONTEXT, FoodFooter.ADD),
            FoodChrome(FoodKicker.LOGGED_CONTEXT, FoodFooter.SAVE_AND_DELETE),
        )

        assertEquals(expected, FoodRoute.entries.map(::foodChrome).toSet())
    }

    @Test
    fun addKickerNamesMealCategoryAndEnergy() {
        assertEquals(
            "BREAKFAST · FRUIT · 52 KCAL / 100 G",
            foodKicker(FoodKicker.ADD_CONTEXT, "BREAKFAST", "2026-12-11", "Fruit", 52.0, "1 SERVING"),
        )
    }

    @Test
    fun addKickerDropsMissingSegments() {
        assertEquals(
            "LUNCH · UNKNOWN KCAL / 100 G",
            foodKicker(FoodKicker.ADD_CONTEXT, "LUNCH", "2026-12-11", null, null, "1 SERVING"),
        )
        assertEquals(
            "FRUIT · 52 KCAL / 100 G",
            foodKicker(FoodKicker.ADD_CONTEXT, null, "2026-12-11", "Fruit", 52.0, ""),
        )
    }

    @Test
    fun loggedKickerNamesMealDayAndAmount() {
        assertEquals(
            "LUNCH · FRI 11 · 1 SERVING",
            foodKicker(
                FoodKicker.LOGGED_CONTEXT,
                "LUNCH",
                "2026-12-11",
                "Fruit",
                52.0,
                "1 SERVING",
            ),
        )
    }
}
