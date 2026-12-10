package dev.loosewire.lightfare.domain

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WeightEntryTest {
    @Test
    fun aTypedValueInTheUnitInForceIsAccepted() {
        assertEquals(
            WeightEntry.Parsed.Accepted(284.0),
            WeightEntry.parse("284", Units.UnitSystem.IMPERIAL),
        )
        assertEquals(
            WeightEntry.Parsed.Accepted(128.4),
            WeightEntry.parse(" 128.4 ", Units.UnitSystem.METRIC),
        )
    }

    @Test
    fun aMinusSignIsRefusedInWords() {
        assertEquals(
            WeightEntry.Parsed.Rejected("WEIGHT CANNOT BE NEGATIVE"),
            WeightEntry.parse("-5", Units.UnitSystem.IMPERIAL),
        )
    }

    @Test
    fun anImpossibleValueIsRefusedWithTheRange() {
        assertEquals(
            WeightEntry.Parsed.Rejected(WeightEntry.rangeMessage(Units.UnitSystem.IMPERIAL)),
            WeightEntry.parse("0", Units.UnitSystem.IMPERIAL),
        )
        assertEquals(
            WeightEntry.Parsed.Rejected(WeightEntry.rangeMessage(Units.UnitSystem.IMPERIAL)),
            WeightEntry.parse("900", Units.UnitSystem.IMPERIAL),
        )
        assertEquals(
            WeightEntry.Parsed.Rejected(WeightEntry.rangeMessage(Units.UnitSystem.METRIC)),
            WeightEntry.parse("10", Units.UnitSystem.METRIC),
        )
    }

    @Test
    fun notANumberSaysSo() {
        assertEquals(
            WeightEntry.Parsed.Rejected("ENTER A NUMBER"),
            WeightEntry.parse("heavy", Units.UnitSystem.METRIC),
        )
        assertEquals(
            WeightEntry.Parsed.Rejected("ENTER A NUMBER"),
            WeightEntry.parse("", Units.UnitSystem.METRIC),
        )
    }

    @Test
    fun theWheelClampsAtBothEnds() {
        val imperial = WeightEntry.range(Units.UnitSystem.IMPERIAL)
        assertEquals(imperial.start, WeightEntry.step(imperial.start, -1, Units.UnitSystem.IMPERIAL))
        assertEquals(
            imperial.endInclusive,
            WeightEntry.step(imperial.endInclusive, 1, Units.UnitSystem.IMPERIAL),
        )
        assertEquals(285.0, WeightEntry.step(284.0, 10, Units.UnitSystem.IMPERIAL))
    }

    @Test
    fun theStoredValueIsKilograms() {
        val kilograms = WeightEntry.kilograms(284.0, Units.UnitSystem.IMPERIAL)
        assertTrue(abs(kilograms - 128.82) < 0.001)
        assertEquals(128.4, WeightEntry.kilograms(128.4, Units.UnitSystem.METRIC))
    }
}
