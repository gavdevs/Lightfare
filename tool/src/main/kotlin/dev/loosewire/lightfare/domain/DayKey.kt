package dev.loosewire.lightfare.domain

import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/** Day keys are ISO local dates ("2026-12-09") in the device's zone. */
object DayKey {
    fun today(zone: ZoneId = ZoneId.systemDefault(), clock: Clock = Clock.system(zone)): String =
        LocalDate.now(clock).toString()

    fun isToday(date: String, zone: ZoneId = ZoneId.systemDefault(), clock: Clock = Clock.system(zone)): Boolean =
        date == today(zone, clock)

    fun shift(date: String, days: Long): String = LocalDate.parse(date).plusDays(days).toString()

    /** "WED 9" */
    fun shortLabel(date: String): String {
        val parsed = LocalDate.parse(date)
        val weekday = parsed.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US).uppercase(Locale.US)
        return "$weekday ${parsed.dayOfMonth}"
    }

    /** "WED 9 · TODAY" or "TUE 8". */
    fun kicker(date: String, today: String): String =
        if (date == today) "${shortLabel(date)} · TODAY" else shortLabel(date)
}
