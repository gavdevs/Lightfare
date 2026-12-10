package dev.loosewire.lightfare.domain

/**
 * Rules for the food detail: the units its amount control cycles, how far one step moves, the
 * per-100 g table, and where an entry's numbers came from. Pure numeric rules; formatting lives
 * in the UI so the maths never depends on a locale.
 */
object EntryDetail {
    /** The fixed units every food offers; the food's own portions follow them in the dropdown. */
    val standardUnits: List<EntryUnit> = listOf(
        EntryUnit.Gram,
        EntryUnit.Ounce,
        EntryUnit.Serving,
    )

    /**
     * The detail's unit list: grams, ounces, the food's serving, then every USDA portion. A food
     * without portions therefore offers grams, ounces and servings only.
     */
    fun unitChoices(servingGrams: Double, portions: List<FoodPortion>): List<EntryUnit> = buildList {
        add(EntryUnit.Gram)
        add(EntryUnit.Ounce)
        if (servingGrams > 0.0) add(EntryUnit.Serving)
        portions.forEach { add(EntryUnit.Portion(it)) }
    }

    fun stepFor(unit: EntryUnit): Double = unit.step

    /**
     * The per-100 g vector behind an entry. Shipped foods reload their full table; an entry from a
     * custom food never stored one, so its own snapshot is scaled back up.
     */
    fun per100g(amounts: NutrientAmounts, grams: Double): NutrientAmounts =
        if (grams > 0.0) amounts.scaledBy(100.0 / grams) else NutrientAmounts()

    /** Every tracked nutrient in menu order: energy, macros, then net carbs and the micros. */
    fun table(per100g: NutrientAmounts): List<NutrientStatus> =
        Nutrients.definitions.map { Nutrients.status(per100g, it.nutrient) }

    const val BUNDLED_SOURCE = FoodSource.USDA
    const val CUSTOM_SOURCE = FoodSource.CUSTOM
    const val FAT_SECRET_SOURCE = FoodSource.FAT_SECRET

    /**
     * A remote id wins: the numbers came from Fat Secret even though the row is cached. An entry
     * with neither id was typed by hand; every other id is bundled catalogue data.
     */
    fun source(foodId: Long?, remoteFoodId: String? = null): String = when {
        remoteFoodId != null -> FAT_SECRET_SOURCE
        foodId == null -> CUSTOM_SOURCE
        else -> BUNDLED_SOURCE
    }
}
