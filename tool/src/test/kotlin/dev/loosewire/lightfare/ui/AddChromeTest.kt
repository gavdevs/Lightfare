package dev.loosewire.lightfare.ui

import dev.loosewire.lightfare.domain.Units
import kotlin.test.Test
import kotlin.test.assertEquals

class AddChromeTest {
    private val today = "2026-12-13"

    @Test
    fun theTitleNamesTheDayOnlyWhenItIsNotToday() {
        assertEquals(
            "ADD · FRI 11 · DINNER",
            AddChrome.title("2026-12-11", today, Meals.DINNER),
        )
        assertEquals(
            "ADD · DINNER",
            AddChrome.title(today, today, Meals.DINNER),
        )
    }

    @Test
    fun theMeallessTitleNamesTheDayOnlyWhenItIsNotToday() {
        assertEquals("ADD TO · FRI 11", AddChrome.title("2026-12-11", today, null))
        assertEquals("ADD TO", AddChrome.title(today, today, null))
    }

    @Test
    fun theWeightValueReadsAsTheDaysValueOrAWordThatDoesNotClaimToday() {
        assertEquals(
            "283.1 LB",
            AddChrome.weightTrailing(
                128.4,
                Units.UnitSystem.IMPERIAL,
                "2026-12-11",
                today,
            ),
        )
        assertEquals(
            "128.4 KG",
            AddChrome.weightTrailing(128.4, Units.UnitSystem.METRIC, today, today),
        )
        assertEquals(
            "LOG TODAY",
            AddChrome.weightTrailing(null, Units.UnitSystem.METRIC, today, today),
        )
        assertEquals(
            "NOT LOGGED",
            AddChrome.weightTrailing(null, Units.UnitSystem.METRIC, "2026-12-11", today),
        )
    }
}
