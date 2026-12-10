package dev.loosewire.lightfare.domain

/**
 * The 18 nutrients stored per 100 g, plus net carbohydrate which is always derived.
 * Every field is nullable: a food that does not report a nutrient has no value, never zero.
 */
data class NutrientAmounts(
    val energyKcal: Double? = null,
    val proteinG: Double? = null,
    val fatG: Double? = null,
    val saturatedFatG: Double? = null,
    val carbohydrateG: Double? = null,
    val fibreG: Double? = null,
    val sugarsG: Double? = null,
    val sodiumMg: Double? = null,
    val potassiumMg: Double? = null,
    val calciumMg: Double? = null,
    val ironMg: Double? = null,
    val magnesiumMg: Double? = null,
    val zincMg: Double? = null,
    val vitaminAMcg: Double? = null,
    val vitaminCMg: Double? = null,
    val vitaminDMcg: Double? = null,
    val vitaminB12Mcg: Double? = null,
    val folateMcg: Double? = null,
) {
    val netCarbsG: Double?
        get() = NetCarbs.netCarbohydrateG(carbohydrateG, fibreG)

    /** Scale a per-100 g vector to [grams] of food. */
    fun forGrams(grams: Double): NutrientAmounts {
        val factor = grams / 100.0
        return scaledBy(factor)
    }

    /** Rescale a vector already measured in grams, e.g. when an entry's portion changes. */
    fun scaledBy(factor: Double): NutrientAmounts = NutrientAmounts(
        energyKcal = energyKcal?.times(factor),
        proteinG = proteinG?.times(factor),
        fatG = fatG?.times(factor),
        saturatedFatG = saturatedFatG?.times(factor),
        carbohydrateG = carbohydrateG?.times(factor),
        fibreG = fibreG?.times(factor),
        sugarsG = sugarsG?.times(factor),
        sodiumMg = sodiumMg?.times(factor),
        potassiumMg = potassiumMg?.times(factor),
        calciumMg = calciumMg?.times(factor),
        ironMg = ironMg?.times(factor),
        magnesiumMg = magnesiumMg?.times(factor),
        zincMg = zincMg?.times(factor),
        vitaminAMcg = vitaminAMcg?.times(factor),
        vitaminCMg = vitaminCMg?.times(factor),
        vitaminDMcg = vitaminDMcg?.times(factor),
        vitaminB12Mcg = vitaminB12Mcg?.times(factor),
        folateMcg = folateMcg?.times(factor),
    )

    operator fun plus(other: NutrientAmounts): NutrientAmounts = NutrientAmounts(
        energyKcal = sumNullable(energyKcal, other.energyKcal),
        proteinG = sumNullable(proteinG, other.proteinG),
        fatG = sumNullable(fatG, other.fatG),
        saturatedFatG = sumNullable(saturatedFatG, other.saturatedFatG),
        carbohydrateG = sumNullable(carbohydrateG, other.carbohydrateG),
        fibreG = sumNullable(fibreG, other.fibreG),
        sugarsG = sumNullable(sugarsG, other.sugarsG),
        sodiumMg = sumNullable(sodiumMg, other.sodiumMg),
        potassiumMg = sumNullable(potassiumMg, other.potassiumMg),
        calciumMg = sumNullable(calciumMg, other.calciumMg),
        ironMg = sumNullable(ironMg, other.ironMg),
        magnesiumMg = sumNullable(magnesiumMg, other.magnesiumMg),
        zincMg = sumNullable(zincMg, other.zincMg),
        vitaminAMcg = sumNullable(vitaminAMcg, other.vitaminAMcg),
        vitaminCMg = sumNullable(vitaminCMg, other.vitaminCMg),
        vitaminDMcg = sumNullable(vitaminDMcg, other.vitaminDMcg),
        vitaminB12Mcg = sumNullable(vitaminB12Mcg, other.vitaminB12Mcg),
        folateMcg = sumNullable(folateMcg, other.folateMcg),
    )

    private fun sumNullable(left: Double?, right: Double?): Double? = when {
        left == null -> right
        right == null -> left
        else -> left + right
    }
}

