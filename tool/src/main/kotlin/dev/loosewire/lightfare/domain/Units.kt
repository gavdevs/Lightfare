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
    const val CM_PER_INCH = 2.54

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

    /** Height is feet and inches in the US system, rounded to the nearest whole inch. */
    fun formatHeight(cm: Double, system: UnitSystem): String = when (system) {
        UnitSystem.METRIC -> "${oneDecimal(cm)} cm"
        UnitSystem.IMPERIAL -> "${heightFeet(cm)} FT ${heightInches(cm)} IN"
    }

    fun heightFeet(cm: Double): Int = (heightTotalInches(cm) / 12).toInt()

    fun heightInches(cm: Double): Int = (heightTotalInches(cm) % 12).toInt()

    /**
     * The imperial editor stores whole centimetres: 5 ft 10 in is 177.8 cm, saved as 178 cm, so
     * the field pair and the displayed inches round-trip without drifting.
     */
    fun heightCm(feet: Int, inches: Int): Double =
        ((feet * 12 + inches) * CM_PER_INCH).roundToLong().toDouble()

    private fun heightTotalInches(cm: Double): Long = (cm / CM_PER_INCH).roundToLong()

    /** Display value in the selected system, for a field the user edits. */
    fun displayWeight(kg: Double, system: UnitSystem): Double = when (system) {
        UnitSystem.METRIC -> kg
        UnitSystem.IMPERIAL -> kg * 1000.0 / GRAMS_PER_POUND
    }

    fun weightKg(displayed: Double, system: UnitSystem): Double = when (system) {
        UnitSystem.METRIC -> displayed
        UnitSystem.IMPERIAL -> displayed * GRAMS_PER_POUND / 1000.0
    }

    /** The rate is always a magnitude: the goal direction carries the sign. */
    fun formatGoalRate(kgPerWeek: Double, system: UnitSystem): String {
        val value = when (system) {
            UnitSystem.METRIC -> kgPerWeek
            UnitSystem.IMPERIAL -> kgPerWeek * 1000.0 / GRAMS_PER_POUND
        }
        val unit = if (system == UnitSystem.METRIC) "kg" else "lb"
        return "${oneDecimal(abs(value))} $unit/week"
    }

    fun displayGoalRate(kgPerWeek: Double, system: UnitSystem): Double = when (system) {
        UnitSystem.METRIC -> kgPerWeek
        UnitSystem.IMPERIAL -> kgPerWeek * 1000.0 / GRAMS_PER_POUND
    }

    fun goalRateKgPerWeek(displayed: Double, system: UnitSystem): Double = when (system) {
        UnitSystem.METRIC -> displayed
        UnitSystem.IMPERIAL -> displayed * GRAMS_PER_POUND / 1000.0
    }

    fun displayWater(ml: Double, system: UnitSystem): Double = when (system) {
        UnitSystem.METRIC -> ml / 1000.0
        UnitSystem.IMPERIAL -> ml / MILLILITRES_PER_FLUID_OUNCE
    }

    fun waterMl(displayed: Double, system: UnitSystem): Double = when (system) {
        UnitSystem.METRIC -> displayed * 1000.0
        UnitSystem.IMPERIAL -> displayed * MILLILITRES_PER_FLUID_OUNCE
    }

    fun formatVolume(ml: Double, system: UnitSystem): String = when (system) {
        UnitSystem.METRIC -> "${oneDecimal(ml / 1000.0)} L"
        UnitSystem.IMPERIAL -> "${oneDecimal(ml / MILLILITRES_PER_FLUID_OUNCE)} fl oz"
    }

    /**
     * A logged row as the current global unit system should show it: servings stay servings,
     * mass is ounces under imperial, volume is fluid ounces, and the stored grams never change.
     */
    fun displayQuantity(
        quantity: Double,
        unitLabel: String,
        system: UnitSystem,
        servingGrams: Double,
    ): QuantityDisplay {
        val unit = ServingUnit.entries.firstOrNull { it.label == unitLabel } ?: return QuantityDisplay(quantity, unitLabel)
        if (unit == ServingUnit.SERVING) return QuantityDisplay(quantity, unit.label)
        val grams = unit.gramsFor(quantity, servingGrams)
        return when (system) {
            UnitSystem.METRIC -> when (unit) {
                ServingUnit.OUNCE, ServingUnit.POUND, ServingUnit.FLUID_OUNCE, ServingUnit.CUP ->
                    if (unit.isMass()) QuantityDisplay(grams, ServingUnit.GRAM.label)
                    else QuantityDisplay(grams, ServingUnit.MILLILITRE.label)
                ServingUnit.KILOGRAM -> QuantityDisplay(grams, ServingUnit.GRAM.label)
                ServingUnit.LITRE -> QuantityDisplay(grams, ServingUnit.MILLILITRE.label)
                else -> QuantityDisplay(quantity, unit.label)
            }
            UnitSystem.IMPERIAL -> if (unit.isMass()) {
                QuantityDisplay(grams / GRAMS_PER_OUNCE, ServingUnit.OUNCE.label)
            } else if (unit.isVolume()) {
                QuantityDisplay(grams / MILLILITRES_PER_FLUID_OUNCE, ServingUnit.FLUID_OUNCE.label)
            } else {
                QuantityDisplay(quantity, unit.label)
            }
        }
    }

    /** The display unit a stored entry should open in under the current global system. */
    fun preferredServingUnit(unit: ServingUnit, system: UnitSystem): ServingUnit = when (system) {
        UnitSystem.METRIC -> when (unit) {
            ServingUnit.OUNCE, ServingUnit.POUND -> ServingUnit.GRAM
            ServingUnit.FLUID_OUNCE, ServingUnit.CUP -> ServingUnit.MILLILITRE
            ServingUnit.KILOGRAM -> ServingUnit.GRAM
            ServingUnit.LITRE -> ServingUnit.MILLILITRE
            else -> unit
        }
        UnitSystem.IMPERIAL -> when (unit) {
            ServingUnit.GRAM, ServingUnit.KILOGRAM -> ServingUnit.OUNCE
            ServingUnit.MILLILITRE, ServingUnit.LITRE -> ServingUnit.FLUID_OUNCE
            else -> unit
        }
    }

    private fun ServingUnit.isMass(): Boolean =
        this == ServingUnit.GRAM || this == ServingUnit.KILOGRAM ||
            this == ServingUnit.OUNCE || this == ServingUnit.POUND

    private fun ServingUnit.isVolume(): Boolean =
        this == ServingUnit.MILLILITRE || this == ServingUnit.LITRE ||
            this == ServingUnit.FLUID_OUNCE || this == ServingUnit.CUP

    data class QuantityDisplay(val amount: Double, val label: String)

    /** A water amount for a text field: millilitres under metric, fluid ounces under imperial. */
    fun displayWaterAmount(ml: Double, system: UnitSystem): Double = when (system) {
        UnitSystem.METRIC -> ml
        UnitSystem.IMPERIAL -> ml / MILLILITRES_PER_FLUID_OUNCE
    }

    fun waterAmountMl(displayed: Double, system: UnitSystem): Double = when (system) {
        UnitSystem.METRIC -> displayed
        UnitSystem.IMPERIAL -> displayed * MILLILITRES_PER_FLUID_OUNCE
    }

    /** A water amount carries the unit it was measured in: whole ml, or one-decimal fl oz. */
    fun formatWaterAmount(ml: Double, system: UnitSystem): String = when (system) {
        UnitSystem.METRIC -> "${ml.roundToLong()} ml"
        UnitSystem.IMPERIAL -> "${oneDecimal(ml / MILLILITRES_PER_FLUID_OUNCE)} fl oz"
    }

    /**
     * A water amount read aloud: whole millilitres, or fluid ounces that drop a trailing zero
     * when the amount is exact, so a glyph announces "32 fluid ounces" rather than "32.0".
     */
    fun spokenWaterAmount(ml: Double, system: UnitSystem): String = when (system) {
        UnitSystem.METRIC -> "${ml.roundToLong()} millilitres"
        UnitSystem.IMPERIAL -> "${spokenOunces(ml / MILLILITRES_PER_FLUID_OUNCE)} fluid ounces"
    }

    private fun spokenOunces(ounces: Double): String {
        val scaled = (ounces * 10.0).roundToLong()
        return if (scaled % 10L == 0L) (scaled / 10L).toString() else oneDecimal(ounces)
    }

    private fun oneDecimal(value: Double): String {
        val scaled = (value * 10.0).roundToLong()
        val whole = scaled / 10
        val fraction = abs(scaled % 10)
        return "$whole.$fraction"
    }
}
