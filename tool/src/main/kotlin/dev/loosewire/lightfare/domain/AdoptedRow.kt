package dev.loosewire.lightfare.domain

/**
 * A row adopted from the server carries only whole-portion totals and grams. The per-100 g vector
 * is derived from those two once, on adopt, and stored with the row: every later portion is that
 * vector times grams, so re-portions never compound a rounding and never need the catalogue.
 */
object AdoptedRow {
    /** `totals / grams * 100`; null when the row reports no grams, where no vector exists. */
    fun vector(totals: NutrientAmounts, grams: Double): NutrientAmounts? =
        if (grams > 0.0) EntryDetail.per100g(totals, grams) else null

    /** The row's totals at [grams] of the stored vector. Missing stays missing, never zero. */
    fun totals(vector: NutrientAmounts, grams: Double): NutrientAmounts = vector.forGrams(grams)
}
