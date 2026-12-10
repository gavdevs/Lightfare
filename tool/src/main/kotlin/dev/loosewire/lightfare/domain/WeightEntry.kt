package dev.loosewire.lightfare.domain

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Today's weigh-in input: one decimal place in the unit in force, no sign, and a human range.
 * The wheel clamps at the ends; a typed value outside the range is refused with the range stated.
 * Kilograms stay canonical, so the screen converts the displayed value only when it writes.
 */
object WeightEntry {
    const val MIN_KG = 20.0
    const val MAX_KG = 300.0

    /** One wheel detent and one typed decimal both land on a tenth of the display unit. */
    const val STEP = 0.1

    sealed interface Parsed {
        data class Accepted(val displayed: Double) : Parsed
        data class Rejected(val message: String) : Parsed
    }

    fun range(system: Units.UnitSystem): ClosedFloatingPointRange<Double> =
        Units.displayWeight(MIN_KG, system)..Units.displayWeight(MAX_KG, system)

    fun round(displayed: Double): Double = (displayed * 10.0).roundToLong() / 10.0

    /** A wheel step: rounded to the display precision, then held at the range's ends. */
    fun step(displayed: Double, direction: Int, system: Units.UnitSystem): Double {
        val range = range(system)
        if (!displayed.isFinite()) return range.start
        return round(displayed + direction * STEP).coerceIn(range)
    }

    fun kilograms(displayed: Double, system: Units.UnitSystem): Double =
        Units.weightKg(round(displayed), system)

    fun withinRange(displayed: Double, system: Units.UnitSystem): Boolean =
        displayed.isFinite() && displayed in range(system)

    fun rangeMessage(system: Units.UnitSystem): String {
        val range = range(system)
        val unit = if (system == Units.UnitSystem.METRIC) "KG" else "LB"
        return "WEIGHT MUST BE ${oneDecimal(range.start)}-${oneDecimal(range.endInclusive)} $unit"
    }

    /** Empty or non-numeric text, a sign, and an impossible value each earn their own message. */
    fun parse(text: String, system: Units.UnitSystem): Parsed {
        val trimmed = text.trim()
        if (trimmed.startsWith("-")) return Parsed.Rejected("WEIGHT CANNOT BE NEGATIVE")
        val value = trimmed.toDoubleOrNull()
        if (value == null || !value.isFinite()) return Parsed.Rejected("ENTER A NUMBER")
        if (!withinRange(value, system)) return Parsed.Rejected(rangeMessage(system))
        return Parsed.Accepted(round(value))
    }

    private fun oneDecimal(value: Double): String {
        val scaled = (value * 10.0).roundToLong()
        val whole = scaled / 10
        val fraction = abs(scaled % 10)
        return "$whole.$fraction"
    }
}