enum class Nutrient {
    ENERGY,
    PROTEIN,
    FAT,
    SATURATED_FAT,
    CARBOHYDRATE,
    FIBRE,
    SUGARS,
    NET_CARBS,
    SODIUM,
    POTASSIUM,
    CALCIUM,
    IRON,
    MAGNESIUM,
    ZINC,
    VITAMIN_A,
    VITAMIN_C,
    VITAMIN_D,
    VITAMIN_B12,
    FOLATE,
}

data class NutrientDefinition(
    val nutrient: Nutrient,
    val label: String,
    val unit: String,
    val dailyValue: Double?,
    val fractionDigits: Int,
)

data class NutrientStatus(
    val definition: NutrientDefinition,
    val amount: Double?,
    val percentOfDailyValue: Double?,
)

/**
 * Nutrient codes, labels, units and the single embedded %DV table. The daily values are FDA
 * Daily Values for adults and children four years and older.
 */
object Nutrients {
    // Stable codes shared with the shipped foods.db.
    const val CODE_ENERGY = "energy_kcal"
    const val CODE_PROTEIN = "protein_g"
    const val CODE_FAT = "fat_g"
    const val CODE_SATURATED_FAT = "saturated_fat_g"
    const val CODE_CARBOHYDRATE = "carbohydrate_g"
    const val CODE_FIBRE = "fibre_g"
    const val CODE_SUGARS = "sugars_g"
    const val CODE_SODIUM = "sodium_mg"
    const val CODE_POTASSIUM = "potassium_mg"
    const val CODE_CALCIUM = "calcium_mg"
    const val CODE_IRON = "iron_mg"
    const val CODE_MAGNESIUM = "magnesium_mg"
    const val CODE_ZINC = "zinc_mg"
    const val CODE_VITAMIN_A = "vitamin_a_mcg"
    const val CODE_VITAMIN_C = "vitamin_c_mg"
    const val CODE_VITAMIN_D = "vitamin_d_mcg"
    const val CODE_VITAMIN_B12 = "vitamin_b12_mcg"
    const val CODE_FOLATE = "folate_mcg"

    val definitions: List<NutrientDefinition> = listOf(
        NutrientDefinition(Nutrient.ENERGY, "Calories", "kcal", 2000.0, 0),
        NutrientDefinition(Nutrient.PROTEIN, "Protein", "g", 50.0, 0),
        NutrientDefinition(Nutrient.FAT, "Fat", "g", 78.0, 0),
        NutrientDefinition(Nutrient.SATURATED_FAT, "Saturated fat", "g", 20.0, 0),
        NutrientDefinition(Nutrient.CARBOHYDRATE, "Carbohydrate", "g", 275.0, 0),
        NutrientDefinition(Nutrient.FIBRE, "Fibre", "g", 28.0, 0),
        NutrientDefinition(Nutrient.SUGARS, "Sugars", "g", 50.0, 0),
        NutrientDefinition(Nutrient.NET_CARBS, "Net carbs", "g", null, 0),
        NutrientDefinition(Nutrient.SODIUM, "Sodium", "mg", 2300.0, 0),
        NutrientDefinition(Nutrient.POTASSIUM, "Potassium", "mg", 4700.0, 0),
        NutrientDefinition(Nutrient.CALCIUM, "Calcium", "mg", 1300.0, 0),
        NutrientDefinition(Nutrient.IRON, "Iron", "mg", 18.0, 1),
        NutrientDefinition(Nutrient.MAGNESIUM, "Magnesium", "mg", 420.0, 0),
        NutrientDefinition(Nutrient.ZINC, "Zinc", "mg", 11.0, 0),
        NutrientDefinition(Nutrient.VITAMIN_A, "Vitamin A", "µg", 900.0, 1),
        NutrientDefinition(Nutrient.VITAMIN_C, "Vitamin C", "mg", 90.0, 0),
        NutrientDefinition(Nutrient.VITAMIN_D, "Vitamin D", "µg", 20.0, 1),
        NutrientDefinition(Nutrient.VITAMIN_B12, "Vitamin B12", "µg", 2.4, 1),
        NutrientDefinition(Nutrient.FOLATE, "Folate", "µg", 400.0, 0),
    )

