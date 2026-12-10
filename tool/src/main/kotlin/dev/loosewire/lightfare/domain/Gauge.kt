package dev.loosewire.lightfare.domain

/** Where a value sits on a rail whose end is the ceiling. */
data class GaugeReading(
    val fill: Float,
    val ceiling: Float,
    val over: Boolean,
)

object Gauge {
    /**
     * The value as a share of the rail, clamped at the end, with the ceiling marked. When the value
     * passes the ceiling the rail's scale follows the value, so the tick stays visible inside and
     * an over day is seen as over rather than hidden by the clamp. Either side unknown, or a
     * ceiling of zero, has no gauge at all.
     */
    fun of(value: Double?, ceiling: Double?): GaugeReading? {
        if (value == null || ceiling == null || ceiling <= 0.0) return null
        val scale = maxOf(value, ceiling)
        if (scale <= 0.0) return null
        return GaugeReading(
            fill = (value / scale).coerceIn(0.0, 1.0).toFloat(),
            ceiling = (ceiling / scale).coerceIn(0.0, 1.0).toFloat(),
            over = value > ceiling,
        )
    }
}
