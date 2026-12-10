package dev.loosewire.lightfare.data

import androidx.sqlite.db.SimpleSQLiteQuery
import dev.loosewire.lightfare.domain.NutrientAmounts

/** One searchable food: shipped USDA data or a locally created custom food. */
data class FoodChoice(
    val foodId: Long?,
    val name: String,
    val category: String,
    val servingGrams: Double,
    val servingLabel: String,
    val per100g: NutrientAmounts,
)

class FoodRepository(
    private val foods: FoodDao,
    private val customFoods: CustomFoodDao,
) {
    /** A barcode or a link stores only the shipped food id, so edits can reload the full food. */
    suspend fun byId(foodId: Long): FoodChoice? {
        val food = foods.food(foodId) ?: return null
        val per100g = nutrientAmounts(
            foods.nutrients(foodId).associate { it.code to it.amountPer100g },
        )
        return FoodChoice(
            foodId = food.id,
            name = food.name,
            category = food.category,
            servingGrams = food.servingGrams,
            servingLabel = food.servingLabel,
            per100g = per100g,
        )
    }

    suspend fun search(text: String, limit: Int = 40): List<FoodChoice> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()

        val custom = customFoods.search(trimmed).take(limit).map { food ->
            FoodChoice(
                foodId = null,
                name = food.name,
                category = "custom",
                servingGrams = food.servingGrams,
                servingLabel = food.servingLabel,
                per100g = food.amountsPer100g(),
            )
        }

        val match = ftsMatch(trimmed)
        if (match == null) return custom

        val matched = foods.search(
            SimpleSQLiteQuery(
                "SELECT f.id, f.name, f.brand, f.category, f.serving_grams, f.serving_label " +
                    "FROM foods AS f JOIN foods_fts ON foods_fts.docid = f.id " +
                    "WHERE foods_fts MATCH ? ORDER BY f.name LIMIT ?",
                arrayOf<Any?>(match, limit - custom.size),
            ),
        )
        if (matched.isEmpty()) return custom

        val perFood = foods.nutrientsFor(matched.map { it.id })
            .groupBy { it.foodId }
            .mapValues { (_, rows) -> nutrientAmounts(rows.associate { it.code to it.amountPer100g }) }

        return custom + matched.map { food ->
            FoodChoice(
                foodId = food.id,
                name = food.name,
                category = food.category,
                servingGrams = food.servingGrams,
                servingLabel = food.servingLabel,
                per100g = perFood[food.id] ?: NutrientAmounts(),
            )
        }
    }

    /** FTS4 prefix search over whole words; user punctuation never reaches MATCH. */
    private fun ftsMatch(text: String): String? {
        val tokens = text.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.isNotEmpty() }
            .take(8)
        if (tokens.isEmpty()) return null
        return tokens.joinToString(" ") { "\"$it\"*" }
    }
}
