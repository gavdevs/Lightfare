package dev.loosewire.lightfare.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/** How a completed fast reads against the window the page is set to. */
enum class FastBucket { MET, SHORT, ABSENT }

/** A completed fast, from the start timestamp to the end timestamp. */
data class FastSpan(val startMillis: Long, val endMillis: Long)

/** One column of the seven-day chart. A null [hours] is an absent day, never a zero. */
data class FastDay(
    val date: String,
    val initial: String,
    val hours: Double?,
    val bucket: FastBucket,
)

/** History numbers. Null means there is nothing to measure, which reads as unknown. */
data class FastHistoryStats(
    val streakDays: Int?,
    val averageHours: Double?,
    val longestHours: Double?,
)

object FastHistory {
    const val DAY_COUNT = 7
    private const val MILLIS_PER_HOUR = 3_600_000.0

    fun hours(span: FastSpan): Double =
        (span.endMillis - span.startMillis).coerceAtLeast(0L) / MILLIS_PER_HOUR

    /** Met at the window or later; short below it; absent when no fast was recorded. */
    fun bucket(span: FastSpan?, targetHours: Int): FastBucket = when {
        span == null || targetHours <= 0 -> FastBucket.ABSENT
        hours(span) < targetHours -> FastBucket.SHORT
        else -> FastBucket.MET
    }

    /**
     * The local day a fast belongs to, taken from its completion: an overnight fast is the day
     * you finished it and opened the eating window, not the evening you began it.
     */
    fun dayOf(span: FastSpan, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(span.endMillis).atZone(zone).toLocalDate().toString()

    /** One letter for the chart's column foot; duplicates (T, S) are expected in a week. */
    fun initial(date: String): String =
        LocalDate.parse(date).dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.US)

    /**
     * The seven days ending at [today], oldest first. A day with more than one completed fast
     * shows its longest; a day with none is absent.
     */
    fun week(
        today: String,
        targetHours: Int,
        fasts: List<FastSpan>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<FastDay> {
        val byDay = fasts.groupBy { dayOf(it, zone) }
        return (DAY_COUNT - 1 downTo 0).map { offset ->
            val date = DayKey.shift(today, -offset.toLong())
            val span = byDay[date]?.maxByOrNull { hours(it) }
            FastDay(
                date = date,
                initial = initial(date),
                hours = span?.let { hours(it) },
                bucket = bucket(span, targetHours),
            )
        }
    }

    /**
     * Streak, average and longest over the completed fasts supplied (the repository caps these at
     * the last seven). The streak counts consecutive days ending today; a day without a completed
     * fast yet does not break it, because today's fast may still be running. Any other gap, or a
     * fast that fell short of the target, ends the streak at zero.
     */
    fun stats(
        fasts: List<FastSpan>,
        today: String,
        targetHours: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): FastHistoryStats {
        if (fasts.isEmpty()) return FastHistoryStats(null, null, null)
        val durations = fasts.map { hours(it) }
        return FastHistoryStats(
            streakDays = streak(fasts, today, targetHours, zone),
            averageHours = durations.average(),
            longestHours = durations.max(),
        )
    }

    fun streak(
        fasts: List<FastSpan>,
        today: String,
        targetHours: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Int? {
        if (fasts.isEmpty()) return null
        val metDays = fasts.mapNotNull { span ->
            dayOf(span, zone).takeIf { bucket(span, targetHours) == FastBucket.MET }
        }.toSet()
        val recordedDays = fasts.map { dayOf(it, zone) }.toSet()
        var day = LocalDate.parse(today)
        if (day.toString() !in recordedDays) day = day.minusDays(1)
        var count = 0
        while (day.toString() in metDays) {
            count++
            day = day.minusDays(1)
        }
        return count
    }
}
