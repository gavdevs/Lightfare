package dev.loosewire.lightfare.domain

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Every stored quantity is grams or millilitres. Every factor the app uses lives here; screens
 * convert for display only, never write a converted value back.
 */
object Units {
    const val GRAMS_PER_OUNCE = 28.349523125
    const val GRAMS_PER_POUND = 453.59237
    const val MILLILITRES_PER_FLUID_OUNCE = 29.5735295625
    const val MILLILITRES_PER_CUP = 236.5882365

    /** Nutrition data is per 100 g; a millilitre is treated as a gram for food maths. */
    const val GRAMS_PER_MILLILITRE = 1.0

    enum class UnitSystem { METRIC, IMPERIAL }

    enum class MassUnit(val label: String, val gramsPerUnit: Double) {
        GRAM("g", 1.0),
        KILOGRAM("kg", 1000.0),
        OUNCE("oz", GRAMS_PER_OUNCE),
        POUND("lb", GRAMS_PER_POUND),
    }

    enum class VolumeUnit(val label: String, val millilitresPerUnit: Double) {
        MILLILITRE("ml", 1.0),
        LITRE("l", 1000.0),
        FLUID_OUNCE("fl oz", MILLILITRES_PER_FLUID_OUNCE),
        CUP("cup", MILLILITRES_PER_CUP),
    }

    /** Units offered by the Add screen. [SERVING] uses the food's own serving_grams. */
    enum class ServingUnit(
        val label: String,
        private val kind: Kind,
        private val factorPerUnit: Double,
    ) {
        GRAM("g", Kind.MASS, 1.0),
        KILOGRAM("kg", Kind.MASS, 1000.0),
        OUNCE("oz", Kind.MASS, GRAMS_PER_OUNCE),
        POUND("lb", Kind.MASS, GRAMS_PER_POUND),
        MILLILITRE("ml", Kind.VOLUME, 1.0),
        LITRE("l", Kind.VOLUME, 1000.0),
        FLUID_OUNCE("fl oz", Kind.VOLUME, MILLILITRES_PER_FLUID_OUNCE),
        CUP("cup", Kind.VOLUME, MILLILITRES_PER_CUP),
        SERVING("serving", Kind.SERVING, 1.0),
        ;

        fun gramsFor(amount: Double, servingGrams: Double): Double = when (kind) {
            Kind.MASS -> amount * factorPerUnit
            Kind.VOLUME -> amount * factorPerUnit * GRAMS_PER_MILLILITRE
            Kind.SERVING -> amount * servingGrams
        }

        fun amountFor(grams: Double, servingGrams: Double): Double = when (kind) {
            Kind.MASS -> grams / factorPerUnit
            Kind.VOLUME -> grams / (factorPerUnit * GRAMS_PER_MILLILITRE)
            Kind.SERVING -> if (servingGrams > 0.0) grams / servingGrams else 0.0
        }

        fun next(): ServingUnit = entries[(ordinal + 1) % entries.size]

        fun previous(): ServingUnit = entries[(ordinal + entries.size - 1) % entries.size]

        private enum class Kind { MASS, VOLUME, SERVING }
    }

    fun gramsFor(amount: Double, unit: ServingUnit, servingGrams: Double): Double =
        unit.gramsFor(amount, servingGrams)

    fun amountFor(grams: Double, unit: ServingUnit, servingGrams: Double): Double =
        unit.amountFor(grams, servingGrams)

    /** Kcal is always shown whole. */
    fun formatKcal(value: Double): String = value.roundToLong().toString()

    /** Grams are whole at 10 and above, one decimal below that. */
    fun formatGrams(value: Double): String =
        if (abs(value) >= 10.0) value.roundToLong().toString() else oneDecimal(value)

    /** Sodium and other milligram values are whole. */
    fun formatMilligrams(value: Double): String = value.roundToLong().toString()

    /** Vitamins and other microgram values carry one decimal. */
    fun formatMicrograms(value: Double): String = oneDecimal(value)

    fun formatWeight(kg: Double, system: UnitSystem): String = when (system) {
        UnitSystem.METRIC -> "${oneDecimal(kg)} kg"
        UnitSystem.IMPERIAL -> "${oneDecimal(kg * 1000.0 / GRAMS_PER_POUND)} lb"
    }

    fun formatVolume(ml: Double, system: UnitSystem): String = when (system) {
        UnitSystem.METRIC -> "${oneDecimal(ml / 1000.0)} L"
        UnitSystem.IMPERIAL -> "${oneDecimal(ml / MILLILITRES_PER_FLUID_OUNCE)} fl oz"
    }

    fun waterGlassMillilitres(system: UnitSystem): Double = when (system) {
        UnitSystem.METRIC -> 250.0
        UnitSystem.IMPERIAL -> 8.0 * MILLILITRES_PER_FLUID_OUNCE
    }

    /** Quick-add label in the unit the glass is actually measured in. */
    fun formatWaterQuickAdd(ml: Double, system: UnitSystem): String = when (system) {
        UnitSystem.METRIC -> "${ml.roundToLong()} ml"
        UnitSystem.IMPERIAL -> "${oneDecimal(ml / MILLILITRES_PER_FLUID_OUNCE)} fl oz"
    }

    private fun oneDecimal(value: Double): String {
        val scaled = (value * 10.0).roundToLong()
        val whole = scaled / 10
        val fraction = abs(scaled % 10)
        return "$whole.$fraction"
    }
}
