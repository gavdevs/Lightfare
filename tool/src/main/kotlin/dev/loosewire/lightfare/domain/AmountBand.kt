package dev.loosewire.lightfare.domain

/**
 * The amount band's geometry, in grid units. The panel's content width is 25 units (27 less the
 * one-unit gutter on each side), and the control spends two of those units on each mark, leaving
 * the band between them as the one typing target. Pure arithmetic only, so the layout can be
 * checked without a device.
 */
data class Span(val startUnits: Float, val endUnits: Float) {
    val widthUnits: Float
        get() = endUnits - startUnits
}

/** Which drawn mark: one bar for minus, the same bar twice for plus. */
enum class Mark(private val bars: Int) {
    MINUS(1),
    PLUS(2);

    val barCount: Int
        get() = bars
}

object AmountBand {
    /** The panel's content width: 27 grid units less [1, 1] gutters. */
    const val CONTENT_UNITS = 25f

    /** Each mark's box, and therefore its touch target, per side. */
    const val MARK_UNITS = 2f

    /** The length of the one bar both marks are drawn from. */
    const val BAR_UNITS = 1f

    /** The one stroke, the same weight as the app's other local glyphs. */
    const val STROKE_DP = 1f

    /** The least clear space a centred number keeps from either mark. */
    const val CLEARANCE_UNITS = 1f

    /** Minus box, typing band, plus box: contiguous, with the band carrying the remaining width. */
    fun spans(widthUnits: Float = CONTENT_UNITS): Triple<Span, Span, Span> = Triple(
        Span(startUnits = 0f, endUnits = MARK_UNITS),
        Span(startUnits = MARK_UNITS, endUnits = widthUnits - MARK_UNITS),
        Span(startUnits = widthUnits - MARK_UNITS, endUnits = widthUnits),
    )

    /**
     * Whether [xUnits] lands in the typing band. The band's edges are inclusive: its end is the
     * plus box's first line, so the boundary belongs to the control the finger is already on.
     */
    fun inBand(xUnits: Float, widthUnits: Float = CONTENT_UNITS): Boolean {
        val band = spans(widthUnits).second
        return xUnits >= band.startUnits && xUnits <= band.endUnits
    }

    /** The plus is not a second, larger mark: it is the minus bar drawn once more. */
    fun barsFor(mark: Mark): Int = mark.barCount

    /** Clear space either side of a centred number of [textWidthUnits]. */
    fun clearanceFor(textWidthUnits: Float, widthUnits: Float = CONTENT_UNITS): Float =
        (spans(widthUnits).second.widthUnits - textWidthUnits) / 2f
}
