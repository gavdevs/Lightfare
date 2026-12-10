package dev.loosewire.lightfare.ui

import dev.loosewire.lightfare.domain.NutrientStatus
import dev.loosewire.lightfare.domain.Nutrients
import dev.loosewire.lightfare.domain.Units
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object Format {
    fun integer(value: Double): String = grouped(value.roundToLong())

    fun kcal(value: Double?): String = value?.let { integer(it) } ?: "unknown"

    fun quantity(value: Double): String =
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')

    fun grams(value: Double?): String = value?.let { Units.formatGrams(it) } ?: "unknown"

    fun microValue(status: NutrientStatus): String =
        if (status.amount == null) "unknown" else "${Nutrients.formatAmount(status)} ${status.definition.unit}"

    fun percent(status: NutrientStatus): String =
        status.percentOfDailyValue?.let { "${it.roundToLong()}%" } ?: ""

    /** A full-table value with its own unit; missing stays `unknown`, never a zero. */
    fun nutrientValue(status: NutrientStatus): String {
        val value = status.amount ?: return "unknown"
        val shown = when (status.definition.unit) {
            "kcal" -> Units.formatKcal(value)
            "mg" -> Units.formatMilligrams(value)
            "µg" -> Units.formatMicrograms(value)
            else -> Units.formatGrams(value)
        }
        return "$shown ${status.definition.unit}"
    }

    fun clockTime(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMillis).atZone(zone)
            .format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))


    private fun grouped(value: Long): String {
        val negative = value < 0
        val digits = abs(value).toString()
        val grouped = digits.reversed().chunked(3).joinToString(",").reversed()
        return if (negative) "-$grouped" else grouped
    }
}
