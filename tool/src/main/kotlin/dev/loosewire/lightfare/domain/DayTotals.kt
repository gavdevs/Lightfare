package dev.loosewire.lightfare.domain

object DayTotals {
    /**
     * Sums one day's logged nutrients. A nutrient that no entry reports stays null; known values
     * are added even when other entries leave that nutrient blank.
     */
    fun sum(entries: List<NutrientAmounts>): NutrientAmounts =
        entries.fold(NutrientAmounts()) { total, entry -> total + entry }

    fun remainingKcal(goalKcal: Double, totals: NutrientAmounts): Double =
        goalKcal - (totals.energyKcal ?: 0.0)

    /** Null when either side is unknown, so the UI can say "unknown" rather than guess. */
    fun underNetCarbCeiling(netCarbsG: Double?, ceilingG: Double?): Boolean? {
        if (netCarbsG == null || ceilingG == null) return null
        return netCarbsG <= ceilingG
    }
}
