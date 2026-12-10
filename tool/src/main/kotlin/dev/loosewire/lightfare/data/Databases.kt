package dev.loosewire.lightfare.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.thelightphone.sdk.SealedLightContext
import com.thelightphone.sdk.buildDatabase
import dev.loosewire.lightfare.domain.LegacyServing

@Database(
    entities = [
        FoodEntity::class,
        FoodNutrientEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class FoodDatabase : RoomDatabase() {
    abstract fun foodDao(): FoodDao
}

@Database(
    entities = [
        EntryEntity::class,
        DayEntity::class,
        CustomFoodEntity::class,
        BarcodeEntity::class,
        WaterEntity::class,
        FastEntity::class,
        MealSkipEntity::class,
        SettingsEntity::class,
        TargetEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class LightfareDatabase : RoomDatabase() {
    abstract fun entryDao(): EntryDao
    abstract fun dayDao(): DayDao
    abstract fun customFoodDao(): CustomFoodDao
    abstract fun barcodeDao(): BarcodeDao
    abstract fun waterDao(): WaterDao
    abstract fun fastDao(): FastDao
    abstract fun mealSkipDao(): MealSkipDao
    abstract fun settingsDao(): SettingsDao
    abstract fun targetDao(): TargetDao
}

/**
 * v2 stores the food's serving size with each entry so editing can switch between servings and
 * mass without guessing. v1 stored [EntryEntity.quantity] in the chosen unit, so a legacy serving
 * row already carries its food's serving size as grams / quantity; only rows that cannot supply
 * that derivation keep the 100 g default.
 */
private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "ALTER TABLE entries ADD COLUMN serving_grams REAL NOT NULL DEFAULT 100.0",
        )
        val recovered = mutableListOf<Pair<Long, Double>>()
        database.query("SELECT id, unit, quantity, grams FROM entries").use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow("id")
            val unitColumn = cursor.getColumnIndexOrThrow("unit")
            val quantityColumn = cursor.getColumnIndexOrThrow("quantity")
            val gramsColumn = cursor.getColumnIndexOrThrow("grams")
            while (cursor.moveToNext()) {
                val servingGrams = LegacyServing.servingGrams(
                    unit = cursor.getString(unitColumn),
                    quantity = cursor.getDouble(quantityColumn),
                    grams = cursor.getDouble(gramsColumn),
                )
                if (servingGrams != LegacyServing.DEFAULT_GRAMS) {
                    recovered += cursor.getLong(idColumn) to servingGrams
                }
            }
        }
        recovered.forEach { (id, servingGrams) ->
            database.execSQL(
                "UPDATE entries SET serving_grams = ? WHERE id = ?",
                arrayOf<Any>(servingGrams, id),
            )
        }
    }
}

/** v3 lets a food open in grams or in its own serving by default. */
private val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "ALTER TABLE settings ADD COLUMN default_unit TEXT NOT NULL DEFAULT 'SERVING'",
        )
    }
}

/**
 * v4 makes fasting opt-in and lets the user carry a custom net-carb ceiling. Both columns are
 * additive with defaults, so an install that holds entries, fasts or a running fast keeps them;
 * an existing row reads back as fasting off with no custom ceiling.
 */
internal object SettingsMigrationV4 {
    const val ADD_FASTING_ENABLED =
        "ALTER TABLE settings ADD COLUMN fasting_enabled INTEGER NOT NULL DEFAULT 0"
    const val ADD_NET_CARB_CEILING =
        "ALTER TABLE settings ADD COLUMN net_carb_ceiling_g REAL"

    fun apply(database: SupportSQLiteDatabase) {
        database.execSQL(ADD_FASTING_ENABLED)
        database.execSQL(ADD_NET_CARB_CEILING)
    }
}

private val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(database: SupportSQLiteDatabase) = SettingsMigrationV4.apply(database)
}

/**
 * v5 adds a meal-level skip flag. The table is independent of entries, so migrating cannot alter
 * a logged meal, its totals or a running fast.
 */
internal object MealSkipMigrationV5 {
    const val CREATE_TABLE =
        "CREATE TABLE IF NOT EXISTS meal_skips (" +
            "date TEXT NOT NULL, meal TEXT NOT NULL, created_at INTEGER NOT NULL, " +
            "PRIMARY KEY(date, meal))"

    fun apply(database: SupportSQLiteDatabase) {
        database.execSQL(CREATE_TABLE)
    }
}

private val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(database: SupportSQLiteDatabase) = MealSkipMigrationV5.apply(database)
}

val LIGHTFARE_MIGRATIONS: Array<Migration> =
    arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)

/** Two databases, one writer each: the shipped food asset is read-only, user data is local. */
object Databases {
    @Volatile private var userDatabase: LightfareDatabase? = null
    @Volatile private var foodDatabase: FoodDatabase? = null

    fun user(context: SealedLightContext): LightfareDatabase =
        userDatabase ?: synchronized(this) {
            userDatabase ?: context.buildDatabase(
                LightfareDatabase::class.java,
                "lightfare.db",
            ) {
                addMigrations(*LIGHTFARE_MIGRATIONS)
            }.also { userDatabase = it }
        }

    fun foods(context: SealedLightContext): FoodDatabase =
        foodDatabase ?: synchronized(this) {
            foodDatabase ?: context.buildDatabase(
                FoodDatabase::class.java,
                "foods.db",
            ) {
                createFromAsset("foods.db")
            }.also { foodDatabase = it }
        }
}
