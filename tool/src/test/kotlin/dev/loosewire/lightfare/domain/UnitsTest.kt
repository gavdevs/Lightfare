package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UnitsTest {
    @Test
    fun massFactorsAreExact() {
        assertEquals(28.349523125, Units.MassUnit.OUNCE.gramsPerUnit, 0.0)
        assertEquals(453.59237, Units.MassUnit.POUND.gramsPerUnit, 0.0)
        assertEquals(1000.0, Units.MassUnit.KILOGRAM.gramsPerUnit, 0.0)
        assertEquals(1.0, Units.MassUnit.GRAM.gramsPerUnit, 0.0)
    }

    @Test
    fun volumeFactorsAreExact() {
        assertEquals(29.5735295625, Units.VolumeUnit.FLUID_OUNCE.millilitresPerUnit, 0.0)
        assertEquals(236.5882365, Units.VolumeUnit.CUP.millilitresPerUnit, 0.0)
        assertEquals(1000.0, Units.VolumeUnit.LITRE.millilitresPerUnit, 0.0)
    }

    @Test
    fun servingUnitsConvertToGrams() {
        assertEquals(28.349523125, Units.gramsFor(1.0, Units.ServingUnit.OUNCE, 100.0), 1e-9)
        assertEquals(453.59237, Units.gramsFor(1.0, Units.ServingUnit.POUND, 100.0), 1e-9)
        assertEquals(29.5735295625, Units.gramsFor(1.0, Units.ServingUnit.FLUID_OUNCE, 100.0), 1e-9)
        assertEquals(236.5882365, Units.gramsFor(1.0, Units.ServingUnit.CUP, 100.0), 1e-9)
        assertEquals(304.0, Units.gramsFor(2.0, Units.ServingUnit.SERVING, 152.0), 1e-9)
        assertEquals(150.0, Units.gramsFor(1.5, Units.ServingUnit.GRAM, 100.0) * 100.0, 1e-9)
    }

    @Test
    fun conversionsRoundTrip() {
        val grams = Units.gramsFor(3.25, Units.ServingUnit.OUNCE, 100.0)
        assertEquals(3.25, Units.amountFor(grams, Units.ServingUnit.OUNCE, 100.0), 1e-12)
        val servingGrams = Units.gramsFor(2.0, Units.ServingUnit.SERVING, 37.5)
        assertEquals(2.0, Units.amountFor(servingGrams, Units.ServingUnit.SERVING, 37.5), 1e-12)
    }

    @Test
    fun displayRoundingHappensOnce() {
        assertEquals("1235", Units.formatKcal(1234.5))
        assertEquals("9.5", Units.formatGrams(9.5))
        assertEquals("10.0", Units.formatGrams(9.96))
        assertEquals("10", Units.formatGrams(10.4))
        assertEquals("0.3", Units.formatGrams(0.25))
        assertEquals("124", Units.formatMilligrams(123.6))
        assertEquals("1.3", Units.formatMicrograms(1.26))
    }

    @Test
    fun weightAndVolumeUseTheSelectedSystem() {
        assertEquals("75.0 kg", Units.formatWeight(75.0, Units.UnitSystem.METRIC))
        assertEquals("165.3 lb", Units.formatWeight(75.0, Units.UnitSystem.IMPERIAL))
        assertEquals("2.5 L", Units.formatVolume(2500.0, Units.UnitSystem.METRIC))
        assertEquals("84.5 fl oz", Units.formatVolume(2500.0, Units.UnitSystem.IMPERIAL))
        assertEquals(250.0, Units.waterGlassMillilitres(Units.UnitSystem.METRIC), 0.0)
        assertEquals(236.5882365, Units.waterGlassMillilitres(Units.UnitSystem.IMPERIAL), 1e-9)
        assertEquals("250 ml", Units.formatWaterQuickAdd(250.0, Units.UnitSystem.METRIC))
        assertEquals("8.0 fl oz", Units.formatWaterQuickAdd(236.5882365, Units.UnitSystem.IMPERIAL))
    }

    @Test
    fun servingUnitCyclesThroughAllUnits() {
        var unit = Units.ServingUnit.GRAM
        val seen = mutableListOf(unit)
        repeat(Units.ServingUnit.entries.size - 1) {
            unit = unit.next()
            seen += unit
        }
        assertEquals(Units.ServingUnit.entries.toSet(), seen.toSet())
        assertEquals(Units.ServingUnit.GRAM, unit.next())
    }

    @Test
    fun zeroServingGramFallsBackToZero() {
        assertEquals(0.0, Units.amountFor(100.0, Units.ServingUnit.SERVING, 0.0), 0.0)
        assertNull(null)
    }
}
