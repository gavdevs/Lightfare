package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class LegacyServingTest {
    @Test
    fun legacyServingRowRecoversItsFoodsServingSize() {
        val serving = LegacyServing.servingGrams(
            unit = Units.ServingUnit.SERVING.label,
            quantity = 1.0,
            grams = 243.0,
        )
        assertEquals(243.0, serving, 1e-9)
        // The edit stepper now agrees with the stored grams instead of shrinking the portion.
        assertEquals(
            303.75,
            ServingEdit.gramsFor(1.25, Units.ServingUnit.SERVING, serving),
            1e-9,
        )
    }

    @Test
    fun multipleServingsDeriveTheSingleServingSize() {
        assertEquals(
            121.5,
            LegacyServing.servingGrams(
                unit = Units.ServingUnit.SERVING.label,
                quantity = 2.0,
                grams = 243.0,
            ),
            1e-9,
        )
    }

    @Test
    fun nonServingAndUnusableQuantitiesKeepTheFallback() {
        assertEquals(
            LegacyServing.DEFAULT_GRAMS,
            LegacyServing.servingGrams(Units.ServingUnit.GRAM.label, 243.0, 243.0),
            0.0,
        )
        assertEquals(
            LegacyServing.DEFAULT_GRAMS,
            LegacyServing.servingGrams(Units.ServingUnit.OUNCE.label, 1.0, 28.35),
            0.0,
        )
        assertEquals(
            LegacyServing.DEFAULT_GRAMS,
            LegacyServing.servingGrams(Units.ServingUnit.SERVING.label, 0.0, 243.0),
            0.0,
        )
    }
}
