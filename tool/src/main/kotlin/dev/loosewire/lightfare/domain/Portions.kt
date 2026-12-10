package dev.loosewire.lightfare.domain

/** One household measure as the seed stores it; grams are canonical, the label is display text. */
data class FoodPortion(
    val label: String,
    val grams: Double,
)

/**
 * A unit offered by the food detail. Grams, ounces and servings are the fixed choices; a portion
 * carries one USDA household measure and its gram weight. Every conversion returns grams, so a
 * chosen portion never writes a converted value back into storage.
 */
sealed interface EntryUnit {
    val label: String

    /** How far one tap of `−`/`+` moves the count: grams step by one, everything else by a quarter. */
    val step: Double

    fun gramsFor(count: Double, servingGrams: Double): Double

    fun countFor(grams: Double, servingGrams: Double): Double

    data object Gram : EntryUnit {
        override val label = "GRAMS"
        override val step = 1.0
        override fun gramsFor(count: Double, servingGrams: Double): Double = count
        override fun countFor(grams: Double, servingGrams: Double): Double = grams
    }

    data object Ounce : EntryUnit {
        override val label = "OUNCES"
        override val step = ServingEdit.STEP
        override fun gramsFor(count: Double, servingGrams: Double): Double =
            count * Units.GRAMS_PER_OUNCE
        override fun countFor(grams: Double, servingGrams: Double): Double =
            grams / Units.GRAMS_PER_OUNCE
    }

    data object Serving : EntryUnit {
        override val label = "SERVING"
        override val step = ServingEdit.STEP
        override fun gramsFor(count: Double, servingGrams: Double): Double = count * servingGrams
        override fun countFor(grams: Double, servingGrams: Double): Double =
            if (servingGrams > 0.0) grams / servingGrams else 0.0
    }

    /** A USDA portion: one household measure is [portion].grams, regardless of the food's serving. */
    data class Portion(val portion: FoodPortion) : EntryUnit {
        override val label: String get() = portion.label
        override val step = ServingEdit.STEP
        override fun gramsFor(count: Double, servingGrams: Double): Double =
            count * portion.grams
        override fun countFor(grams: Double, servingGrams: Double): Double =
            if (portion.grams > 0.0) grams / portion.grams else 0.0
    }
}
