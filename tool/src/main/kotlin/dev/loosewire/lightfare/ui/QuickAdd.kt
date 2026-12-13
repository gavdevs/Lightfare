package dev.loosewire.lightfare.ui

/** One tap on quick add: a meal opens its food list; weight opens today's weigh-in. */
sealed interface QuickAddRow {
    data class Meal(val meal: String) : QuickAddRow
    data object Weight : QuickAddRow

    /** The mark on the row's leading edge; every row that opens something carries one. */
    val glyph: Glyph
        get() = when (this) {
            is Meal -> mealGlyph(meal)
            Weight -> Glyph.WEIGHT
        }
}

object QuickAdd {
    /**
     * The panel's rows, top to bottom. The meals keep their clock order; today's weigh-in is an
     * action on the same list, so it follows them rather than displacing one of them.
     */
    val rows: List<QuickAddRow> =
        Meals.ALL.map { QuickAddRow.Meal(it) } + QuickAddRow.Weight

    /**
     * The meal the plus opens on [date]: the clock's meal on today, nothing on a day before today —
     * there the add flow opens its chooser so a weigh-in can be logged for that date.
     */
    fun mealFor(date: String, today: String, clockMeal: String): String? =
        if (date < today) null else clockMeal
}
