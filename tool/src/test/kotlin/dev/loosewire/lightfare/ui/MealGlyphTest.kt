package dev.loosewire.lightfare.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class MealGlyphTest {
    @Test
    fun eachMealGetsItsOwnMark() {
        assertEquals(Glyph.BREAKFAST, mealGlyph(Meals.BREAKFAST))
        assertEquals(Glyph.LUNCH, mealGlyph(Meals.LUNCH))
        assertEquals(Glyph.DINNER, mealGlyph(Meals.DINNER))
        assertEquals(Glyph.SNACKS, mealGlyph(Meals.SNACKS))
    }

    @Test
    fun noTwoMealsShareAMark() {
        val marks = Meals.ALL.map(::mealGlyph)
        assertEquals(Meals.ALL.size, marks.toSet().size)
    }
}
