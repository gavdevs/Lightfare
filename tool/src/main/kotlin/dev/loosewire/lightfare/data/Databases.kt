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
        SettingsEntity::class,
        TargetEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class LightfareDatabase : RoomDatabase() {
    abstract fun entryDao(): EntryDao
    abstract fun dayDao(): DayDao
    abstract fun customFoodDao(): CustomFoodDao
    abstract fun barcodeDao(): BarcodeDao
    abstract fun waterDao(): WaterDao
    abstract fun fastDao(): FastDao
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

val LIGHTFARE_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)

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
