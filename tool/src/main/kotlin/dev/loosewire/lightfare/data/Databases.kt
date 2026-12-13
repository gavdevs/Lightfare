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
        FoodPortionEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class FoodDatabase : RoomDatabase() {
    abstract fun foodDao(): FoodDao
}

/**
 * v2 adds USDA household portions. The seeded asset already ships the table; this migration only
 * matters for an install whose cached copy predates it, where portions simply read back empty
 * until the food DB is rebuilt — never an error, and never a change to the foods themselves.
 */
internal object FoodPortionsMigrationV2 {
    const val CREATE_TABLE =
        "CREATE TABLE IF NOT EXISTS portions (" +
            "food_id INTEGER NOT NULL, seq INTEGER NOT NULL, label TEXT NOT NULL, " +
            "grams REAL NOT NULL, PRIMARY KEY(food_id, seq))"

    fun apply(database: SupportSQLiteDatabase) {
        database.execSQL(CREATE_TABLE)
    }
}

private val FOOD_MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(database: SupportSQLiteDatabase) = FoodPortionsMigrationV2.apply(database)
}

@Database(
    entities = [
        EntryEntity::class,
        DayEntity::class,
        CustomFoodEntity::class,
        BarcodeEntity::class,
        WaterEntity::class,
        FastEntity::class,
        WeightEntity::class,
        MealSkipEntity::class,
        SettingsEntity::class,
        TargetEntity::class,
        RemoteFoodEntity::class,
        RemoteBarcodeEntity::class,
        SyncMarkEntity::class,
    ],
    version = 12,
    exportSchema = false,
)
abstract class LightfareDatabase : RoomDatabase() {
    abstract fun entryDao(): EntryDao
    abstract fun dayDao(): DayDao
    abstract fun customFoodDao(): CustomFoodDao
    abstract fun barcodeDao(): BarcodeDao
    abstract fun waterDao(): WaterDao
    abstract fun fastDao(): FastDao
    abstract fun weightDao(): WeightDao
    abstract fun mealSkipDao(): MealSkipDao
    abstract fun settingsDao(): SettingsDao
    abstract fun targetDao(): TargetDao
    abstract fun remoteFoodDao(): RemoteFoodDao
    abstract fun remoteBarcodeDao(): RemoteBarcodeDao
    abstract fun syncMarkDao(): SyncMarkDao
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

/**
 * v6 replaces the append-only water log with one total per day. Legacy rows are summed per date
 * before the old table is dropped, so history survives; the container size is additive with a
 * default and never rewrites a stored total.
 */
internal object WaterMigrationV6 {
    const val ADD_CONTAINER =
        "ALTER TABLE settings ADD COLUMN water_container_ml REAL NOT NULL DEFAULT 250.0"
    const val CREATE_TOTAL_TABLE =
        "CREATE TABLE IF NOT EXISTS water_daily (" +
            "date TEXT NOT NULL, millilitres REAL NOT NULL, updated_at INTEGER NOT NULL, " +
            "PRIMARY KEY(date))"
    const val SUM_LEGACY =
        "INSERT OR REPLACE INTO water_daily (date, millilitres, updated_at) " +
            "SELECT date, SUM(millilitres), MAX(created_at) FROM water GROUP BY date"
    const val DROP_LEGACY = "DROP TABLE water"
    const val RENAME = "ALTER TABLE water_daily RENAME TO water"

    fun apply(database: SupportSQLiteDatabase) {
        database.execSQL(ADD_CONTAINER)
        database.execSQL(CREATE_TOTAL_TABLE)
        database.execSQL(SUM_LEGACY)
        database.execSQL(DROP_LEGACY)
        database.execSQL(RENAME)
    }
}

private val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(database: SupportSQLiteDatabase) = WaterMigrationV6.apply(database)
}

/**
 * v7 adds the Fat Secret cache and the entry's remote id. Both are additive: an install that has
 * no remote foods keeps every entry, and an entry with no remote id reads back as bundled/custom.
 */
internal object RemoteFoodMigrationV7 {
    const val CREATE_FOODS =
        "CREATE TABLE IF NOT EXISTS remote_foods (" +
            "food_id TEXT NOT NULL, name TEXT NOT NULL, brand TEXT, " +
            "nutrients_json TEXT NOT NULL, servings_json TEXT NOT NULL, fetched_at INTEGER NOT NULL, " +
            "PRIMARY KEY(food_id))"
    const val ADD_ENTRY_COLUMN =
        "ALTER TABLE entries ADD COLUMN remote_food_id TEXT"
    const val CREATE_BARCODES =
        "CREATE TABLE IF NOT EXISTS remote_barcodes (" +
            "barcode TEXT NOT NULL, remote_food_id TEXT NOT NULL, food_name TEXT NOT NULL, " +
            "created_at INTEGER NOT NULL, PRIMARY KEY(barcode))"

