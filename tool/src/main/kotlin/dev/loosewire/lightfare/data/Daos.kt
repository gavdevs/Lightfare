package dev.loosewire.lightfare.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Update
import androidx.room.Upsert
import androidx.sqlite.db.SupportSQLiteQuery

@Dao
interface FoodDao {
    @Query("SELECT * FROM foods WHERE id = :id")
    suspend fun food(id: Long): FoodEntity?

    @Query("SELECT * FROM nutrients WHERE food_id = :foodId")
    suspend fun nutrients(foodId: Long): List<FoodNutrientEntity>

    @Query("SELECT * FROM nutrients WHERE food_id IN (:foodIds)")
    suspend fun nutrientsFor(foodIds: List<Long>): List<FoodNutrientEntity>

    @Query("SELECT * FROM portions WHERE food_id = :foodId ORDER BY seq")
    suspend fun portions(foodId: Long): List<FoodPortionEntity>

    /** The FTS4 index is created by tools/build-foods-db, so the join is a raw query. */
    @RawQuery(observedEntities = [FoodEntity::class])
    suspend fun search(query: SupportSQLiteQuery): List<FoodEntity>
}

@Dao
interface EntryDao {
    @Insert
    suspend fun insert(entry: EntryEntity): Long

    @Insert
    suspend fun insertAll(entries: List<EntryEntity>): List<Long>

    @Update
    suspend fun update(entry: EntryEntity)

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM entries WHERE date = :date ORDER BY id")
    suspend fun forDate(date: String): List<EntryEntity>

    @Query("SELECT DISTINCT date FROM entries WHERE date < :before ORDER BY date DESC")
    suspend fun datesBefore(before: String): List<String>

    @Query("SELECT * FROM entries WHERE date = :date AND meal = :meal ORDER BY id")
    suspend fun forMeal(date: String, meal: String): List<EntryEntity>

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun byId(id: Long): EntryEntity?

    @Query("SELECT * FROM entries ORDER BY id")
    suspend fun all(): List<EntryEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoring(entry: EntryEntity): Long

    @Query("DELETE FROM entries")
    suspend fun deleteAll()
}

@Dao
interface DayDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(day: DayEntity): Long

    @Query("SELECT * FROM days WHERE date = :date")
    suspend fun byDate(date: String): DayEntity?

    @Query("SELECT * FROM days ORDER BY date")
    suspend fun all(): List<DayEntity>

    @Query("DELETE FROM days")
    suspend fun deleteAll()
}

@Dao
interface CustomFoodDao {
    @Insert
    suspend fun insert(food: CustomFoodEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoring(food: CustomFoodEntity): Long

    @Query("SELECT * FROM custom_foods WHERE name LIKE '%' || :query || '%' ORDER BY name")
    suspend fun search(query: String): List<CustomFoodEntity>

    @Query("SELECT * FROM custom_foods WHERE id = :id")
    suspend fun byId(id: Long): CustomFoodEntity?

    @Query("SELECT * FROM custom_foods ORDER BY id")
    suspend fun all(): List<CustomFoodEntity>

    @Query("DELETE FROM custom_foods")
    suspend fun deleteAll()
}

@Dao
interface BarcodeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(barcode: BarcodeEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoring(barcode: BarcodeEntity): Long

    @Query("SELECT * FROM barcodes WHERE barcode = :barcode")
    suspend fun byBarcode(barcode: String): BarcodeEntity?

    @Query("SELECT * FROM barcodes ORDER BY barcode")
    suspend fun all(): List<BarcodeEntity>

    @Query("DELETE FROM barcodes")
    suspend fun deleteAll()
}

@Dao
interface RemoteFoodDao {
    @Upsert
    suspend fun upsert(food: RemoteFoodEntity)

    @Query("SELECT * FROM remote_foods WHERE food_id = :foodId")
    suspend fun byId(foodId: String): RemoteFoodEntity?
}

@Dao
interface RemoteBarcodeDao {
    @Upsert
    suspend fun upsert(link: RemoteBarcodeEntity)

