package dev.loosewire.lightfare.domain

enum class FastingPreset(val hours: Int, val label: String) {
    TWELVE_TWELVE(12, "12:12"),
    FOURTEEN_TEN(14, "14:10"),
    SIXTEEN_EIGHT(16, "16:8"),
    EIGHTEEN_SIX(18, "18:6"),
    TWENTY_FOUR(20, "20:4"),
    CUSTOM(0, "custom"),
}

data class FastWindow(
    val startMillis: Long,
    val endMillis: Long? = null,
) {
    val isActive: Boolean get() = endMillis == null
}

object Fasting {
    const val ALERT_TITLE = "FAST COMPLETE"
    private const val MILLIS_PER_MINUTE = 60_000L
    private const val MILLIS_PER_HOUR = 3_600_000L

    /** Stable per fast, so re-scheduling replaces the pending alert instead of duplicating it. */
    fun alertId(fastId: Long): String = "fast-$fastId"

    fun alertText(hours: Int): String = "${hours}H · EATING WINDOW OPEN"

    /** The window as a clock pair: 18 hours of fasting leaves a 6 hour eating window. */
    fun windowLabel(hours: Int): String = "$hours:${(24 - hours).coerceAtLeast(0)}"

    /** Elapsed time is always derived from timestamps, never accumulated while a screen is open. */
    fun elapsedMillis(startMillis: Long, endMillis: Long?, nowMillis: Long): Long =
        ((endMillis ?: nowMillis) - startMillis).coerceAtLeast(0L)

    fun targetEndMillis(startMillis: Long, hours: Int): Long? =
        if (hours <= 0) null else startMillis + hours * MILLIS_PER_HOUR

    /** The one instant the completion alert fires: exactly when the chosen window ends. */
    fun alertTriggerMillis(startMillis: Long, hours: Int): Long? = targetEndMillis(startMillis, hours)

    fun remainingMillis(startMillis: Long, hours: Int, nowMillis: Long): Long? {
        val end = targetEndMillis(startMillis, hours) ?: return null
        return (end - nowMillis).coerceAtLeast(0L)
    }

    /** 0..1 of the target window; null when the preset has no target. Over-target stays at 1. */
    fun targetFraction(startMillis: Long, hours: Int, nowMillis: Long): Float? {
        val end = targetEndMillis(startMillis, hours) ?: return null
        val targetMillis = end - startMillis
        if (targetMillis <= 0L) return null
        val elapsed = elapsedMillis(startMillis, null, nowMillis)
        return (elapsed.toDouble() / targetMillis).coerceIn(0.0, 1.0).toFloat()
    }

    fun isTargetMet(startMillis: Long, hours: Int, nowMillis: Long): Boolean? {
        val end = targetEndMillis(startMillis, hours) ?: return null
        return nowMillis >= end
    }

    /** "12H 40M"; minutes only under an hour. */
    fun formatElapsed(millis: Long): String {
        val totalMinutes = millis / MILLIS_PER_MINUTE
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return if (hours > 0) "${hours}H ${minutes}M" else "${minutes}M"
    }
}