    fun apply(database: SupportSQLiteDatabase) {
        database.execSQL(CREATE_FOODS)
        database.execSQL(ADD_ENTRY_COLUMN)
        database.execSQL(CREATE_BARCODES)
    }
}

private val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(database: SupportSQLiteDatabase) = RemoteFoodMigrationV7.apply(database)
}

/**
 * v8 adds the body-weight log: one row per day, keyed by the date. The table is independent of
 * entries, so migrating cannot alter a logged food, a total, a macro or a running fast.
 */
internal object WeightMigrationV8 {
    const val CREATE_TABLE =
        "CREATE TABLE IF NOT EXISTS weights (" +
            "date TEXT NOT NULL, kg REAL NOT NULL, created_at INTEGER NOT NULL, " +
            "PRIMARY KEY(date))"

    fun apply(database: SupportSQLiteDatabase) {
        database.execSQL(CREATE_TABLE)
    }
}

private val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(database: SupportSQLiteDatabase) = WeightMigrationV8.apply(database)
}

/**
 * v9 makes online search opt-in. The column is additive with a default, so an install keeps every
 * setting and row and reads back with search confined to the phone.
 */
internal object OnlineSearchMigrationV9 {
    const val ADD_FAT_SECRET_ENABLED =
        "ALTER TABLE settings ADD COLUMN fatsecret_enabled INTEGER NOT NULL DEFAULT 0"

    fun apply(database: SupportSQLiteDatabase) {
        database.execSQL(ADD_FAT_SECRET_ENABLED)
    }
}

private val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(database: SupportSQLiteDatabase) = OnlineSearchMigrationV9.apply(database)
}

/**
 * v10 makes fasting a feature switch of its own, above the alarm. The column is additive with a
 * default of 1, so an install that predates the switch reads it on and keeps both its alarm flag
 * and its stored window.
 */
internal object FastingFeatureMigrationV10 {
    const val ADD_FASTING_FEATURE_ON =
        "ALTER TABLE settings ADD COLUMN fasting_feature_on INTEGER NOT NULL DEFAULT 1"

    fun apply(database: SupportSQLiteDatabase) {
        database.execSQL(ADD_FASTING_FEATURE_ON)
    }
}

private val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(database: SupportSQLiteDatabase) = FastingFeatureMigrationV10.apply(database)
}

/**
 * v11 adds the sync queue. One new table and no column on an existing entity: the ref, kind,
 * state and change time of every pending row live here, so existing installs keep every entry,
 * total, weigh-in and setting untouched.
 */
internal object SyncMarksMigrationV11 {
    const val CREATE_TABLE =
        "CREATE TABLE IF NOT EXISTS sync_marks (" +
            "ref TEXT NOT NULL, kind TEXT NOT NULL, state TEXT NOT NULL, at INTEGER NOT NULL, " +
            "row_id INTEGER, value TEXT, PRIMARY KEY(ref))"
    const val CREATE_INDEX =
        "CREATE INDEX IF NOT EXISTS index_sync_marks_row_id ON sync_marks(row_id)"

    fun apply(database: SupportSQLiteDatabase) {
        database.execSQL(CREATE_TABLE)
        database.execSQL(CREATE_INDEX)
    }
}

private val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(database: SupportSQLiteDatabase) = SyncMarksMigrationV11.apply(database)
}

/**
 * v12 stores the per-100 g vector an adopted row's totals were derived from, so a web-logged row
 * can be re-portioned on the phone. The column is additive and nullable: every existing row keeps
 * its totals and grams, reads back as "no stored vector", and has one derived on its next edit by
 * the same `totals / grams * 100` rule.
 */
internal object EntryVectorMigrationV12 {
    const val ADD_COLUMN = "ALTER TABLE entries ADD COLUMN per100g_json TEXT"

    fun apply(database: SupportSQLiteDatabase) {
        database.execSQL(ADD_COLUMN)
    }
}

private val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(database: SupportSQLiteDatabase) = EntryVectorMigrationV12.apply(database)
}

val LIGHTFARE_MIGRATIONS: Array<Migration> =
    arrayOf(
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_5,
        MIGRATION_5_6,
        MIGRATION_6_7,
        MIGRATION_7_8,
        MIGRATION_8_9,
        MIGRATION_9_10,
        MIGRATION_10_11,
        MIGRATION_11_12,
    )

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
            foodDatabase ?: run {
                val catalogue = CatalogueAssets.ensureInstalled(context)
                context.buildDatabase(
                    FoodDatabase::class.java,
                    CatalogueAssets.DATABASE_NAME,
                ) {
                    createFromFile(catalogue)
                    addMigrations(FOOD_MIGRATION_1_2)
                }.also { foodDatabase = it }
            }
        }
}
