package dev.loosewire.lightfare.domain

enum class Sex { MALE, FEMALE }

enum class ActivityLevel(val factor: Double, val label: String) {
    SEDENTARY(1.2, "sedentary"),
    LIGHT(1.375, "light"),
    MODERATE(1.55, "moderate"),
    VERY(1.725, "very active"),
    EXTRA(1.9, "extra active"),
}

data class BodyStats(
    val heightCm: Double,
    val weightKg: Double,
    val age: Int,
    val sex: Sex,
    val activity: ActivityLevel,
)

data class DailyTargets(
    val kcal: Double,
    val proteinG: Double,
    val carbohydrateG: Double,
    val fatG: Double,
    val netCarbCeilingG: Double?,
)

object Targets {
    /** Mifflin-St Jeor. */
    fun bmr(stats: BodyStats): Double =
        10.0 * stats.weightKg +
            6.25 * stats.heightCm -
            5.0 * stats.age +
            if (stats.sex == Sex.MALE) 5.0 else -161.0

    fun tdee(stats: BodyStats): Double = bmr(stats) * stats.activity.factor

    /** A negative weekly rate loses weight; 7,700 kcal is one kilogram of body mass. */
    fun goalKcal(stats: BodyStats, weeklyRateKg: Double): Double =
        tdee(stats) + weeklyRateKg * 7700.0 / 7.0

    fun daily(stats: BodyStats, weeklyRateKg: Double, preset: DietPreset): DailyTargets {
        val kcal = goalKcal(stats, weeklyRateKg)
        val macros = Presets.macroGrams(kcal, preset)
        return DailyTargets(
            kcal = kcal,
            proteinG = macros.proteinG,
            carbohydrateG = macros.carbohydrateG,
            fatG = macros.fatG,
            netCarbCeilingG = Presets.netCarbCeilingG(preset),
        )
    }
}
