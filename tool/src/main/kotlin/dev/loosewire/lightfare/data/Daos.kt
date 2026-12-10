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
}

@Dao
interface DayDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(day: DayEntity)

    @Query("SELECT * FROM days WHERE date = :date")
    suspend fun byDate(date: String): DayEntity?
}

@Dao
interface CustomFoodDao {
    @Insert
    suspend fun insert(food: CustomFoodEntity): Long

    @Query("SELECT * FROM custom_foods WHERE name LIKE '%' || :query || '%' ORDER BY name")
    suspend fun search(query: String): List<CustomFoodEntity>

    @Query("SELECT * FROM custom_foods WHERE id = :id")
    suspend fun byId(id: Long): CustomFoodEntity?
}

@Dao
interface BarcodeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(barcode: BarcodeEntity)

    @Query("SELECT * FROM barcodes WHERE barcode = :barcode")
    suspend fun byBarcode(barcode: String): BarcodeEntity?
}

@Dao
interface WaterDao {
    @Insert
    suspend fun insert(water: WaterEntity)

    @Query("SELECT COALESCE(SUM(millilitres), 0) FROM water WHERE date = :date")
    suspend fun totalForDate(date: String): Double
}

@Dao
interface FastDao {
    @Insert
    suspend fun insert(fast: FastEntity): Long

    @Update
    suspend fun update(fast: FastEntity)

    @Query("SELECT * FROM fasts WHERE end_millis IS NULL ORDER BY id DESC LIMIT 1")
    suspend fun active(): FastEntity?
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE id = 1")
    suspend fun get(): SettingsEntity?

    @Upsert
    suspend fun upsert(settings: SettingsEntity)
}

@Dao
interface TargetDao {
    @Query("SELECT * FROM targets WHERE id = 1")
    suspend fun get(): TargetEntity?

    @Upsert
    suspend fun upsert(target: TargetEntity)
}
