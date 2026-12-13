package dev.loosewire.lightfare.domain

/**
 * The stored body weight the targets use. It follows the latest-dated weigh-in, so logging a past
 * day never rolls the value back to an older measurement.
 */
object WeightLog {
    /** The [kg] stored for the greatest ISO [date] in [weights]; null when the log is empty. */
    fun latestKg(weights: List<Pair<String, Double>>): Double? =
        weights.maxByOrNull { it.first }?.second
}
