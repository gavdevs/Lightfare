package dev.loosewire.lightfare.data

import dev.loosewire.lightfare.domain.NutrientAmounts
import dev.loosewire.lightfare.domain.Water
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** One versioned JSON document: every user table, with nulls preserved for unknown nutrients. */
@Serializable
data class BackupDocument(
    val schema: Int = BackupCodec.SCHEMA,
    val exportedAt: Long,
    val days: List<DayBackup> = emptyList(),
    val entries: List<EntryBackup> = emptyList(),
    val customFoods: List<CustomFoodBackup> = emptyList(),
    val barcodes: List<BarcodeBackup> = emptyList(),
    val water: List<WaterBackup> = emptyList(),
    val fasts: List<FastBackup> = emptyList(),
    /** Absent in schema 1 and 2 backups; those import with no skipped meals. */
    val skips: List<MealSkipBackup> = emptyList(),
    val settings: SettingsBackup? = null,
)

@Serializable
data class DayBackup(
    val date: String,
    val createdAt: Long,
)

@Serializable
data class EntryBackup(
    val id: Long,
    val date: String,
    val meal: String,
    val foodId: Long? = null,
    /** Absent in backups written before Fat Secret search; those entries are bundled/custom. */
    val remoteFoodId: String? = null,
    val name: String,
    val grams: Double,
    val quantity: Double,
    val unit: String,
    val servingGrams: Double,
    val nutrients: NutrientBackup = NutrientBackup(),
    val createdAt: Long,
)

@Serializable
data class CustomFoodBackup(
    val id: Long,
    val name: String,
    val servingGrams: Double,
    val servingLabel: String,
    val nutrients: NutrientBackup = NutrientBackup(),
    val createdAt: Long,
)

@Serializable
data class BarcodeBackup(
    val barcode: String,
    val foodId: Long,
    val foodName: String,
)

/**
 * One water total per day. Schema 3 and earlier wrote a row per press under `createdAt`; those
 * decode with a zero [updatedAt] and are summed by [dailyWater] before import.
 */
@Serializable
data class WaterBackup(
    val date: String,
    val millilitres: Double,
    val updatedAt: Long = 0,
    /** Legacy per-press write time, kept only so an old backup still says when it was written. */
    val createdAt: Long = 0,
) {
    val writtenAt: Long get() = maxOf(updatedAt, createdAt)
}

/** Sums the legacy per-press rows of a day into the single total storage now keeps. */
fun List<WaterBackup>.dailyWater(): List<WaterBackup> =
    groupBy { it.date }
        .map { (date, rows) ->
            WaterBackup(
                date = date,
                millilitres = rows.sumOf { it.millilitres },
                updatedAt = rows.maxOf { it.writtenAt },
            )
        }
        .sortedBy { it.date }

@Serializable
data class FastBackup(
    val id: Long,
    val startMillis: Long,
    val endMillis: Long? = null,
    val presetHours: Int,
)

@Serializable
data class MealSkipBackup(
    val date: String,
    val meal: String,
    val createdAt: Long,
)

@Serializable
data class SettingsBackup(
    val unitSystem: String,
    val heightCm: Double,
    val weightKg: Double,
    val age: Int,
    val sex: String,
    val activity: String,
    val goalWeightKg: Double,
    val goalRateKgPerWeek: Double,
    val dietPreset: String,
    val waterGoalMl: Double,
    /** Absent in schema 1-3 backups; those import the glass-sized default. */
    val waterContainerMl: Double = Water.DEFAULT_CONTAINER_ML,
    val fastingPresetHours: Int,
    val defaultUnit: String,
    val updatedAt: Long,
    /** Absent in schema 1 backups; a fast from that era imports as off with no custom ceiling. */
    val fastingEnabled: Boolean = false,
    val netCarbCeilingG: Double? = null,
    /** Absent in schema 1-4 backups; those import with online search off. */
    val fatSecretEnabled: Boolean = false,
    /** Absent in backups made before the feature switch; those import with fasting on. */
    val fastingFeatureOn: Boolean = true,
)

@Serializable
data class NutrientBackup(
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
)

object BackupCodec {
    /**
     * 5 adds the online-search switch; 4 stores water as one total per day; 3 added skipped meals;
     * 2 added the fasting switch and the custom net-carb ceiling.
     */
    const val SCHEMA = 5
    private const val LEGACY_SCHEMA = 1

    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    fun encode(document: BackupDocument): String = json.encodeToString(document)

    fun decode(text: String): BackupDocument {
        val document = try {
            json.decodeFromString<BackupDocument>(text)
        } catch (exception: SerializationException) {
            throw IllegalArgumentException("Not a Lightfare backup", exception)
        } catch (exception: IllegalArgumentException) {
            throw IllegalArgumentException("Not a Lightfare backup", exception)
        }
        require(document.schema in LEGACY_SCHEMA..SCHEMA) {
            "Unsupported backup schema ${document.schema}"
        }
        return document
    }
}