    private val byNutrient: Map<Nutrient, NutrientDefinition> = definitions.associateBy { it.nutrient }

    /** Twelve micros: everything except energy, the four macros, saturated fat and sugars. */
    val microDefinitions: List<NutrientDefinition> = definitions.filter { it.nutrient in setOf(
        Nutrient.FIBRE,
        Nutrient.SODIUM,
        Nutrient.POTASSIUM,
        Nutrient.CALCIUM,
        Nutrient.IRON,
        Nutrient.MAGNESIUM,
        Nutrient.ZINC,
        Nutrient.VITAMIN_A,
        Nutrient.VITAMIN_C,
        Nutrient.VITAMIN_D,
        Nutrient.VITAMIN_B12,
        Nutrient.FOLATE,
    ) }

    fun definition(nutrient: Nutrient): NutrientDefinition = byNutrient.getValue(nutrient)

    fun amount(amounts: NutrientAmounts, nutrient: Nutrient): Double? = when (nutrient) {
        Nutrient.ENERGY -> amounts.energyKcal
        Nutrient.PROTEIN -> amounts.proteinG
        Nutrient.FAT -> amounts.fatG
        Nutrient.SATURATED_FAT -> amounts.saturatedFatG
        Nutrient.CARBOHYDRATE -> amounts.carbohydrateG
        Nutrient.FIBRE -> amounts.fibreG
        Nutrient.SUGARS -> amounts.sugarsG
        Nutrient.NET_CARBS -> amounts.netCarbsG
        Nutrient.SODIUM -> amounts.sodiumMg
        Nutrient.POTASSIUM -> amounts.potassiumMg
        Nutrient.CALCIUM -> amounts.calciumMg
        Nutrient.IRON -> amounts.ironMg
        Nutrient.MAGNESIUM -> amounts.magnesiumMg
        Nutrient.ZINC -> amounts.zincMg
        Nutrient.VITAMIN_A -> amounts.vitaminAMcg
        Nutrient.VITAMIN_C -> amounts.vitaminCMg
        Nutrient.VITAMIN_D -> amounts.vitaminDMcg
        Nutrient.VITAMIN_B12 -> amounts.vitaminB12Mcg
        Nutrient.FOLATE -> amounts.folateMcg
    }

    fun status(amounts: NutrientAmounts, nutrient: Nutrient): NutrientStatus {
        val definition = definition(nutrient)
        val value = amount(amounts, nutrient)
        val percent = if (value != null && definition.dailyValue != null) {
            value / definition.dailyValue * 100.0
        } else {
            null
        }
        return NutrientStatus(definition, value, percent)
    }

    /** Known percentages first, highest first; unknown values sort last. */
    fun rankedMicros(amounts: NutrientAmounts): List<NutrientStatus> =
        microDefinitions
            .map { status(amounts, it.nutrient) }
            .sortedWith(
                compareByDescending<NutrientStatus> { it.percentOfDailyValue != null }
                    .thenByDescending { it.percentOfDailyValue ?: 0.0 },
            )

    fun trackedMicroCount(amounts: NutrientAmounts): Int =
        microDefinitions.count { amount(amounts, it.nutrient) != null }

    /** A value that is missing is "unknown" in the UI, never 0%. */
    fun formatAmount(status: NutrientStatus): String {
        val value = status.amount ?: return "unknown"
        val definition = status.definition
        return when (definition.fractionDigits) {
            0 -> Units.formatKcal(value)
            else -> Units.formatMicrograms(value)
        }
    }
}
