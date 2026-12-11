package dev.loosewire.lightfare.data

import androidx.room.withTransaction

/**
 * Reads and merges the versioned backup document. Diary rows are additive by primary key:
 * an import creates rows the database does not already hold and leaves the rest untouched.
 * Settings are a single configuration snapshot, so a document's settings replace the local
 * row; the result says so instead of doing it silently.
 */
class BackupRepository(
    private val database: LightfareDatabase,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val entries = database.entryDao()
    private val days = database.dayDao()
    private val customFoods = database.customFoodDao()
    private val barcodes = database.barcodeDao()
    private val water = database.waterDao()
    private val fasts = database.fastDao()
    private val weights = database.weightDao()
    private val skips = database.mealSkipDao()
    private val settings = database.settingsDao()
    private val targets = database.targetDao()
    private val syncMarks = database.syncMarkDao()

    suspend fun snapshot(): BackupDocument {
        val storedSettings = settings.get() ?: SettingsDefaults.settings
        return BackupDocument(
            exportedAt = clock(),
            days = days.all().map { DayBackup(it.date, it.createdAt) },
            entries = entries.all().map { it.toBackup() },
            customFoods = customFoods.all().map { it.toBackup() },
            barcodes = barcodes.all().map {
                BarcodeBackup(it.barcode, it.foodId, it.foodName)
            },
            water = water.all().map {
                WaterBackup(date = it.date, millilitres = it.millilitres, updatedAt = it.updatedAt)
            },
            fasts = fasts.all().map {
                FastBackup(it.id, it.startMillis, it.endMillis, it.presetHours)
            },
            skips = skips.all().map { it.toBackup() },
            settings = storedSettings.toBackup(),
        )
    }

    /** Counts what [import] would add, without writing anything. */
    suspend fun preview(document: BackupDocument): ImportPreview {
        val dailyWater = document.water.dailyWater()
        val existing = Existing(
            entryIds = entries.all().mapTo(HashSet()) { it.id },
            days = days.all().mapTo(HashSet()) { it.date },
            customFoodIds = customFoods.all().mapTo(HashSet()) { it.id },
            barcodes = barcodes.all().mapTo(HashSet()) { it.barcode },
            waterDates = water.all().mapTo(HashSet()) { it.date },
            fastIds = fasts.all().mapTo(HashSet()) { it.id },
            skipKeys = skips.all().mapTo(HashSet()) { it.date to it.meal },
        )
        val counts = ImportCounts(
            entries = document.entries.count { it.id !in existing.entryIds },
            days = document.days.count { it.date !in existing.days },
            customFoods = document.customFoods.count { it.id !in existing.customFoodIds },
            barcodes = document.barcodes.count { it.barcode !in existing.barcodes },
            water = dailyWater.count { it.date !in existing.waterDates },
            fasts = document.fasts.count { it.id !in existing.fastIds },
            skips = document.skips.count { (it.date to it.meal) !in existing.skipKeys },
            settings = document.settings != null,
        )
        return ImportPreview(
            document = document,
            counts = counts.copy(skipped = counts.skippedRows(document, existing)),
        )
    }

    suspend fun import(document: BackupDocument): ImportCounts = database.withTransaction {
        var addedEntries = 0
        document.entries.forEach { entry ->
            if (entries.insertIgnoring(entry.toEntity()) != -1L) addedEntries++
        }
        var addedDays = 0
        document.days.forEach { day ->
            if (days.insert(DayEntity(day.date, day.createdAt)) != -1L) addedDays++
        }
        var addedFoods = 0
        document.customFoods.forEach { food ->
            if (customFoods.insertIgnoring(food.toEntity()) != -1L) addedFoods++
        }
        var addedBarcodes = 0
        document.barcodes.forEach { link ->
            if (barcodes.insertIgnoring(BarcodeEntity(link.barcode, link.foodId, link.foodName)) != -1L) {
                addedBarcodes++
            }
        }
        var addedWater = 0
        document.water.dailyWater().forEach { day ->
            if (water.insertIgnoring(day.toEntity()) != -1L) addedWater++
        }
        var addedFasts = 0
        document.fasts.forEach { fast ->
            if (fasts.insertIgnoring(FastEntity(fast.id, fast.startMillis, fast.endMillis, fast.presetHours)) != -1L) {
                addedFasts++
            }
        }
        var addedSkips = 0
        document.skips.forEach { skip ->
            if (skips.insertIgnoring(skip.toEntity()) != -1L) addedSkips++
        }

        var settingsRestored = false
        document.settings?.let { stored ->
            settings.upsert(stored.toEntity())
            // Targets are derived from settings; drop the cached row so the next read recomputes.
            targets.deleteAll()
            // Fasting off means absent: an imported backup must not leave an invisible open fast.
            if (!stored.fastingEnabled) {
                fasts.active()?.let { active -> fasts.update(active.copy(endMillis = clock())) }
            }
            settingsRestored = true
        }

        val counts = ImportCounts(
            entries = addedEntries,
            days = addedDays,
            customFoods = addedFoods,
            barcodes = addedBarcodes,
            water = addedWater,
            fasts = addedFasts,
            skips = addedSkips,
            settings = settingsRestored,
        )
        val total = document.entries.size + document.days.size + document.customFoods.size +
            document.barcodes.size + document.water.dailyWater().size + document.fasts.size +
            document.skips.size
        counts.copy(skipped = total - counts.added)
    }

    suspend fun clearAll() = database.withTransaction {
        entries.deleteAll()
        days.deleteAll()
        customFoods.deleteAll()
        barcodes.deleteAll()
        water.deleteAll()
        fasts.deleteAll()
        weights.deleteAll()
        skips.deleteAll()
        settings.deleteAll()
        targets.deleteAll()
        // A wipe leaves sync off with no origin: the marks carry both the queue and the config.
        syncMarks.deleteAll()
    }

    private data class Existing(
        val entryIds: Set<Long>,
        val days: Set<String>,
        val customFoodIds: Set<Long>,
        val barcodes: Set<String>,
        val waterDates: Set<String>,
        val fastIds: Set<Long>,
        val skipKeys: Set<Pair<String, String>>,
    )

    private fun ImportCounts.skippedRows(document: BackupDocument, existing: Existing): Int =
        (document.entries.size - entries) +
            (document.days.size - days) +
            (document.customFoods.size - customFoods) +
            (document.barcodes.size - barcodes) +
            (document.water.dailyWater().size - water) +
            (document.fasts.size - fasts) +
            (document.skips.size - skips)
}