    @Query("SELECT * FROM remote_barcodes WHERE barcode = :barcode")
    suspend fun byBarcode(barcode: String): RemoteBarcodeEntity?
}

@Dao
interface WaterDao {
    /** Idempotent by primary key: the day's glyphs may write the same total repeatedly. */
    @Upsert
    suspend fun setTotal(water: WaterEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoring(water: WaterEntity): Long

    @Query("SELECT millilitres FROM water WHERE date = :date")
    suspend fun totalForDate(date: String): Double?

    @Query("SELECT * FROM water ORDER BY date")
    suspend fun all(): List<WaterEntity>

    @Query("DELETE FROM water")
    suspend fun deleteAll()
}

@Dao
interface WeightDao {
    /** Idempotent by primary key: a second save in the day keeps one row with the later value. */
    @Upsert
    suspend fun set(weight: WeightEntity)

    @Query("SELECT kg FROM weights WHERE date = :date")
    suspend fun kgForDate(date: String): Double?

    @Query("SELECT * FROM weights ORDER BY date")
    suspend fun all(): List<WeightEntity>

    @Query("DELETE FROM weights")
    suspend fun deleteAll()
}

@Dao
interface FastDao {
    @Insert
    suspend fun insert(fast: FastEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoring(fast: FastEntity): Long

    @Update
    suspend fun update(fast: FastEntity)

    @Query("SELECT * FROM fasts WHERE end_millis IS NULL ORDER BY id DESC LIMIT 1")
    suspend fun active(): FastEntity?

    /** The history the fasting page reads: completed fasts, newest first. */
    @Query("SELECT * FROM fasts WHERE end_millis IS NOT NULL ORDER BY start_millis DESC LIMIT :limit")
    suspend fun recentlyCompleted(limit: Int): List<FastEntity>

    @Query("SELECT * FROM fasts ORDER BY id")
    suspend fun all(): List<FastEntity>

    @Query("DELETE FROM fasts")
    suspend fun deleteAll()
}

@Dao
interface MealSkipDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoring(skip: MealSkipEntity): Long

    @Query("SELECT meal FROM meal_skips WHERE date = :date ORDER BY meal")
    suspend fun mealsForDate(date: String): List<String>

    @Query("SELECT * FROM meal_skips ORDER BY date, meal")
    suspend fun all(): List<MealSkipEntity>

    @Query("DELETE FROM meal_skips WHERE date = :date AND meal = :meal")
    suspend fun delete(date: String, meal: String)

    @Query("DELETE FROM meal_skips")
    suspend fun deleteAll()
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE id = 1")
    suspend fun get(): SettingsEntity?

    @Upsert
    suspend fun upsert(settings: SettingsEntity)

    @Query("DELETE FROM settings")
    suspend fun deleteAll()
}

@Dao
interface SyncMarkDao {
    @Query("SELECT * FROM sync_marks")
    suspend fun all(): List<SyncMarkEntity>

    @Query("SELECT * FROM sync_marks WHERE ref = :ref")
    suspend fun get(ref: String): SyncMarkEntity?

    @Query("SELECT * FROM sync_marks WHERE row_id = :rowId LIMIT 1")
    suspend fun byRowId(rowId: Long): SyncMarkEntity?

    @Upsert
    suspend fun upsert(mark: SyncMarkEntity)

    @Query("DELETE FROM sync_marks WHERE ref = :ref")
    suspend fun delete(ref: String)

    @Query("DELETE FROM sync_marks")
    suspend fun deleteAll()

    /** Entries that predate sync: no mark has ever been written for their row id. */
    @Query(
        "SELECT * FROM entries WHERE id NOT IN " +
            "(SELECT row_id FROM sync_marks WHERE row_id IS NOT NULL) " +
            "ORDER BY created_at, id LIMIT :limit",
    )
    suspend fun unmarkedEntries(limit: Int): List<EntryEntity>

    @Query(
        "SELECT COUNT(*) FROM entries WHERE id NOT IN " +
            "(SELECT row_id FROM sync_marks WHERE row_id IS NOT NULL)",
    )
    suspend fun unmarkedEntryCount(): Int
}

@Dao
interface TargetDao {
    @Query("SELECT * FROM targets WHERE id = 1")
    suspend fun get(): TargetEntity?

    @Upsert
    suspend fun upsert(target: TargetEntity)

    @Query("DELETE FROM targets")
    suspend fun deleteAll()
}
