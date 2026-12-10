package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class GoalTest {
    @Test
    fun directionComesFromTheSignOfTheStoredRate() {
        assertEquals(GoalDirection.LOSE, GoalDirection.of(-0.25))
        assertEquals(GoalDirection.MAINTAIN, GoalDirection.of(0.0))
        assertEquals(GoalDirection.GAIN, GoalDirection.of(0.25))
    }

    @Test
    fun choosingADirectionSetsTheSignWithoutATypedMinus() {
        val oneAndAHalfPounds = Units.goalRateKgPerWeek(1.5, Units.UnitSystem.IMPERIAL)
        assertEquals(-0.68, GoalRate.directed(oneAndAHalfPounds, GoalDirection.LOSE), 0.001)
        assertEquals(0.68, GoalRate.directed(-oneAndAHalfPounds, GoalDirection.GAIN), 0.001)
        assertEquals(0.0, GoalRate.directed(oneAndAHalfPounds, GoalDirection.MAINTAIN), 0.0)
    }

    @Test
    fun rateStepsAreHalfPoundIncrementsAndWrap() {
        val stepsInPounds = GoalRate.stepsKgPerWeek.map {
            Units.displayGoalRate(it, Units.UnitSystem.IMPERIAL)
        }
        assertEquals(listOf(0.5, 1.0, 1.5, 2.0), stepsInPounds)
        assertEquals(GoalRate.stepsKgPerWeek[1], GoalRate.nextMagnitudeKg(GoalRate.stepsKgPerWeek[0]), 1e-12)
        assertEquals(GoalRate.stepsKgPerWeek[0], GoalRate.nextMagnitudeKg(GoalRate.stepsKgPerWeek.last()), 1e-12)
    }
}
