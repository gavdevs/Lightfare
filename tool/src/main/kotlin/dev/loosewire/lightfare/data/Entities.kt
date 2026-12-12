package dev.loosewire.lightfare.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

import dev.loosewire.lightfare.domain.Water

/** Read-only food data assembled from the shipped `assets/foods/` parts. */
@Entity(tableName = "foods")
data class FoodEntity(
    @PrimaryKey val id: Long,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "brand") val brand: String,
    @ColumnInfo(name = "category") val category: String,
    @ColumnInfo(name = "serving_grams") val servingGrams: Double,
    @ColumnInfo(name = "serving_label") val servingLabel: String,
)

@Entity(tableName = "nutrients", primaryKeys = ["food_id", "code"])
data class FoodNutrientEntity(
    @ColumnInfo(name = "food_id") val foodId: Long,
    @ColumnInfo(name = "code") val code: String,
    @ColumnInfo(name = "amount_per_100g") val amountPer100g: Double,
)

/** One USDA household measure, in source order. Grams stay canonical; the label is display text. */
@Entity(tableName = "portions", primaryKeys = ["food_id", "seq"])
data class FoodPortionEntity(
    @ColumnInfo(name = "food_id") val foodId: Long,
    @ColumnInfo(name = "seq") val seq: Int,
    @ColumnInfo(name = "label") val label: String,
    @ColumnInfo(name = "grams") val grams: Double,
)

@Entity(tableName = "days")
data class DayEntity(
    @PrimaryKey @ColumnInfo(name = "date") val date: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
    tableName = "entries",
    indices = [Index("date"), Index(value = ["date", "meal"])],
)
data class EntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "date") val date: String,
    @ColumnInfo(name = "meal") val meal: String,
    @ColumnInfo(name = "food_id") val foodId: Long?,
    /** Fat Secret's food id when the row came from the remote cache; null for bundled/custom. */
    @ColumnInfo(name = "remote_food_id") val remoteFoodId: String? = null,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "grams") val grams: Double,
    @ColumnInfo(name = "quantity") val quantity: Double,
    @ColumnInfo(name = "unit") val unit: String,
    @ColumnInfo(name = "serving_grams", defaultValue = "100.0")
    val servingGrams: Double,
    @ColumnInfo(name = "energy_kcal") val energyKcal: Double?,
    @ColumnInfo(name = "protein_g") val proteinG: Double?,
    @ColumnInfo(name = "fat_g") val fatG: Double?,
    @ColumnInfo(name = "saturated_fat_g") val saturatedFatG: Double?,
    @ColumnInfo(name = "carbohydrate_g") val carbohydrateG: Double?,
    @ColumnInfo(name = "fibre_g") val fibreG: Double?,
    @ColumnInfo(name = "sugars_g") val sugarsG: Double?,
    @ColumnInfo(name = "sodium_mg") val sodiumMg: Double?,
    @ColumnInfo(name = "potassium_mg") val potassiumMg: Double?,
    @ColumnInfo(name = "calcium_mg") val calciumMg: Double?,
    @ColumnInfo(name = "iron_mg") val ironMg: Double?,
    @ColumnInfo(name = "magnesium_mg") val magnesiumMg: Double?,
    @ColumnInfo(name = "zinc_mg") val zincMg: Double?,
    @ColumnInfo(name = "vitamin_a_mcg") val vitaminAMcg: Double?,
    @ColumnInfo(name = "vitamin_c_mg") val vitaminCMg: Double?,
    @ColumnInfo(name = "vitamin_d_mcg") val vitaminDMcg: Double?,
    @ColumnInfo(name = "vitamin_b12_mcg") val vitaminB12Mcg: Double?,
    @ColumnInfo(name = "folate_mcg") val folateMcg: Double?,
    /**
     * The per-100 g vector an adopted row's totals were derived from, as JSON. Null for a row that
     * came from a food: its vector is the catalogue's or the cache's, and is never copied here.
     */
    @ColumnInfo(name = "per100g_json") val per100gJson: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(tableName = "custom_foods")
data class CustomFoodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "serving_grams") val servingGrams: Double,
    @ColumnInfo(name = "serving_label") val servingLabel: String,
    @ColumnInfo(name = "energy_kcal") val energyKcal: Double?,
    @ColumnInfo(name = "protein_g") val proteinG: Double?,
    @ColumnInfo(name = "fat_g") val fatG: Double?,
    @ColumnInfo(name = "saturated_fat_g") val saturatedFatG: Double?,
    @ColumnInfo(name = "carbohydrate_g") val carbohydrateG: Double?,
    @ColumnInfo(name = "fibre_g") val fibreG: Double?,
    @ColumnInfo(name = "sugars_g") val sugarsG: Double?,
    @ColumnInfo(name = "sodium_mg") val sodiumMg: Double?,
    @ColumnInfo(name = "potassium_mg") val potassiumMg: Double?,
    @ColumnInfo(name = "calcium_mg") val calciumMg: Double?,
    @ColumnInfo(name = "iron_mg") val ironMg: Double?,
    @ColumnInfo(name = "magnesium_mg") val magnesiumMg: Double?,
    @ColumnInfo(name = "zinc_mg") val zincMg: Double?,
    @ColumnInfo(name = "vitamin_a_mcg") val vitaminAMcg: Double?,
    @ColumnInfo(name = "vitamin_c_mg") val vitaminCMg: Double?,
    @ColumnInfo(name = "vitamin_d_mcg") val vitaminDMcg: Double?,
    @ColumnInfo(name = "vitamin_b12_mcg") val vitaminB12Mcg: Double?,
    @ColumnInfo(name = "folate_mcg") val folateMcg: Double?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(tableName = "barcodes")
