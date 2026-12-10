package dev.loosewire.lightfare.domain

/**
 * v1 entries stored the amount in the chosen unit, so a row logged by serving still knows the
 * food's serving size: grams / quantity. The v2 migration recovers that value and keeps a 100 g
 * fallback for rows whose quantity is not a serving count.
 */
object LegacyServing {
    const val DEFAULT_GRAMS = 100.0

    fun servingGrams(unit: String, quantity: Double, grams: Double): Double =
        if (unit == Units.ServingUnit.SERVING.label && quantity > 0.0) {
            grams / quantity
        } else {
            DEFAULT_GRAMS
        }
}
