package dev.loosewire.lightfare.ui

/** What the user hit in a meal row; the plus is its own target, never a toggle. */
sealed interface MealRowHit {
    data class Toggle(val meal: String) : MealRowHit
    data class Add(val meal: String) : MealRowHit
}

/** The accordion and the add flow are distinct responses; a hit answers both. */
data class MealRowResponse(
    val openMeals: Set<String>,
    val opensAdd: Boolean,
)

/**
 * Pure rules for the diary's meal accordion. Open meals live in [DiaryState.openMeals] and are
 * session-only; only [MealRowHit.Toggle] may change them.
 */
object DiaryAccordion {
    fun toggle(open: Set<String>, meal: String): Set<String> =
        if (meal in open) open - meal else open + meal

    fun hit(open: Set<String>, hit: MealRowHit): MealRowResponse = when (hit) {
        is MealRowHit.Toggle -> MealRowResponse(toggle(open, hit.meal), opensAdd = false)
        is MealRowHit.Add -> MealRowResponse(open, opensAdd = true)
    }

    /** What an open meal with [count] entries reads; null while it has entries to list. */
    fun emptyLabel(count: Int, skipped: Boolean): String? = when {
        count > 0 -> null
        skipped -> "SKIPPED"
        else -> "EMPTY"
    }

    /** Marks the meal the clock is in on today's kicker, without expanding it. */
    fun kicker(dayKicker: String, showingToday: Boolean, currentMeal: String): String =
        if (showingToday) "$dayKicker · ${Meals.label(currentMeal).uppercase()}" else dayKicker

    /**
     * A food is added to the day being viewed, so adding stays today-only. An entry that already
     * exists can be opened and corrected on any date the diary can show.
     */
    fun addAllowed(date: String, today: String): Boolean = date == today
}
