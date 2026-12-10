package dev.loosewire.lightfare.ui

import dev.loosewire.lightfare.data.FoodChoice
import dev.loosewire.lightfare.domain.NutrientAmounts
import kotlin.test.Test
import kotlin.test.assertEquals

class RowDetailTest {
    private fun choice(
        foodId: Long? = null,
        remoteId: String? = null,
        category: String = "",
    ) = FoodChoice(
        foodId = foodId,
        name = "Food",
        category = category,
        servingGrams = 16.0,
        servingLabel = "1 serving",
        per100g = NutrientAmounts(),
        remoteId = remoteId,
    )

    @Test
    fun aGenericRemoteFoodNamesTheSourceOnce() {
        assertEquals(
            "FAT SECRET · 16 G",
            rowDetail(choice(remoteId = "3384")),
        )
    }

    @Test
    fun aBrandedRemoteFoodKeepsTheBrand() {
        assertEquals(
            "FAT SECRET · SKIPPY · 16 G",
            rowDetail(choice(remoteId = "3384", category = "Skippy")),
        )
    }

    @Test
    fun aBundledFoodKeepsItsCategory() {
        assertEquals(
            "USDA FOODDATA CENTRAL · SNACKS · 16 G",
            rowDetail(choice(foodId = 7, category = "Snacks")),
        )
    }

    @Test
    fun aCustomFoodShowsOnlyItsSource() {
        assertEquals(
            "CUSTOM FOOD · 16 G",
            rowDetail(choice(category = "")),
        )
    }
}
