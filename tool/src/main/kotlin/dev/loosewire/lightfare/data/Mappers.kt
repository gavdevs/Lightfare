package dev.loosewire.lightfare.data

import dev.loosewire.lightfare.domain.NutrientAmounts
import dev.loosewire.lightfare.domain.Nutrients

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
