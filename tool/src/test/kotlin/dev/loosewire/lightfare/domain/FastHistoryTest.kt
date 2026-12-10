package dev.loosewire.lightfare.domain

import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FastHistoryTest {
    private val zone = ZoneOffset.UTC
    private val hour = 3_600_000L

    private fun end(date: String, hourOfDay: Int = 12): Long =
        LocalDate.parse(date).atTime(hourOfDay, 0).toInstant(zone).toEpochMilli()

    /** A completed fast of [hours] ending at noon on [date]; it began the night before. */
    private fun span(date: String, hours: Int): FastSpan =
        FastSpan(end(date) - hours * hour, end(date))

    @Test
    fun bucketCountsTheWindowAsMet() {
        assertEquals(FastBucket.MET, FastHistory.bucket(span("2026-12-08", 16), 16))
        assertEquals(FastBucket.MET, FastHistory.bucket(span("2026-12-08", 20), 16))
        assertEquals(FastBucket.SHORT, FastHistory.bucket(span("2026-12-08", 15), 16))
        assertEquals(FastBucket.ABSENT, FastHistory.bucket(null, 16))
        assertEquals(FastBucket.ABSENT, FastHistory.bucket(span("2026-12-08", 16), 0))
    }

    @Test
    fun aDayWithoutAFastHasNoBar() {
        val days = FastHistory.week(
            today = "2026-12-10",
            targetHours = 16,
            fasts = listOf(span("2026-12-08", 16), span("2026-12-09", 12)),
            zone = zone,
        )

        assertEquals(listOf("2026-12-04", "2026-12-05", "2026-12-06", "2026-12-07", "2026-12-08", "2026-12-09", "2026-12-10"), days.map { it.date })
        assertNull(days[3].hours)
        assertEquals(FastBucket.ABSENT, days[3].bucket)
        assertEquals(16.0, days[4].hours!!, 1e-9)
        assertEquals(FastBucket.MET, days[4].bucket)
        assertEquals(12.0, days[5].hours!!, 1e-9)
        assertEquals(FastBucket.SHORT, days[5].bucket)
        assertEquals(FastBucket.ABSENT, days[6].bucket)
    }

    @Test
    fun aWeekWithNoCompletedFastIsEntirelyAbsent() {
        val days = FastHistory.week(
            today = "2026-12-10",
            targetHours = 16,
            fasts = emptyList(),
            zone = zone,
        )

        assertEquals(FastHistory.DAY_COUNT, days.size)
        assertTrue(days.all { it.hours == null })
        assertTrue(days.all { it.bucket == FastBucket.ABSENT })
    }

    @Test
    fun aDayWithTwoFastsShowsTheLongerOne() {
        val days = FastHistory.week(
            today = "2026-12-10",
            targetHours = 16,
            fasts = listOf(span("2026-12-10", 10), span("2026-12-10", 18)),
            zone = zone,
        )

        assertEquals(18.0, days.last().hours!!, 1e-9)
        assertEquals(FastBucket.MET, days.last().bucket)
    }

    @Test
    fun historyNumbersAreUnknownWithoutCompletedFasts() {
        val stats = FastHistory.stats(emptyList(), "2026-12-10", 16, zone)

        assertNull(stats.streakDays)
        assertNull(stats.averageHours)
        assertNull(stats.longestHours)
    }

    @Test
    fun averageAndLongestCoverTheSuppliedFasts() {
        val stats = FastHistory.stats(
            fasts = listOf(span("2026-12-06", 12), span("2026-12-07", 16), span("2026-12-08", 20)),
            today = "2026-12-10",
            targetHours = 16,
            zone = zone,
        )

        assertEquals(16.0, stats.averageHours!!, 1e-9)
        assertEquals(20.0, stats.longestHours!!, 1e-9)
        assertEquals(0, stats.streakDays)
    }

    @Test
    fun aDayStillRunningDoesNotBreakTheStreak() {
        val stats = FastHistory.stats(
            fasts = listOf(span("2026-12-08", 16), span("2026-12-09", 18)),
            today = "2026-12-10",
            targetHours = 16,
            zone = zone,
        )

        assertEquals(2, stats.streakDays)
    }

    @Test
    fun consecutiveMetDaysEndingTodayFormTheStreak() {
        val stats = FastHistory.stats(
            fasts = listOf(span("2026-12-08", 16), span("2026-12-09", 16), span("2026-12-10", 17)),
            today = "2026-12-10",
            targetHours = 16,
            zone = zone,
        )

        assertEquals(3, stats.streakDays)
    }

    @Test
    fun aShortFastTodayEndsTheStreakAtZero() {
        val stats = FastHistory.stats(
            fasts = listOf(span("2026-12-08", 16), span("2026-12-09", 16), span("2026-12-10", 12)),
            today = "2026-12-10",
            targetHours = 16,
            zone = zone,
        )

        assertEquals(0, stats.streakDays)
    }

    @Test
    fun aGapBreaksTheStreak() {
        val stats = FastHistory.stats(
            fasts = listOf(span("2026-12-06", 16), span("2026-12-08", 16), span("2026-12-09", 16)),
            today = "2026-12-10",
            targetHours = 16,
            zone = zone,
        )

        assertEquals(2, stats.streakDays)
    }
}
