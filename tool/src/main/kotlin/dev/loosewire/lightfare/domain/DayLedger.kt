package dev.loosewire.lightfare.domain

/**
 * One day's nutrients, split into what the diary has committed and what the add flow is still
 * previewing. A draft never contributes to [totals]: only a committed save can change the day.
 * [preview] is the number the add screen shows for the amount under consideration; it is never
 * written to the diary and disappears with the add screen.
 */
data class DayLedger(
    val committed: List<NutrientAmounts> = emptyList(),
    val pending: NutrientAmounts? = null,
) {
    /** The diary's own total. A pending draft is deliberately absent. */
    val totals: NutrientAmounts
        get() = DayTotals.sum(committed)

    /** What the day would read with the draft added; only the add screen ever asks for this. */
    val preview: NutrientAmounts
        get() = pending?.let { totals + it } ?: totals

    val hasEntries: Boolean
        get() = committed.isNotEmpty()
}
