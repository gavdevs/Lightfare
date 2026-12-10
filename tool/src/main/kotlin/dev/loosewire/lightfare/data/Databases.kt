package dev.loosewire.lightfare.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import com.thelightphone.sdk.SealedLightContext
import com.thelightphone.sdk.buildDatabase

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
    version = 1,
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

/** Present from v1 so the next user-data schema change has an obvious home. */
val LIGHTFARE_MIGRATIONS: Array<Migration> = emptyArray()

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
