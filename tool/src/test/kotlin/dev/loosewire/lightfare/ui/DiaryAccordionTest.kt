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
    fun theRowActionCannotToggleTheAccordion() {
        val open = setOf(Meals.LUNCH)

        val action = DiaryAccordion.hit(open, MealRowHit.Action(Meals.DINNER))
        assertEquals(open, action.openMeals)
        assertEquals(Meals.DINNER, action.actionMeal)

        val toggle = DiaryAccordion.hit(open, MealRowHit.Toggle(Meals.DINNER))
        assertEquals(setOf(Meals.LUNCH, Meals.DINNER), toggle.openMeals)
        assertNull(toggle.actionMeal)
    }

    @Test
    fun copyingYesterdayIsOfferedOnlyWhenThatMealHasItems() {
        assertEquals(false, DiaryAccordion.copyOffered(previousItems = 0))
        assertEquals(true, DiaryAccordion.copyOffered(previousItems = 1))
        assertEquals(true, DiaryAccordion.copyOffered(previousItems = 4))
    }

    @Test
    fun anEmptyMealReadsEmptyOrSkippedNeverBlank() {
        assertEquals("EMPTY", DiaryAccordion.emptyLabel(count = 0, skipped = false))
        assertEquals("SKIPPED", DiaryAccordion.emptyLabel(count = 0, skipped = true))
        assertNull(DiaryAccordion.emptyLabel(count = 3, skipped = true))
    }

    @Test
    fun theDisclosureNamesTheMealItsStateAndWhatItDoes() {
        assertEquals(
            "Lunch, collapsed, expand",
            DiaryAccordion.disclosureLabel(Meals.LUNCH, open = false),
        )
        assertEquals(
            "Lunch, expanded, collapse",
            DiaryAccordion.disclosureLabel(Meals.LUNCH, open = true),
        )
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
    fun everyDayUpToTodayCanBeAddedToButTheFutureCannot() {
        assertEquals(true, DiaryAccordion.addAllowed("2026-12-10", today = "2026-12-10"))
        assertEquals(true, DiaryAccordion.addAllowed("2026-12-09", today = "2026-12-10"))
        assertEquals(false, DiaryAccordion.addAllowed("2026-12-11", today = "2026-12-10"))
    }
}
