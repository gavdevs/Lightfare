package dev.loosewire.lightfare.ui

/** What the user hit in a meal row; the plus opens that row's chooser, never a toggle. */
sealed interface MealRowHit {
    data class Toggle(val meal: String) : MealRowHit
    data class Action(val meal: String) : MealRowHit
}

/** The accordion and the row chooser are distinct responses; a hit answers both. */
data class MealRowResponse(
    val openMeals: Set<String>,
    val actionMeal: String?,
)

/**
 * Pure rules for the diary's meal accordion. Open meals live in [DiaryState.openMeals] and are
 * session-only; only [MealRowHit.Toggle] may change them.
 */
object DiaryAccordion {
    fun toggle(open: Set<String>, meal: String): Set<String> =
        if (meal in open) open - meal else open + meal

    fun hit(open: Set<String>, hit: MealRowHit): MealRowResponse = when (hit) {
        is MealRowHit.Toggle -> MealRowResponse(toggle(open, hit.meal), actionMeal = null)
        is MealRowHit.Action -> MealRowResponse(open, actionMeal = hit.meal)
    }

    /** Copying the previous day is offered only when that day's meal has something to copy. */
    fun copyOffered(previousItems: Int): Boolean = previousItems > 0

    /** What an open meal with [count] entries reads; null while it has entries to list. */
    fun emptyLabel(count: Int, skipped: Boolean): String? = when {
        count > 0 -> null
        skipped -> "SKIPPED"
        else -> "EMPTY"
    }

    /**
     * The row's disclosure label: the meal, its current state, and what selecting the chevron
     * does next, e.g. `Lunch, collapsed, expand`.
     */
    fun disclosureLabel(meal: String, open: Boolean): String =
        if (open) "${Meals.label(meal)}, expanded, collapse"
        else "${Meals.label(meal)}, collapsed, expand"

    /** Marks the meal the clock is in on today's kicker, without expanding it. */
    fun kicker(dayKicker: String, showingToday: Boolean, currentMeal: String): String =
        if (showingToday) "$dayKicker · ${Meals.label(currentMeal).uppercase()}" else dayKicker

    /**
     * A food is added to the day being viewed, so any date at or before today can be added to. A
     * date that has not happened is still refused. An entry that already exists can be opened and
     * corrected on any date the diary can show.
     */
    fun addAllowed(date: String, today: String): Boolean = date <= today
}