/** Predicted additions, shown before the user confirms an import. */
data class ImportCounts(
    val entries: Int = 0,
    val days: Int = 0,
    val customFoods: Int = 0,
    val barcodes: Int = 0,
    val water: Int = 0,
    val fasts: Int = 0,
    val skips: Int = 0,
    val settings: Boolean = false,
    val skipped: Int = 0,
) {
    /** Data rows the import would insert; settings are a replaced snapshot, reported separately. */
    val added: Int
        get() = entries + days + customFoods + barcodes + water + fasts + skips
}

data class ImportPreview(
    val document: BackupDocument,
    val counts: ImportCounts,
)

fun NutrientAmounts.toBackup(): NutrientBackup = NutrientBackup(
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

fun NutrientBackup.toAmounts(): NutrientAmounts = NutrientAmounts(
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

fun EntryEntity.toBackup(): EntryBackup = EntryBackup(
    id = id,
    date = date,
    meal = meal,
    foodId = foodId,
    remoteFoodId = remoteFoodId,
    name = name,
    grams = grams,
    quantity = quantity,
    unit = unit,
    servingGrams = servingGrams,
    nutrients = amounts().toBackup(),
    createdAt = createdAt,
)

fun EntryBackup.toEntity(): EntryEntity {
    val amounts = nutrients.toAmounts()
    return EntryEntity(
        id = id,
        date = date,
        meal = meal,
        foodId = foodId,
        remoteFoodId = remoteFoodId,
        name = name,
        grams = grams,
        quantity = quantity,
        unit = unit,
        servingGrams = servingGrams,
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
        createdAt = createdAt,
    )
}

fun CustomFoodEntity.toBackup(): CustomFoodBackup = CustomFoodBackup(
    id = id,
    name = name,
    servingGrams = servingGrams,
    servingLabel = servingLabel,
    nutrients = amountsPer100g().toBackup(),
    createdAt = createdAt,
)

fun CustomFoodBackup.toEntity(): CustomFoodEntity {
    val amounts = nutrients.toAmounts()
    return CustomFoodEntity(
        id = id,
        name = name,
        servingGrams = servingGrams,
        servingLabel = servingLabel,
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
        createdAt = createdAt,
    )
}

fun WaterBackup.toEntity(): WaterEntity = WaterEntity(
    date = date,
    millilitres = millilitres,
    updatedAt = writtenAt,
)

fun FastBackup.toEntity(): FastEntity = FastEntity(
    id = id,
    startMillis = startMillis,
    endMillis = endMillis,
    presetHours = presetHours,
)

fun MealSkipEntity.toBackup(): MealSkipBackup = MealSkipBackup(
    date = date,
    meal = meal,
    createdAt = createdAt,
)

fun MealSkipBackup.toEntity(): MealSkipEntity = MealSkipEntity(
    date = date,
    meal = meal,
    createdAt = createdAt,
)

fun SettingsEntity.toBackup(): SettingsBackup = SettingsBackup(
    unitSystem = unitSystem,
    heightCm = heightCm,
    weightKg = weightKg,
    age = age,
    sex = sex,
    activity = activity,
    goalWeightKg = goalWeightKg,
    goalRateKgPerWeek = goalRateKgPerWeek,
    dietPreset = dietPreset,
    waterGoalMl = waterGoalMl,
    waterContainerMl = waterContainerMl,
    fastingPresetHours = fastingPresetHours,
    defaultUnit = defaultUnit,
    updatedAt = updatedAt,
    fastingEnabled = fastingEnabled,
    netCarbCeilingG = netCarbCeilingG,
    fatSecretEnabled = fatSecretEnabled,
    fastingFeatureOn = fastingFeatureOn,
)

fun SettingsBackup.toEntity(): SettingsEntity = SettingsEntity(
    id = 1,
    unitSystem = unitSystem,
    heightCm = heightCm,
    weightKg = weightKg,
    age = age,
    sex = sex,
    activity = activity,
    goalWeightKg = goalWeightKg,
    goalRateKgPerWeek = goalRateKgPerWeek,
    dietPreset = dietPreset,
    waterGoalMl = waterGoalMl,
    waterContainerMl = waterContainerMl,
    fastingPresetHours = fastingPresetHours,
    defaultUnit = defaultUnit,
    updatedAt = updatedAt,
    fastingEnabled = fastingEnabled,
    netCarbCeilingG = netCarbCeilingG,
    fatSecretEnabled = fatSecretEnabled,
    fastingFeatureOn = fastingFeatureOn,
)
