package dev.loosewire.lightfare.data

import dev.loosewire.lightfare.data.remote.RemoteFood
import dev.loosewire.lightfare.domain.NutrientAmounts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The cache row is the only copy of a remote food, so the JSON round trip must keep nulls null. */
class RemoteFoodCacheTest {
    @Test
    fun aCachedFoodKeepsItsNutrientsServingsAndGaps() {
        val food = RemoteFood(
            id = "42",
            name = "Peanut Butter",
            brand = "Skippy",
            per100g = NutrientAmounts(
                energyKcal = 588.0,
                proteinG = 25.0,
                fatG = 50.0,
                carbohydrateG = 25.0,
                fibreG = 6.0,
                sodiumMg = 300.0,
            ),
            servings = listOf(
                FoodServing("1 serving", 32.0),
                FoodServing("100 g", 100.0),
            ),
        )

        val restored = food.toEntity(fetchedAt = 123L).toRemoteFood()!!

        assertEquals("42", restored.id)
        assertEquals("Peanut Butter", restored.name)
        assertEquals("Skippy", restored.brand)
        assertEquals(588.0, restored.per100g.energyKcal!!, 1e-9)
        assertEquals(19.0, restored.per100g.netCarbsG!!, 1e-9)
        assertNull(restored.per100g.vitaminDMcg)
        assertNull(restored.per100g.zincMg)
        assertEquals(listOf(FoodServing("1 serving", 32.0), FoodServing("100 g", 100.0)), restored.servings)
    }

    @Test
    fun aCorruptRowIsACacheMissNotACrash() {
        val entity = RemoteFoodEntity(
            foodId = "42",
            name = "Broken",
            brand = null,
            nutrientsJson = "not json",
            servingsJson = "[]",
            fetchedAt = 1L,
        )

        assertNull(entity.toRemoteFood())
    }
}