data class BarcodeEntity(
    @PrimaryKey @ColumnInfo(name = "barcode") val barcode: String,
    @ColumnInfo(name = "food_id") val foodId: Long,
    @ColumnInfo(name = "food_name") val foodName: String,
)

/**
 * A meal the user deliberately skipped. Additive: entries are never removed and day totals are
 * read from entries alone, so a skip changes only how the meal is labelled.
 */
@Entity(tableName = "meal_skips", primaryKeys = ["date", "meal"])
data class MealSkipEntity(
    @ColumnInfo(name = "date") val date: String,
    @ColumnInfo(name = "meal") val meal: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/** One total per day: the tapped controls rewrite this row, so it cannot double count. */
@Entity(tableName = "water")
data class WaterEntity(
    @PrimaryKey @ColumnInfo(name = "date") val date: String,
    @ColumnInfo(name = "millilitres") val millilitres: Double,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(tableName = "fasts")
data class FastEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "start_millis") val startMillis: Long,
    @ColumnInfo(name = "end_millis") val endMillis: Long?,
    @ColumnInfo(name = "preset_hours") val presetHours: Int,
)

/** One weigh-in per day: the date is the key, so a re-weigh replaces rather than appends. */
@Entity(tableName = "weights")
data class WeightEntity(
    @PrimaryKey @ColumnInfo(name = "date") val date: String,
    @ColumnInfo(name = "kg") val kg: Double,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "unit_system") val unitSystem: String,
    @ColumnInfo(name = "height_cm") val heightCm: Double,
    @ColumnInfo(name = "weight_kg") val weightKg: Double,
    @ColumnInfo(name = "age") val age: Int,
    @ColumnInfo(name = "sex") val sex: String,
    @ColumnInfo(name = "activity") val activity: String,
    @ColumnInfo(name = "goal_weight_kg") val goalWeightKg: Double,
    @ColumnInfo(name = "goal_rate_kg_per_week") val goalRateKgPerWeek: Double,
    @ColumnInfo(name = "diet_preset") val dietPreset: String,
    @ColumnInfo(name = "water_goal_ml") val waterGoalMl: Double,
    // The SQL default is the v6 schema's and stays frozen; every insert binds the Kotlin default.
    @ColumnInfo(name = "water_container_ml", defaultValue = "250.0")
    val waterContainerMl: Double = Water.DEFAULT_CONTAINER_ML,
    @ColumnInfo(name = "fasting_preset_hours") val fastingPresetHours: Int,
    @ColumnInfo(name = "default_unit", defaultValue = "SERVING") val defaultUnit: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    /** The completion alarm for the open fast; whether fasting exists at all is [fastingFeatureOn]. */
    @ColumnInfo(name = "fasting_enabled", defaultValue = "0") val fastingEnabled: Boolean = false,
    /** The whole fasting feature; the alarm switch below it is only meaningful while this is on. */
    @ColumnInfo(name = "fasting_feature_on", defaultValue = "1")
    val fastingFeatureOn: Boolean = true,
    @ColumnInfo(name = "net_carb_ceiling_g") val netCarbCeilingG: Double? = null,
    /** Off on a fresh install and after a wipe: no search leaves the phone until it is turned on. */
    @ColumnInfo(name = "fatsecret_enabled", defaultValue = "0")
    val fatSecretEnabled: Boolean = false,
)

/**
 * A food fetched from Fat Secret, cached before it can be logged so a diary row stays readable
 * offline. Nutrients and servings are JSON because a row is only ever read whole by food id.
 */
@Entity(tableName = "remote_foods")
data class RemoteFoodEntity(
    @PrimaryKey @ColumnInfo(name = "food_id") val foodId: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "brand") val brand: String?,
    @ColumnInfo(name = "nutrients_json") val nutrientsJson: String,
    @ColumnInfo(name = "servings_json") val servingsJson: String,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
)

/** A scanned code resolved to a cached Fat Secret food, so the next scan works offline. */
@Entity(tableName = "remote_barcodes")
data class RemoteBarcodeEntity(
    @PrimaryKey @ColumnInfo(name = "barcode") val barcode: String,
    @ColumnInfo(name = "remote_food_id") val remoteFoodId: String,
    @ColumnInfo(name = "food_name") val foodName: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/**
 * One local mark per client ref: the queue, the tombstone and the sync metadata all live here,
 * so no existing table had to grow a column. `kind` and `state` are the lowercase names of
 * [dev.loosewire.lightfare.domain.SyncKind] and [dev.loosewire.lightfare.domain.SyncState];
 * `ref` beginning `sync:` is reserved for metadata rows and is never a diary row.
 */
@Entity(tableName = "sync_marks", indices = [Index("row_id")])
data class SyncMarkEntity(
    @PrimaryKey @ColumnInfo(name = "ref") val ref: String,
    @ColumnInfo(name = "kind") val kind: String,
    @ColumnInfo(name = "state") val state: String,
    @ColumnInfo(name = "at") val at: Long,
    @ColumnInfo(name = "row_id") val rowId: Long? = null,
    @ColumnInfo(name = "value") val value: String? = null,
)

@Entity(tableName = "targets")
data class TargetEntity(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "kcal") val kcal: Double,
    @ColumnInfo(name = "protein_g") val proteinG: Double,
    @ColumnInfo(name = "carbohydrate_g") val carbohydrateG: Double,
    @ColumnInfo(name = "fat_g") val fatG: Double,
    @ColumnInfo(name = "net_carb_ceiling_g") val netCarbCeilingG: Double?,
    @ColumnInfo(name = "computed_at") val computedAt: Long,
)
