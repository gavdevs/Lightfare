package dev.loosewire.lightfare.domain

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToLong

/** One container in the row. [fill] is 0..1, so a half glass keeps its true fraction. */
data class WaterBlock(val fill: Float) {
    val isEmpty: Boolean get() = fill <= 0f
    val isFull: Boolean get() = fill >= 1f
    val isPartial: Boolean get() = fill > 0f && fill < 1f
}

/** The day's water as a row of container glyphs, one glyph per container. */
data class WaterScale(
    val totalMl: Double,
    val goalMl: Double,
    val containerMl: Double,
    val blocks: List<WaterBlock>,
    /** Containers logged beyond the row; the row stays full and this count carries the excess. */
    val overflow: Int,
) {
    /** Index of the glyph holding the last logged container, or null when nothing is logged. */
    val cursor: Int?
        get() = if (totalMl > 0.0 && blocks.isNotEmpty()) {
            (ceil(totalMl / containerMl).toInt() - 1).coerceIn(0, blocks.lastIndex)
        } else {
            null
        }
}

/**
 * Water is a scale, not a counter: the wheel turns the day's total one container at a time and
 * the glyph row shows exactly that total. The glyph count comes from the goal and the container,
 * so changing either re-shapes the row but never the stored millilitres.
 */
object Water {
    /** A typical drinking glass is eight fluid ounces, never a rounded 250 ml. */
    const val DEFAULT_CONTAINER_ML = 8.0 * Units.MILLILITRES_PER_FLUID_OUNCE

    /** What the HOLD control on the water header announces to accessibility services. */
    const val CUSTOM_HOLD_DESCRIPTION = "Hold for custom water amount"

    /** The row beyond twelve glyphs is unreadable at arm's length; the excess becomes a count. */
    const val MAX_GLYPHS = 12

    /** A 16 fl oz bottle, stored canonically in millilitres. */
    val BOTTLE_ML: Double = 16.0 * Units.MILLILITRES_PER_FLUID_OUNCE

    fun scale(
        totalMl: Double,
        goalMl: Double,
        containerMl: Double,
    ): WaterScale {
        val container = usableContainer(containerMl)
        val total = if (totalMl.isFinite()) totalMl.coerceAtLeast(0.0) else 0.0
        val goal = if (goalMl.isFinite()) goalMl else 0.0
        val count = if (goal <= 0.0) {
            0
        } else {
            ceil(goal / container).toInt().coerceIn(1, MAX_GLYPHS)
        }
        val blocks = List(count) { index ->
            WaterBlock(((total - index * container) / container).coerceIn(0.0, 1.0).toFloat())
        }
        val loggedContainers = ceil(total / container).toInt()
        return WaterScale(
            totalMl = total,
            goalMl = goal,
            containerMl = container,
            blocks = blocks,
            overflow = (loggedContainers - count).coerceAtLeast(0),
        )
    }

    /** One wheel step: [direction] is +1 for a fuller glass, -1 for a smaller total. */
    fun step(totalMl: Double, containerMl: Double, direction: Int): Double {
        val container = usableContainer(containerMl)
        val total = if (totalMl.isFinite()) totalMl.coerceAtLeast(0.0) else 0.0
        return (total + direction * container).coerceAtLeast(0.0)
    }

    /** Selecting the glyph at [index] (zero-based) sets the total to that many containers. */
    fun jump(containerMl: Double, index: Int): Double =
        usableContainer(containerMl) * (index.coerceAtLeast(0) + 1)

    /** What selecting [index] (zero-based) would set, e.g. "Glass 4, set to 32 fluid ounces". */
    fun glyphDescription(index: Int, containerMl: Double, system: Units.UnitSystem): String {
        val position = index.coerceAtLeast(0) + 1
        val amount = usableContainer(containerMl) * position
        return "Glass $position, set to ${Units.spokenWaterAmount(amount, system)}"
    }

    /** The settings label for the stored container size. */
    fun containerLabel(containerMl: Double): String = when {
        abs(containerMl - DEFAULT_CONTAINER_ML) <= 0.5 -> "GLASS 8 FL OZ"
        abs(containerMl - BOTTLE_ML) <= 0.5 -> "BOTTLE 16 FL OZ"
        else -> "CUSTOM ${containerMl.roundToLong()} ML"
    }

    private fun usableContainer(containerMl: Double): Double =
        if (containerMl.isFinite() && containerMl > 0.0) containerMl else DEFAULT_CONTAINER_ML
}
