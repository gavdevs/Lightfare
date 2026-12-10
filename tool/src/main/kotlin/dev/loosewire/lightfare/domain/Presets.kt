package dev.loosewire.lightfare.domain

enum class DietPreset(val label: String) {
    BALANCED("balanced"),
    HIGH_PROTEIN("high protein"),
    KETO("keto"),
    MEDITERRANEAN("Mediterranean"),
}

data class MacroSplit(
    val proteinPercent: Int,
    val carbohydratePercent: Int,
    val fatPercent: Int,
) {
    init {
        require(proteinPercent + carbohydratePercent + fatPercent == 100) {
            "macro split must total 100%"
        }
    }
}

data class MacroGrams(
    val proteinG: Double,
    val carbohydrateG: Double,
    val fatG: Double,
)

object Presets {
    const val KETO_NET_CARB_CEILING_G = 30.0

    fun split(preset: DietPreset): MacroSplit = when (preset) {
        DietPreset.BALANCED -> MacroSplit(30, 40, 30)
        DietPreset.HIGH_PROTEIN -> MacroSplit(40, 30, 30)
        DietPreset.KETO -> MacroSplit(25, 5, 70)
        DietPreset.MEDITERRANEAN -> MacroSplit(20, 45, 35)
    }

    fun netCarbCeilingG(preset: DietPreset): Double? = when (preset) {
        DietPreset.KETO -> KETO_NET_CARB_CEILING_G
        else -> null
    }

    fun macroGrams(calorieGoal: Double, preset: DietPreset): MacroGrams {
        val split = split(preset)
        return MacroGrams(
            proteinG = calorieGoal * split.proteinPercent / 100.0 / 4.0,
            carbohydrateG = calorieGoal * split.carbohydratePercent / 100.0 / 4.0,
            fatG = calorieGoal * split.fatPercent / 100.0 / 9.0,
        )
    }
}
