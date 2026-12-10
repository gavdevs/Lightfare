package dev.loosewire.lightfare.domain

import kotlin.math.max

/** One day of the seven-day sparkline. A null [kcal] is a gap, not a zero. */
data class SparkPoint(
    val date: String,
    val kcal: Double?,
)

object Sparkline {
    const val DAY_COUNT = 7

    /** The seven day keys ending at [today], oldest first. */
    fun datesEnding(today: String): List<String> =
        (DAY_COUNT - 1 downTo 0).map { offset -> DayKey.shift(today, -offset.toLong()) }

    fun week(today: String, kcalByDate: Map<String, Double?>): List<SparkPoint> =
        datesEnding(today).map { date -> SparkPoint(date = date, kcal = kcalByDate[date]) }

    /** The y ceiling is the larger of the goal and the highest known day, never zero. */
    fun ceiling(points: List<SparkPoint>, goalKcal: Double): Double =
        max(goalKcal.coerceAtLeast(0.0), points.mapNotNull { it.kcal }.maxOrNull() ?: 0.0)

    /** 0..1 for a known day; null for a gap or an unusable ceiling. */
    fun fraction(point: SparkPoint, ceiling: Double): Float? {
        val kcal = point.kcal ?: return null
        if (!ceiling.isFinite() || ceiling <= 0.0) return null
        return (kcal.coerceAtLeast(0.0) / ceiling).coerceIn(0.0, 1.0).toFloat()
    }

    fun goalFraction(ceiling: Double, goalKcal: Double): Float? {
        if (!ceiling.isFinite() || ceiling <= 0.0) return null
        return (goalKcal.coerceAtLeast(0.0) / ceiling).coerceIn(0.0, 1.0).toFloat()
    }
}
