package dev.loosewire.lightfare.data

import dev.loosewire.lightfare.domain.AdoptedRow
import dev.loosewire.lightfare.domain.NutrientAmounts
import dev.loosewire.lightfare.domain.Nutrients
import dev.loosewire.lightfare.domain.ServerEntry
import dev.loosewire.lightfare.domain.toNutrientAmounts
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Maps the 18 stable nutrient codes shipped in foods.db onto the domain vector. */
fun nutrientAmounts(codeToAmount: Map<String, Double>): NutrientAmounts = NutrientAmounts(
    energyKcal = codeToAmount[Nutrients.CODE_ENERGY],
    proteinG = codeToAmount[Nutrients.CODE_PROTEIN],
    fatG = codeToAmount[Nutrients.CODE_FAT],
    saturatedFatG = codeToAmount[Nutrients.CODE_SATURATED_FAT],
    carbohydrateG = codeToAmount[Nutrients.CODE_CARBOHYDRATE],
    fibreG = codeToAmount[Nutrients.CODE_FIBRE],
    sugarsG = codeToAmount[Nutrients.CODE_SUGARS],
    sodiumMg = codeToAmount[Nutrients.CODE_SODIUM],
    potassiumMg = codeToAmount[Nutrients.CODE_POTASSIUM],
    calciumMg = codeToAmount[Nutrients.CODE_CALCIUM],
    ironMg = codeToAmount[Nutrients.CODE_IRON],
    magnesiumMg = codeToAmount[Nutrients.CODE_MAGNESIUM],
    zincMg = codeToAmount[Nutrients.CODE_ZINC],
    vitaminAMcg = codeToAmount[Nutrients.CODE_VITAMIN_A],
    vitaminCMg = codeToAmount[Nutrients.CODE_VITAMIN_C],
    vitaminDMcg = codeToAmount[Nutrients.CODE_VITAMIN_D],
    vitaminB12Mcg = codeToAmount[Nutrients.CODE_VITAMIN_B12],
    folateMcg = codeToAmount[Nutrients.CODE_FOLATE],
)

fun EntryEntity.amounts(): NutrientAmounts = NutrientAmounts(
    energyKcal = energyKcal,
    proteinG = proteinG,
    fatG = fatG,
    saturatedFatG = saturatedFatG,
    carbohydrateG = carbohydrateG,
    fibreG = fibreG,
    sugarsG = sugarsG,
    sodiumMg = sodiumMg,
    potassiumMg = potassiumMg,
    calciumMg = calciumMg,
    ironMg = ironMg,
    magnesiumMg = magnesiumMg,
    zincMg = zincMg,
    vitaminAMcg = vitaminAMcg,
    vitaminCMg = vitaminCMg,
    vitaminDMcg = vitaminDMcg,
    vitaminB12Mcg = vitaminB12Mcg,
    folateMcg = folateMcg,
)

fun EntryEntity.withAmounts(amounts: NutrientAmounts): EntryEntity = copy(
    energyKcal = amounts.energyKcal,
    proteinG = amounts.proteinG,
    fatG = amounts.fatG,
    saturatedFatG = amounts.saturatedFatG,
    carbohydrateG = amounts.carbohydrateG,
    fibreG = amounts.fibreG,
    sugarsG = amounts.sugarsG,
    sodiumMg = amounts.sodiumMg,
    potassiumMg = amounts.potassiumMg,
    calciumMg = amounts.calciumMg,
    ironMg = amounts.ironMg,
    magnesiumMg = amounts.magnesiumMg,
    zincMg = amounts.zincMg,
    vitaminAMcg = amounts.vitaminAMcg,
    vitaminCMg = amounts.vitaminCMg,
    vitaminDMcg = amounts.vitaminDMcg,
    vitaminB12Mcg = amounts.vitaminB12Mcg,
    folateMcg = amounts.folateMcg,
)

fun CustomFoodEntity.amountsPer100g(): NutrientAmounts = NutrientAmounts(
    energyKcal = energyKcal,
    proteinG = proteinG,
    fatG = fatG,
    saturatedFatG = saturatedFatG,
    carbohydrateG = carbohydrateG,
    fibreG = fibreG,
    sugarsG = sugarsG,
    sodiumMg = sodiumMg,
    potassiumMg = potassiumMg,
    calciumMg = calciumMg,
    ironMg = ironMg,
    magnesiumMg = magnesiumMg,
    zincMg = zincMg,
    vitaminAMcg = vitaminAMcg,
    vitaminCMg = vitaminCMg,
    vitaminDMcg = vitaminDMcg,
    vitaminB12Mcg = vitaminB12Mcg,
    folateMcg = folateMcg,
)

// ---- the adopted row's stored vector ----

private val VECTOR_JSON = Json { ignoreUnknownKeys = true }

/** The 18 nutrients as the same JSON a cached remote food keeps: nulls stay null. */
internal fun encodeVector(vector: NutrientAmounts): String =
    VECTOR_JSON.encodeToString(NutrientBackup.serializer(), vector.toBackup())

/** A stored vector, or null when the row has none or the column cannot be read. */
internal fun decodeVector(json: String?): NutrientAmounts? =
    json?.let { stored ->
        runCatching { VECTOR_JSON.decodeFromString(NutrientBackup.serializer(), stored) }
            .getOrNull()
            ?.toAmounts()
    }

/** The row's per-100 g vector: stored for an adopted row, derived for one that predates v12. */
fun EntryEntity.per100g(): NutrientAmounts? =
    decodeVector(per100gJson)
        ?: AdoptedRow.vector(amounts(), grams)?.takeUnless { it == NutrientAmounts() }

/** The vector a server row carries: `totals / grams * 100` once, null when it reports no totals. */
internal fun ServerEntry.vectorJson(): String? =
    totals?.let { AdoptedRow.vector(it.toNutrientAmounts(), grams) }?.let(::encodeVector)
