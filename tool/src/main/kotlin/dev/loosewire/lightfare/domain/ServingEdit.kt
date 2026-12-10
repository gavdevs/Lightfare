package dev.loosewire.lightfare.domain

import kotlin.math.roundToLong

/**
 * Portion editing keeps grams canonical: switching the display unit only recomputes the number
 * shown, while changing the amount derives new grams. A save therefore never rewrites a stored
 * gram value just because the unit changed.
 */
object ServingEdit {
    const val STEP = 0.25
    const val MIN_QUANTITY = 0.25

    fun stepperQuantity(quantity: Double, delta: Double): Double =
        round2((quantity + delta).coerceAtLeast(MIN_QUANTITY))

    /** The display amount for [grams] in [unit]; grams itself is left untouched. */
    fun displayQuantity(grams: Double, unit: Units.ServingUnit, servingGrams: Double): Double =
        round2(unit.amountFor(grams, servingGrams))

    fun gramsFor(quantity: Double, unit: Units.ServingUnit, servingGrams: Double): Double =
        unit.gramsFor(quantity, servingGrams)

    fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0
}
