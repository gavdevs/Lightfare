package dev.loosewire.lightfare.data

import dev.loosewire.lightfare.data.remote.RemoteFood
import dev.loosewire.lightfare.domain.FoodSource
import dev.loosewire.lightfare.domain.NutrientAmounts
import kotlin.test.Test
import kotlin.test.assertEquals

class FoodChoiceTest {
    private fun remote(name: String, brand: String?) = RemoteFood(
        id = "1",
        name = name,
        brand = brand,
        per100g = NutrientAmounts(),
        servings = listOf(FoodServing("1 serving", 32.0)),
    )

    @Test
    fun aGenericFoodHasNoBrandRatherThanTheProviderName() {
        val choice = remote("Strawberries, raw", null).toChoice()

        assertEquals("", choice.category)
        assertEquals(FoodSource.FAT_SECRET, choice.source)
    }

    @Test
    fun aBrandedFoodKeepsItsBrand() {
        val choice = remote("Peanut Butter", "Skippy").toChoice()

        assertEquals("Skippy", choice.category)
    }

    @Test
    fun aFoodWithNoServingsFallsBackToAHundredGramServing() {
        val choice = remote("Peanut Butter", "Skippy").copy(servings = emptyList()).toChoice()

        assertEquals(100.0, choice.servingGrams, 1e-9)
        assertEquals("100 g", choice.servingLabel)
    }
}
