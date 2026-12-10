package dev.loosewire.lightfare.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DiaryAccordionTest {
    @Test
    fun togglingOneMealLeavesTheOthersAlone() {
        var open = emptySet<String>()

        open = DiaryAccordion.toggle(open, Meals.LUNCH)
        assertEquals(setOf(Meals.LUNCH), open)

        open = DiaryAccordion.toggle(open, Meals.DINNER)
        assertEquals(setOf(Meals.LUNCH, Meals.DINNER), open)

        open = DiaryAccordion.toggle(open, Meals.LUNCH)
        assertEquals(setOf(Meals.DINNER), open)
    }

    @Test
    fun theAddControlCannotToggleTheAccordion() {
        val open = setOf(Meals.LUNCH)

        val add = DiaryAccordion.hit(open, MealRowHit.Add(Meals.DINNER))
        assertEquals(open, add.openMeals)
        assertEquals(true, add.opensAdd)

        val toggle = DiaryAccordion.hit(open, MealRowHit.Toggle(Meals.DINNER))
        assertEquals(setOf(Meals.LUNCH, Meals.DINNER), toggle.openMeals)
        assertEquals(false, toggle.opensAdd)
    }

    @Test
    fun anEmptyMealReadsEmptyOrSkippedNeverBlank() {
        assertEquals("EMPTY", DiaryAccordion.emptyLabel(count = 0, skipped = false))
        assertEquals("SKIPPED", DiaryAccordion.emptyLabel(count = 0, skipped = true))
        assertNull(DiaryAccordion.emptyLabel(count = 3, skipped = true))
    }

    @Test
    fun todaysKickerNamesTheCurrentMealWithoutOpeningIt() {
        assertEquals(
            "WED 9 · TODAY · LUNCH",
            DiaryAccordion.kicker("WED 9 · TODAY", showingToday = true, currentMeal = Meals.LUNCH),
        )
        assertEquals(
            "TUE 8",
            DiaryAccordion.kicker("TUE 8", showingToday = false, currentMeal = Meals.LUNCH),
        )
    }

    @Test
    fun addingIsTodayOnlyWhileAnyExistingEntryCanBeOpened() {
        assertEquals(true, DiaryAccordion.addAllowed("2026-12-10", today = "2026-12-10"))
        assertEquals(false, DiaryAccordion.addAllowed("2026-12-09", today = "2026-12-10"))
    }
}
