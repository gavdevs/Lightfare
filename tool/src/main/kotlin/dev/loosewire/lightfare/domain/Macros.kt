package dev.loosewire.lightfare.domain

import kotlin.math.floor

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

    fun shareOf(shade: MacroShade): Double? = when (shade) {
        MacroShade.PROTEIN -> protein
        MacroShade.CARBOHYDRATE -> carbohydrate
        MacroShade.FAT -> fat
    }
}

/**
 * One step of the macro shade ladder, ordered protein, carbohydrate, fat. A row's marker and the
 * bar segment both read this same step, so the two can never disagree; [mix] is how far the
 * content colour moves toward the field.
 */
enum class MacroShade(val mix: Float) {
    PROTEIN(0f),
    CARBOHYDRATE(0.45f),
    FAT(0.72f),
}

/** Whole percentages of the day's macro energy. A zero or unknown macro has none. */
data class MacroPercentages(
    val protein: Int?,
    val carbohydrate: Int?,
    val fat: Int?,
) {
    val total: Int get() = listOfNotNull(protein, carbohydrate, fat).sum()

    fun percentOf(shade: MacroShade): Int? = when (shade) {
        MacroShade.PROTEIN -> protein
        MacroShade.CARBOHYDRATE -> carbohydrate
        MacroShade.FAT -> fat
    }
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

    /**
     * Whole percentages of the day's macro energy. Floors are handed the leftover point by largest
     * remainder (ties keep protein, carbohydrate, fat order), so full-day labels total 100 rather
     * than 99.
     */
    fun percentages(shares: MacroShares): MacroPercentages {
        val known = MacroShade.entries.mapNotNull { shade ->
            shares.shareOf(shade)?.takeIf { it > 0.0 }?.let { shade to it * 100.0 }
        }
        if (known.isEmpty()) return MacroPercentages(null, null, null)

        val whole = known.map { floor(it.second).toInt() }.toMutableList()
        var left = 100 - whole.sum()
        val byFraction = known.indices.sortedByDescending { known[it].second - whole[it] }
        var cursor = 0
        while (left > 0 && byFraction.isNotEmpty()) {
            whole[byFraction[cursor % byFraction.size]] += 1
            left -= 1
            cursor += 1
        }

        val percentages = MacroShade.entries.associateWith { shade ->
            val index = known.indexOfFirst { it.first == shade }
            if (index < 0) null else whole[index]
        }
        return MacroPercentages(
            protein = percentages[MacroShade.PROTEIN],
            carbohydrate = percentages[MacroShade.CARBOHYDRATE],
            fat = percentages[MacroShade.FAT],
        )
    }
}
