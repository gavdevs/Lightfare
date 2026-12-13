package dev.loosewire.lightfare.ui

import dev.loosewire.lightfare.domain.DayKey
import dev.loosewire.lightfare.domain.Units
import java.util.Locale

/**
 * The add panel's pure wording: the day it writes in the top bar, and the weigh-in row's trailing
 * value. Keeping it here lets the rules be tested without composing the screen.
 */
object AddChrome {
    /**
     * `ADD · FRI 11 · DINNER` on a past day, `ADD · DINNER` on today; `ADD TO · FRI 11` before a
     * meal is chosen, `ADD TO` on today.
     */
    fun title(date: String, today: String, meal: String?): String {
        val day = date.takeUnless { it == today }?.let(DayKey::shortLabel)
        val mealLabel = meal?.let { Meals.label(it).uppercase(Locale.US) }
        return when {
            mealLabel != null -> listOfNotNull("ADD", day, mealLabel).joinToString(" · ")
            day != null -> "ADD TO · $day"
            else -> "ADD TO"
        }
    }

    /**
     * The value stored for the viewed date, or a word that does not claim today: `LOG TODAY` only
     * on today, `NOT LOGGED` on a past day with no weigh-in.
     */
    fun weightTrailing(kg: Double?, system: Units.UnitSystem, date: String, today: String): String =
        when {
            kg != null -> Units.formatWeight(kg, system).uppercase(Locale.US)
            date == today -> "LOG TODAY"
            else -> "NOT LOGGED"
        }
}
