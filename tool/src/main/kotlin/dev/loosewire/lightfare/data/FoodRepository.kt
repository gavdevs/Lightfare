package dev.loosewire.lightfare.data

import androidx.sqlite.db.SimpleSQLiteQuery
import dev.loosewire.lightfare.data.remote.RemoteFood
import dev.loosewire.lightfare.domain.FoodPortion
import dev.loosewire.lightfare.domain.FoodSource
import dev.loosewire.lightfare.domain.NutrientAmounts
import kotlinx.serialization.Serializable

/** One named serving; grams are canonical, the label is display text from the provider. */
@Serializable
data class FoodServing(
    val label: String,
    val grams: Double,
)

/**
 * One searchable food: shipped USDA data, a local custom food, or a cached Fat Secret food.
 * [category] is the USDA browse category or the brand; it is empty when the source has neither,
 * never the provider's own name.
 */
data class FoodChoice(
    val foodId: Long?,
    val name: String,
    val category: String,
    val servingGrams: Double,
    val servingLabel: String,
    val per100g: NutrientAmounts,
    /** Fat Secret's food id when this choice came from the remote cache. */
    val remoteId: String? = null,
    val servings: List<FoodServing> = emptyList(),
) {
    /** Provenance follows the food's own field, so a mixed result list credits each row. */
    val source: String
        get() = when {
            remoteId != null -> FoodSource.FAT_SECRET
            foodId == null -> FoodSource.CUSTOM
            else -> FoodSource.USDA
        }
}

fun RemoteFood.toChoice(): FoodChoice {
    val serving = servings.firstOrNull() ?: FoodServing("100 g", 100.0)
    return FoodChoice(
        foodId = null,
        name = name,
        category = brand?.takeIf { it.isNotBlank() }.orEmpty(),
        servingGrams = serving.grams,
        servingLabel = serving.label,
        per100g = per100g,
        remoteId = id,
        servings = servings,
    )
}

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
            servings = listOf(FoodServing(food.servingLabel, food.servingGrams)),
        )
    }

    /** Every USDA household measure for a bundled food, in source order. Empty when it has none. */
    suspend fun portions(foodId: Long): List<FoodPortion> =
        foods.portions(foodId).map { FoodPortion(label = it.label, grams = it.grams) }

    suspend fun search(text: String, limit: Int = 40): List<FoodChoice> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()

        val custom = customFoods.search(trimmed).take(limit).map { food ->
            FoodChoice(
                foodId = null,
                name = food.name,
                category = "",
                servingGrams = food.servingGrams,
                servingLabel = food.servingLabel,
                per100g = food.amountsPer100g(),
                servings = listOf(FoodServing(food.servingLabel, food.servingGrams)),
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
                servings = listOf(FoodServing(food.servingLabel, food.servingGrams)),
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
