package dev.loosewire.lightfare.data.remote

import dev.loosewire.lightfare.data.FoodServing
import dev.loosewire.lightfare.domain.NutrientAmounts
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/** One Fat Secret food, already rescaled to the app's per-100 g canonical model. */
data class RemoteFood(
    val id: String,
    val name: String,
    val brand: String?,
    val per100g: NutrientAmounts,
    val servings: List<FoodServing>,
)

const val GRAMS_PER_OUNCE = 28.3495

private const val MAX_SERVINGS = 20

/**
 * Tolerant readers for the Fat Secret payload. JSON drops the array wrapper around a single
 * element (`serving`, `food`), every nutrient arrives as a string, and a serving's values are per
 * serving, so they are rescaled by 100 / serving grams. Absent stays null, never zero.
 */
fun parseSearch(root: JsonElement): List<RemoteFood>? {
    val obj = root as? JsonObject ?: return null
    val foods = when {
        obj["foods_search"] is JsonObject ->
            (obj["foods_search"] as JsonObject).obj("results")?.foodList("food") ?: emptyList()
        obj["foods"] is JsonObject ->
            (obj["foods"] as JsonObject).foodList("food")
        else -> return null
    }
    return foods.mapNotNull(::parseFoodObject)
}

/** A `food.get` response: `{ "food": { … } }`, or the food object itself. */
fun parseFood(root: JsonElement): RemoteFood? {
    val obj = root as? JsonObject ?: return null
    return parseFoodObject(obj.obj("food") ?: obj)
}

private fun parseFoodObject(food: JsonObject): RemoteFood? {
    val id = food["food_id"].idOrNull() ?: return null
    val name = food["food_name"].textOrNull() ?: return null
    val servings = (food["servings"] as? JsonObject)?.foodList("serving")
        ?: return null
    val mapped = servings.take(MAX_SERVINGS).mapNotNull(::mapServing)
    val basis = mapped.firstOrNull() ?: return null
    return RemoteFood(
        id = id,
        name = name.take(200),
        brand = food["brand_name"].textOrNull()?.take(120),
        per100g = basis.nutrients,
        servings = mapped.map { it.serving },
    )
}

private data class MappedServing(
    val serving: FoodServing,
    val nutrients: NutrientAmounts,
)

private fun mapServing(serving: JsonObject): MappedServing? {
    val grams = gramBasis(serving) ?: return null
    val factor = 100.0 / grams
    fun scaled(key: String): Double? = serving[key].numberOrNull()?.times(factor)

    val label = serving["serving_description"].textOrNull()
        ?: serving["measurement_description"].textOrNull()
        ?: "${grams} g"
    return MappedServing(
        serving = FoodServing(label = label.take(64), grams = grams),
        nutrients = NutrientAmounts(
            energyKcal = scaled("calories"),
            proteinG = scaled("protein"),
            fatG = scaled("fat"),
            saturatedFatG = scaled("saturated_fat"),
            carbohydrateG = scaled("carbohydrate"),
            fibreG = scaled("fiber"),
            sugarsG = scaled("sugar"),
            sodiumMg = scaled("sodium"),
            potassiumMg = scaled("potassium"),
            calciumMg = scaled("calcium"),
            ironMg = scaled("iron"),
            magnesiumMg = scaled("magnesium"),
            zincMg = scaled("zinc"),
            vitaminAMcg = scaled("vitamin_a"),
            vitaminCMg = scaled("vitamin_c"),
            vitaminDMcg = scaled("vitamin_d"),
            vitaminB12Mcg = scaled("vitamin_b12"),
            folateMcg = scaled("folate"),
        ),
    )
}

/** The serving's mass in grams, or null when it carries no gram/ounce metric amount. */
private fun gramBasis(serving: JsonObject): Double? {
    val amount = serving["metric_serving_amount"].numberOrNull() ?: return null
    if (amount <= 0.0) return null
    return when (serving["metric_serving_unit"].textOrNull()?.lowercase()) {
        "g" -> amount
        "oz" -> amount * GRAMS_PER_OUNCE
        else -> null
    }
}

/** Barcodes are GTIN-13 upstream: UPC-A gains a leading zero, EAN-8 five. */
fun toGtin13(raw: String): String? {
    val digits = raw.filter(Char::isDigit)
    if (digits.length < 8 || digits.length > 14) return null
    return if (digits.length > 13) digits.takeLast(13) else digits.padStart(13, '0')
}

private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

private fun JsonObject.foodList(key: String): List<JsonObject> {
    val element = this[key] ?: return emptyList()
    return when (element) {
        is JsonArray -> element.filterIsInstance<JsonObject>()
        is JsonObject -> listOf(element)
        else -> emptyList()
    }
}

private fun JsonElement?.textOrNull(): String? = when (this) {
    is JsonPrimitive -> contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
    else -> null
}

private fun JsonElement?.idOrNull(): String? = when (this) {
    is JsonPrimitive -> contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
    else -> null
}

private fun JsonElement?.numberOrNull(): Double? = when (this) {
    is JsonPrimitive -> if (isString) contentOrNull?.trim()?.toDoubleOrNull() else doubleOrNull
    else -> null
}
