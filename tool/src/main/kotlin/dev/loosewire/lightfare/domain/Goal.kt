package dev.loosewire.lightfare.domain

import kotlin.math.abs

/** The goal editor picks a direction; the stored weekly rate takes its sign from it. */
enum class GoalDirection(val sign: Int) {
    LOSE(-1),
    MAINTAIN(0),
    GAIN(1),
    ;

    companion object {
        fun of(kgPerWeek: Double): GoalDirection = when {
            kgPerWeek < -1e-9 -> LOSE
            kgPerWeek > 1e-9 -> GAIN
            else -> MAINTAIN
        }
    }
}

/** The four weekly rates the editor cycles through, in canonical kilograms per week. */
object GoalRate {
    val stepsKgPerWeek: List<Double> =
        listOf(0.5, 1.0, 1.5, 2.0).map { it * Units.GRAMS_PER_POUND / 1000.0 }

    fun nextMagnitudeKg(currentKgPerWeek: Double): Double {
        val current = abs(currentKgPerWeek)
        return stepsKgPerWeek.firstOrNull { it > current + 1e-9 } ?: stepsKgPerWeek.first()
    }

    /** LOSE and GAIN keep the current magnitude; MAINTAIN is exactly maintenance. */
    fun directed(currentKgPerWeek: Double, direction: GoalDirection): Double {
        if (direction == GoalDirection.MAINTAIN) return 0.0
        val magnitude = abs(currentKgPerWeek).takeIf { it > 1e-9 } ?: stepsKgPerWeek.first()
        return direction.sign * magnitude
    }
}
