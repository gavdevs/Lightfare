package dev.loosewire.lightfare.ui

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals

class MealsTest {
    private fun at(hour: Int): Clock = Clock.fixed(
        Instant.parse("2026-12-10T${hour.toString().padStart(2, '0')}:30:00Z"),
        ZoneOffset.UTC,
    )

    @Test
    fun theClockPicksTheMeal() {
        assertEquals(Meals.BREAKFAST, Meals.forClock(at(4)))
        assertEquals(Meals.LUNCH, Meals.forClock(at(12)))
        assertEquals(Meals.DINNER, Meals.forClock(at(18)))
        assertEquals(Meals.SNACKS, Meals.forClock(at(23)))
        assertEquals(Meals.SNACKS, Meals.forClock(at(2)))
    }

    @Test
    fun boundariesFallWhereTheSpecSays() {
        assertEquals(Meals.SNACKS, Meals.forHour(3))
        assertEquals(Meals.BREAKFAST, Meals.forHour(4))
        assertEquals(Meals.BREAKFAST, Meals.forHour(9))
        assertEquals(Meals.LUNCH, Meals.forHour(10))
        assertEquals(Meals.LUNCH, Meals.forHour(14))
        assertEquals(Meals.DINNER, Meals.forHour(15))
        assertEquals(Meals.DINNER, Meals.forHour(20))
        assertEquals(Meals.SNACKS, Meals.forHour(21))
    }
}
