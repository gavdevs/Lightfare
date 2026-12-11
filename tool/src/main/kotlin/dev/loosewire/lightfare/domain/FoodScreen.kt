package dev.loosewire.lightfare.domain

import java.util.Locale

/** The two uses of the one food screen. */
enum class FoodRoute { ADD, LOGGED }

/** The two footers the food screen can carry. */
enum class FoodFooter { ADD, SAVE_AND_DELETE }

/** The two kickers the food screen can carry. */
enum class FoodKicker { ADD_CONTEXT, LOGGED_CONTEXT }

/** Everything about the food screen that differs between its uses: the kicker and the footer. */
data class FoodChrome(val kicker: FoodKicker, val footer: FoodFooter)

/** The whole difference between adding a food and opening a logged one. */
fun foodChrome(route: FoodRoute): FoodChrome = when (route) {
    FoodRoute.ADD -> FoodChrome(FoodKicker.ADD_CONTEXT, FoodFooter.ADD)
    FoodRoute.LOGGED -> FoodChrome(FoodKicker.LOGGED_CONTEXT, FoodFooter.SAVE_AND_DELETE)
}

/**
 * The one line under the food's name. Adding names the meal, the browse category and the food's
 * 100 g energy; a logged entry names its meal, day and the amount under edit.
 */
fun foodKicker(
    kicker: FoodKicker,
    meal: String?,
    date: String,
    category: String?,
    energyPer100g: Double?,
    amount: String,
): String = when (kicker) {
    FoodKicker.ADD_CONTEXT -> join(
        meal,
        category,
        energyPer100g?.let { "${Units.formatKcal(it)} KCAL / 100 G" } ?: "UNKNOWN KCAL / 100 G",
    )

    FoodKicker.LOGGED_CONTEXT -> join(meal, DayKey.shortLabel(date), amount)
}

/** Joins the segments that exist, in the screen's one type case. */
private fun join(vararg parts: String?): String =
    parts.filter { !it.isNullOrBlank() }.joinToString(" · ").uppercase(Locale.US)
