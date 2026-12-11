package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AmountBandTest {
    private val width = AmountBand.CONTENT_UNITS

    @Test
    fun spansFillTheWidthWithoutAGap() {
        val (minus, band, plus) = AmountBand.spans()
        assertEquals(0f, minus.startUnits, 0f)
        assertEquals(minus.endUnits, band.startUnits, 0f)
        assertEquals(band.endUnits, plus.startUnits, 0f)
        assertEquals(width, plus.endUnits, 0f)
    }

    @Test
    fun eachMarkKeepsItsTwoUnitTouchTarget() {
        val (minus, _, plus) = AmountBand.spans()
        assertEquals(AmountBand.MARK_UNITS, minus.widthUnits, 0f)
        assertEquals(AmountBand.MARK_UNITS, plus.widthUnits, 0f)
        assertEquals(2f, AmountBand.MARK_UNITS, 0f)
    }

    @Test
    fun theBandIsTheContentWidthLessBothMarks() {
        val (_, band, _) = AmountBand.spans()
        assertEquals(width - 2f * AmountBand.MARK_UNITS, band.widthUnits, 0f)
        assertEquals(21f, band.widthUnits, 0f)
    }

    @Test
    fun theWholeBandIsTheTypingTargetAndTheMarksAreNot() {
        val (minus, band, plus) = AmountBand.spans()
        assertTrue(AmountBand.inBand(band.startUnits))
        assertTrue(AmountBand.inBand(band.endUnits))
        var x = band.startUnits
        while (x <= band.endUnits) {
            assertTrue(AmountBand.inBand(x), "x=$x should be in the band")
            x += 0.5f
        }
        // A tap inside either mark box is a nudge, never an edit.
        assertFalse(AmountBand.inBand((minus.startUnits + minus.endUnits) / 2f))
        assertFalse(AmountBand.inBand((plus.startUnits + plus.endUnits) / 2f))
        assertFalse(AmountBand.inBand(0f))
        assertFalse(AmountBand.inBand(width))
    }

    @Test
    fun thePlusIsTheMinusBarDrawnTwice() {
        assertEquals(1, AmountBand.barsFor(Mark.MINUS))
        assertEquals(2, AmountBand.barsFor(Mark.PLUS))
        // One length and one stroke feed both marks, so neither can be drawn longer or heavier.
        assertEquals(1f, AmountBand.BAR_UNITS, 0f)
        assertEquals(1f, AmountBand.STROKE_DP, 0f)
        assertTrue(AmountBand.BAR_UNITS > 0f)
        assertTrue(AmountBand.STROKE_DP > 0f)
    }

    @Test
    fun aCentredNumberKeepsAtLeastOneUnitClearOfEachMark() {
        val (_, band, _) = AmountBand.spans()
        val widest = band.widthUnits - 2f * AmountBand.CLEARANCE_UNITS
        listOf(1f, 5f, 10f, widest).forEach { text ->
            assertTrue(
                AmountBand.clearanceFor(text) >= AmountBand.CLEARANCE_UNITS,
                "a $text-unit number should keep a full unit clear",
            )
        }
        assertEquals(AmountBand.CLEARANCE_UNITS, AmountBand.clearanceFor(widest), 1e-4f)
    }
}
