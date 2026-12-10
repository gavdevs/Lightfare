package dev.loosewire.lightfare.domain

/**
 * Each macro's share of the day's macro energy. Energy factors are 4 kcal/g for protein and
 * carbohydrate and 9 kcal/g for fat. A macro with no value has a null share, never a zero share,
 * so the UI can leave it out instead of drawing an implied zero.
 */
data class MacroShares(
    val protein: Double?,
    val carbohydrate: Double?,
    val fat: Double?,
) {
    val known: Boolean get() = protein != null || carbohydrate != null || fat != null
}

object Macros {
    const val KCAL_PER_GRAM_PROTEIN = 4.0
    const val KCAL_PER_GRAM_CARBOHYDRATE = 4.0
    const val KCAL_PER_GRAM_FAT = 9.0

    fun energyShares(
        proteinG: Double?,
        carbohydrateG: Double?,
        fatG: Double?,
    ): MacroShares {
        val proteinKcal = proteinG?.times(KCAL_PER_GRAM_PROTEIN)
        val carbohydrateKcal = carbohydrateG?.times(KCAL_PER_GRAM_CARBOHYDRATE)
        val fatKcal = fatG?.times(KCAL_PER_GRAM_FAT)
        val total = listOfNotNull(proteinKcal, carbohydrateKcal, fatKcal).sum()
        if (total <= 0.0) return MacroShares(null, null, null)

        fun share(kcal: Double?): Double? =
            kcal?.let { (it / total).coerceIn(0.0, 1.0) }

        return MacroShares(
            protein = share(proteinKcal),
            carbohydrate = share(carbohydrateKcal),
            fat = share(fatKcal),
        )
    }
}
