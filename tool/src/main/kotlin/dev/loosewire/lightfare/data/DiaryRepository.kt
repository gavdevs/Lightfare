package dev.loosewire.lightfare.data

import androidx.room.withTransaction
import dev.loosewire.lightfare.domain.ActivityLevel
import dev.loosewire.lightfare.domain.AdoptedRow
import dev.loosewire.lightfare.domain.BodyStats
import dev.loosewire.lightfare.domain.DailyTargets
import dev.loosewire.lightfare.domain.DayKey
import dev.loosewire.lightfare.domain.DayTotals
import dev.loosewire.lightfare.domain.DietPreset
import dev.loosewire.lightfare.domain.FastSpan
import dev.loosewire.lightfare.domain.LocalEntry
import dev.loosewire.lightfare.domain.NutrientAmounts
import dev.loosewire.lightfare.domain.PendingBatch
import dev.loosewire.lightfare.domain.Presets
import dev.loosewire.lightfare.domain.PushEntry
import dev.loosewire.lightfare.domain.PushResult
import dev.loosewire.lightfare.domain.ServerDay
import dev.loosewire.lightfare.domain.ServerState
import dev.loosewire.lightfare.domain.Sex
import dev.loosewire.lightfare.domain.SyncConfig
import dev.loosewire.lightfare.domain.SyncEngine
import dev.loosewire.lightfare.domain.SyncFailureKind
import dev.loosewire.lightfare.domain.SyncKind
import dev.loosewire.lightfare.domain.SyncMark
import dev.loosewire.lightfare.domain.SyncQueue
import dev.loosewire.lightfare.domain.SyncReconcile
import dev.loosewire.lightfare.domain.SyncRefs
import dev.loosewire.lightfare.domain.SyncState
import dev.loosewire.lightfare.domain.SyncStatusLine
import dev.loosewire.lightfare.domain.SyncStatusView
import dev.loosewire.lightfare.domain.SyncStore
import dev.loosewire.lightfare.domain.Targets
import dev.loosewire.lightfare.domain.Units
import dev.loosewire.lightfare.domain.Water
import dev.loosewire.lightfare.domain.WeightLog
import dev.loosewire.lightfare.domain.WeightWrite
import dev.loosewire.lightfare.domain.WaterWrite

object SettingsDefaults {
    val settings = SettingsEntity(
        unitSystem = "METRIC",
        heightCm = 178.0,
        weightKg = 75.0,
        age = 30,
        sex = "MALE",
        activity = "MODERATE",
        goalWeightKg = 70.0,
        goalRateKgPerWeek = -0.25,
        dietPreset = "BALANCED",
        waterGoalMl = 2500.0,
        waterContainerMl = Water.DEFAULT_CONTAINER_ML,
        fastingPresetHours = 16,
        defaultUnit = "SERVING",
        updatedAt = 0,
    )
}

fun SettingsEntity.unitSystem(): Units.UnitSystem =
    if (unitSystem.equals("IMPERIAL", ignoreCase = true)) Units.UnitSystem.IMPERIAL else Units.UnitSystem.METRIC

fun SettingsEntity.bodyStats(): BodyStats = BodyStats(
    heightCm = heightCm,
    weightKg = weightKg,
    age = age,
    sex = if (sex.equals("FEMALE", ignoreCase = true)) Sex.FEMALE else Sex.MALE,
    activity = ActivityLevel.entries.firstOrNull { it.name.equals(activity, ignoreCase = true) }
        ?: ActivityLevel.MODERATE,
)

fun SettingsEntity.dietPreset(): DietPreset =
    DietPreset.entries.firstOrNull { it.name.equals(dietPreset, ignoreCase = true) }
        ?: DietPreset.BALANCED

fun SettingsEntity.defaultEntryUnit(): Units.ServingUnit =
    if (defaultUnit.equals("GRAM", ignoreCase = true)) Units.ServingUnit.GRAM else Units.ServingUnit.SERVING

data class CopyDay(val date: String, val items: Int, val kcal: Double)

class DiaryRepository(
    private val database: LightfareDatabase,
    private val clock: () -> Long = System::currentTimeMillis,
    private val alerts: FastAlerts = FastAlerts(null),
) : SyncStore {
    private val entries = database.entryDao()
    private val days = database.dayDao()
    private val water = database.waterDao()
    private val fasts = database.fastDao()
    private val weights = database.weightDao()
    private val mealSkips = database.mealSkipDao()
    private val barcodes = database.barcodeDao()
    private val settingsDao = database.settingsDao()
    private val targetDao = database.targetDao()
    private val syncMarks = database.syncMarkDao()

    suspend fun settings(): SettingsEntity {
        val stored = settingsDao.get()
        if (stored != null) {
            FastingFeature.set(stored.fastingFeatureOn)
            ensureTarget(stored)
            return stored
        }
        val created = SettingsDefaults.settings.copy(updatedAt = clock())
        settingsDao.upsert(created)
        FastingFeature.set(created.fastingFeatureOn)
        ensureTarget(created)
        return created
    }

    /**
     * Saves the whole settings snapshot and keeps a running fast consistent with it. The alarm
     * switch only governs the scheduled window alert: turning it off cancels the pending alert and
     * leaves the fast running, and turning it on schedules the alert from the fast's real start.
     * A new window retimes the open fast. Turning the whole feature off cancels the alert and
     * leaves nothing rescheduled until it is on again; turning it back on restores the schedule.
     */
    suspend fun saveSettings(settings: SettingsEntity): SettingsEntity {
        val previous = settingsDao.get()
        val updated = settings.copy(id = 1, updatedAt = clock())
        settingsDao.upsert(updated)
        FastingFeature.set(updated.fastingFeatureOn)
        targetDao.upsert(targetsFor(updated))
        // A settings change returns the app to locally computed targets, never a mixed set.
        syncMarks.delete(SyncRefs.TARGETS)

        val active = fasts.active()
        if (active != null && previous != null) {
            val alarmChanged = previous.fastingEnabled != updated.fastingEnabled
            val windowChanged = previous.fastingPresetHours != updated.fastingPresetHours
            val featureChanged = previous.fastingFeatureOn != updated.fastingFeatureOn
            val current = if (windowChanged) {
                active.copy(presetHours = updated.fastingPresetHours)
                    .also { fasts.update(it) }
            } else {
                active
            }
            if (alarmChanged || windowChanged || featureChanged) {
                alerts.cancel(current.id)
                if (updated.fastingEnabled && updated.fastingFeatureOn) alerts.schedule(current)
            }
        }
        return updated
    }

    suspend fun targets(): DailyTargets {
        settings()
        val stored = targetDao.get() ?: targetsFor(settingsDao.get() ?: SettingsDefaults.settings).also {
            targetDao.upsert(it)
        }
        return DailyTargets(
            kcal = stored.kcal,
            proteinG = stored.proteinG,
            carbohydrateG = stored.carbohydrateG,
            fatG = stored.fatG,
            netCarbCeilingG = stored.netCarbCeilingG,
        )
    }

    suspend fun entries(date: String): List<EntryEntity> = entries.forDate(date)

    suspend fun entries(date: String, meal: String): List<EntryEntity> = entries.forMeal(date, meal)

    suspend fun entry(id: Long): EntryEntity? = entries.byId(id)

    /** Meals deliberately skipped on [date]; an absent meal is not skipped, it is unlogged. */
    suspend fun skippedMeals(date: String): Set<String> = mealSkips.mealsForDate(date).toSet()

    suspend fun skipMeal(date: String, meal: String) {
        mealSkips.insertIgnoring(MealSkipEntity(date = date, meal = meal, createdAt = clock()))
    }

    suspend fun unskipMeal(date: String, meal: String) {
        mealSkips.delete(date, meal)
    }

    suspend fun totals(date: String): NutrientAmounts =
        DayTotals.sum(entries(date).map { it.amounts() })

    /**
     * Daily kcal for the requested days. A day with no entries is absent (null), so a sparkline
     * can draw a gap instead of a zero.
     */
    suspend fun kcalByDay(dates: List<String>): Map<String, Double?> =
        dates.associateWith { date ->
            val dayEntries = entries(date)
            if (dayEntries.isEmpty()) null else DayTotals.sum(dayEntries.map { it.amounts() }).energyKcal
        }

    suspend fun waterMillilitres(date: String): Double = water.totalForDate(date) ?: 0.0

    /** Replaces the day's total. Idempotent, so a control that rewrites the same value adds nothing. */
    suspend fun setWaterTotal(date: String, millilitres: Double) {
        val total = if (millilitres.isFinite()) millilitres.coerceAtLeast(0.0) else 0.0
        val now = clock()
        database.withTransaction {
            water.setTotal(WaterEntity(date = date, millilitres = total, updatedAt = now))
            syncMarks.upsert(
                SyncMark(SyncRefs.water(date), SyncKind.WATER, SyncState.QUEUED, now, null)
                    .toEntity(),
            )
        }
    }

    /** The weigh-in stored for [date], or null when the day has none. Missing is not zero. */
    suspend fun weightKg(date: String): Double? = weights.kgForDate(date)

    /**
     * Records [date]'s body weight, replacing any earlier weigh-in that day. The stored body weight
     * the targets are derived from is the latest-dated weigh-in, so saving a past day never rolls
     * it back. Nothing here touches entries, so calories and macros cannot move.
     */
    suspend fun logWeight(date: String, kilograms: Double) {
        if (!kilograms.isFinite()) return
        val now = clock()
        val latest = database.withTransaction {
            weights.set(WeightEntity(date = date, kg = kilograms, createdAt = now))
            syncMarks.upsert(
                SyncMark(SyncRefs.weight(date), SyncKind.WEIGHT, SyncState.QUEUED, now, null)
                    .toEntity(),
            )
            WeightLog.latestKg(weights.all().map { it.date to it.kg })
        } ?: kilograms
        val current = settings()
        if (current.weightKg != latest) saveSettings(current.copy(weightKg = latest))
    }

    suspend fun activeFastEntity(): FastEntity? = fasts.active()

    /** Completed fasts, newest first; the page reads the last seven for its numbers and chart. */
    suspend fun recentCompletedFasts(limit: Int = 7): List<FastSpan> =
        fasts.recentlyCompleted(limit).mapNotNull { fast ->
            fast.endMillis?.let { end -> FastSpan(startMillis = fast.startMillis, endMillis = end) }
        }

    suspend fun startFast(presetHours: Int): FastEntity {
        val active = fasts.active()
        if (active != null) return active
        val created = FastEntity(startMillis = clock(), endMillis = null, presetHours = presetHours)
        val stored = created.copy(id = fasts.insert(created))
        val current = settings()
        if (current.fastingEnabled && current.fastingFeatureOn) alerts.schedule(stored)
        return stored
    }

    suspend fun stopFast() {
        val active = fasts.active() ?: return
        fasts.update(active.copy(endMillis = clock()))
        alerts.cancel(active.id)
    }

    /** Whether a completion alert can actually reach the user; fasting works either way. */
    fun alertsAvailable(): Boolean = alerts.canAlert()

    suspend fun log(
        choice: FoodChoice,
        date: String,
        meal: String,
        quantity: Double,
        unit: Units.ServingUnit,
        gramsOverride: Double? = null,
    ): Long {
        val grams = gramsOverride ?: unit.gramsFor(quantity, choice.servingGrams)
        val amounts = choice.per100g.forGrams(grams)
        val createdAt = clock()
        val entry = EntryEntity(
            date = date,
            meal = meal,
            foodId = choice.foodId,
            remoteFoodId = choice.remoteId,
            name = choice.name,
            grams = grams,
            quantity = quantity,
            unit = unit.label,
            servingGrams = choice.servingGrams,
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
        return database.withTransaction {
            val id = entries.insert(entry)
            days.insert(DayEntity(date = date, createdAt = createdAt))
            syncMarks.upsert(
                SyncMark(
                    ref = SyncRefs.newEntryRef(),
                    kind = SyncKind.ENTRY,
                    state = SyncState.QUEUED,
                    at = createdAt,
                    rowId = id,
                ).toEntity(),
            )
            id
        }
    }

    /**
     * Re-derives the nutrient snapshot from the entry's own mass, never from a display unit. A row
     * that carries a stored per-100 g vector is re-portioned from that vector, so an adopted row's
     * numbers are the server's numbers times the new grams and never a chain of ratios.
     */
    suspend fun updateEntry(
        id: Long,
        quantity: Double,
        unit: Units.ServingUnit,
        grams: Double,
    ) {
        database.withTransaction {
            val stored = entries.byId(id) ?: return@withTransaction
            val vector = stored.per100g()
            val amounts = when {
                vector != null && grams > 0.0 -> AdoptedRow.totals(vector, grams)
                stored.grams > 0.0 -> stored.amounts().scaledBy(grams / stored.grams)
                else -> stored.amounts()
            }
            entries.update(
                stored.withAmounts(amounts).copy(
                    quantity = quantity,
                    unit = unit.label,
                    grams = grams,
                ),
            )
            val existing = syncMarks.byRowId(id)?.toDomain()
            val ref = SyncRefs.forEdit(existing, id, stored.createdAt)
            val now = clock()
            syncMarks.upsert(
                SyncMark(
                    ref = ref,
                    kind = SyncKind.ENTRY,
                    state = SyncQueue.edited(),
                    at = now,
                    rowId = id,
                ).toEntity(),
            )
            // The edit is the retry: a rejected row's reason no longer applies.
            syncMarks.delete(SyncRefs.rejection(ref))
        }
    }

    suspend fun deleteEntry(id: Long) {
        database.withTransaction {
            entries.byId(id) ?: return@withTransaction
            val mark = syncMarks.byRowId(id)?.toDomain()
            when (mark?.state) {
                null -> Unit
                SyncState.QUEUED, SyncState.REJECTED -> {
                    syncMarks.delete(mark.ref)
                    syncMarks.delete(SyncRefs.rejection(mark.ref))
                }
                else -> {
                    // Reached the server once: it needs a tombstone or the row would linger there.
                    syncMarks.delete(SyncRefs.rejection(mark.ref))
                    syncMarks.upsert(
                        SyncMark(
                            ref = mark.ref,
                            kind = SyncKind.ENTRY,
                            state = SyncState.TOMBSTONE,
                            at = clock(),
                            rowId = null,
                        ).toEntity(),
                    )
                }
            }
            entries.deleteById(id)
        }
    }

    /** Copies fresh rows into [toDate]; a null [meal] copies the whole day. */
    suspend fun copyEntries(fromDate: String, toDate: String, meal: String?): Int {
        val source = if (meal == null) entries.forDate(fromDate) else entries.forMeal(fromDate, meal)
        if (source.isEmpty()) return 0
        val now = clock()
        return database.withTransaction {
            val copies = CopyForward.copies(source, toDate, now)
            val ids = entries.insertAll(copies)
            days.insert(DayEntity(date = toDate, createdAt = now))
            ids.forEachIndexed { index, id ->
                syncMarks.upsert(
                    SyncMark(
                        ref = SyncRefs.newEntryRef(),
                        kind = SyncKind.ENTRY,
                        state = SyncState.QUEUED,
                        at = copies[index].createdAt,
                        rowId = id,
                    ).toEntity(),
                )
            }
            copies.size
        }
    }

    suspend fun copyableDays(before: String): List<CopyDay> =
        entries.datesBefore(before).map { date ->
            val dayEntries = entries.forDate(date)
            CopyDay(
                date = date,
                items = dayEntries.size,
                kcal = dayEntries.sumOf { it.energyKcal ?: 0.0 },
            )
        }

    suspend fun barcode(code: String): BarcodeEntity? = barcodes.byBarcode(code)

    suspend fun linkBarcode(code: String, foodId: Long, foodName: String) {
        barcodes.upsert(
            BarcodeEntity(barcode = code, foodId = foodId, foodName = foodName),
        )
    }

    suspend fun saveFastPreset(hours: Int) {
        saveSettings(settings().copy(fastingPresetHours = hours))
    }

    /** The page's alarm row: whether the window completion alert is scheduled. */
    suspend fun setFastAlarm(enabled: Boolean) {
        saveSettings(settings().copy(fastingEnabled = enabled))
    }

    /** The Settings row's ON: the only path that lets a search leave the phone. */
    suspend fun setFatSecretEnabled(enabled: Boolean) {
        saveSettings(settings().copy(fatSecretEnabled = enabled))
    }

    // --- sync ---

    suspend fun syncOrigin(): String? = config().origin

    suspend fun saveSyncOrigin(origin: String) {
        putMeta(SyncRefs.ORIGIN, origin)
    }

    suspend fun syncEnabled(): Boolean = config().enabled

    suspend fun saveSyncEnabled(enabled: Boolean) {
        putMeta(SyncRefs.ENABLED, if (enabled) "1" else "0")
    }

    suspend fun syncToken(): String? = config().token

    suspend fun saveSyncToken(token: String?) {
        if (token.isNullOrBlank()) {
            syncMarks.delete(SyncRefs.TOKEN)
        } else {
            putMeta(SyncRefs.TOKEN, token.trim())
        }
    }

    suspend fun syncTargetsFromServer(): Boolean =
        syncMarks.get(SyncRefs.TARGETS)?.value == "server"

    suspend fun syncLastAttemptAt(): Long? = syncMarks.get(SyncRefs.ATTEMPT)?.at

    suspend fun syncStatusLine(now: Long): String = status(now)

    suspend fun syncEngine(clock: () -> Long = System::currentTimeMillis): SyncEngine =
        SyncEngine.forStore(this, clock)

    override suspend fun config(): SyncConfig = configOf(syncMarks.all().map { it.toDomain() })

    private fun configOf(marks: List<SyncMark>): SyncConfig {
        val byRef = marks.associateBy { it.ref }
        val enabled = byRef[SyncRefs.ENABLED]?.value
        return SyncConfig(
            origin = byRef[SyncRefs.ORIGIN]?.value?.trim()?.takeIf { it.isNotEmpty() },
            enabled = enabled == "1" || enabled.equals("true", ignoreCase = true),
            token = byRef[SyncRefs.TOKEN]?.value?.takeIf { it.isNotBlank() },
        )
    }

    /**
     * A weight mark whose row is gone cannot be sent, so it is deleted before the queue is read.
     * The returned marks exclude it, which keeps the counts and the batch in step.
     */
    private suspend fun liveMarks(marks: List<SyncMark>, storedDates: Set<String>): List<SyncMark> {
        val orphans = SyncQueue.orphanWeightRefs(marks, storedDates)
        if (orphans.isNotEmpty()) orphans.forEach { syncMarks.delete(it) }
        return if (orphans.isEmpty()) marks else marks.filterNot { it.ref in orphans }
    }

    override suspend fun pendingBatch(limit: Int): PendingBatch {
        val storedWeights = weights.all()
        val marks = liveMarks(syncMarks.all().map { it.toDomain() }, storedWeights.map { it.date }.toSet())
        val pending = SyncQueue.pending(marks)
            .sortedWith(compareBy({ it.at }, { it.ref }))
        val batchEntries = mutableListOf<PushEntry>()
        val batchWater = mutableListOf<WaterWrite>()
        val batchWeights = mutableListOf<WeightWrite>()
        var used = 0
        for (mark in pending) {
            if (used >= limit) break
            when (mark.kind) {
                SyncKind.ENTRY -> {
                    if (mark.state == SyncState.TOMBSTONE) {
                        batchEntries += PushEntry(
                            ref = mark.ref,
                            delete = true,
                            updatedAt = mark.at,
                            date = "",
                            meal = "",
                            name = "",
                            grams = 0.0,
                            sourceRef = null,
                            totals = null,
                        )
                    } else {
                        val entry = mark.rowId?.let { entries.byId(it) } ?: continue
                        batchEntries += entry.pushEntry(mark.ref, mark.at)
                    }
                    used++
                }
                SyncKind.WATER -> {
                    val date = mark.ref.removePrefix("water:")
                    val total = water.totalForDate(date) ?: continue
                    batchWater += WaterWrite(date = date, ml = total, updatedAt = mark.at)
                    used++
                }
                SyncKind.WEIGHT -> {
                    val date = mark.ref.removePrefix("weight:")
                    val kg = weights.kgForDate(date) ?: continue
                    batchWeights += WeightWrite(date = date, kg = kg, updatedAt = mark.at)
                    used++
                }
                SyncKind.META -> Unit
            }
        }
        if (used < limit) {
            // Rows that predate sync have no mark yet: their derived ref is written when pushed.
            val backfill = syncMarks.unmarkedEntries(limit - used)
            backfill.forEach { entry ->
                batchEntries += entry.pushEntry(
                    SyncRefs.derived(entry.id, entry.createdAt),
                    entry.createdAt,
                )
            }
            used += backfill.size
        }
        if (used < limit) {
            // Weigh-ins that predate sync share the leftover budget, oldest first.
            val byDate = storedWeights.associateBy { it.date }
            SyncQueue.unmarkedWeights(storedWeights.map { it.date }, marks, limit - used)
                .forEach { date ->
                    val row = byDate[date] ?: return@forEach
                    batchWeights += WeightWrite(date = date, kg = row.kg, updatedAt = row.createdAt)
                }
        }
        return PendingBatch(batchEntries, batchWater, batchWeights)
    }

    override suspend fun pendingCount(): Int {
        val storedDates = weights.all().map { it.date }.toSet()
        val marks = liveMarks(syncMarks.all().map { it.toDomain() }, storedDates)
        return SyncQueue.pending(marks).size +
            syncMarks.unmarkedEntryCount() +
            SyncQueue.unmarkedWeights(storedDates.toList(), marks, Int.MAX_VALUE).size
    }

    override suspend fun status(now: Long): String {
        val storedDates = weights.all().map { it.date }.toSet()
        val marks = liveMarks(syncMarks.all().map { it.toDomain() }, storedDates)
        val config = configOf(marks)
        val pending = SyncQueue.pending(marks).size +
            syncMarks.unmarkedEntryCount() +
            SyncQueue.unmarkedWeights(storedDates.toList(), marks, Int.MAX_VALUE).size
        val success = marks.firstOrNull { it.ref == SyncRefs.SUCCESS }?.value
        val failure = marks.firstOrNull { it.ref == SyncRefs.FAILURE }?.value
        val rejected = marks.filter { it.state == SyncState.REJECTED }
            .sortedWith(compareBy({ it.at }, { it.ref }))
        val firstReason = rejected.firstOrNull()?.let { mark ->
            marks.firstOrNull { it.ref == SyncRefs.rejection(mark.ref) }?.value
        }
        return SyncStatusLine.of(
            SyncStatusView(
                enabled = config.enabled,
                origin = config.origin,
                pending = pending,
                lastSuccessDay = success,
                failure = failure,
                rejectedCount = rejected.size,
                firstRejectionReason = firstReason,
            ),
        )
    }

    override suspend fun applyPush(batch: PendingBatch, result: PushResult, now: Long) {
        database.withTransaction {
            val carried = batch.entries.associateBy { it.ref }
            (result.accepted + result.stale).distinct().forEach { ref ->
                val pushed = carried[ref] ?: return@forEach
                val existing = syncMarks.get(ref)?.toDomain()
                syncMarks.upsert(
                    SyncMark(
                        ref = ref,
                        kind = SyncKind.ENTRY,
                        state = SyncState.PUSHED,
                        at = existing?.at ?: pushed.updatedAt,
                        rowId = existing?.rowId ?: derivedRowId(ref),
                    ).toEntity(),
                )
            }

            val deleted = result.deleted.toSet()
            carried.values.filter { it.delete && it.ref in deleted }.forEach { entry ->
                val existing = syncMarks.get(entry.ref)?.toDomain()
                val state = if (existing?.state == SyncState.TOMBSTONE) {
                    SyncState.TOMBSTONE_PUSHED
                } else {
                    SyncState.PUSHED
                }
                syncMarks.upsert(
                    SyncMark(
                        ref = entry.ref,
                        kind = SyncKind.ENTRY,
                        state = state,
                        at = if (state == SyncState.TOMBSTONE_PUSHED) now else existing?.at ?: now,
                        rowId = if (state == SyncState.TOMBSTONE_PUSHED) null else existing?.rowId,
                    ).toEntity(),
                )
            }

            val waterDates = result.water.toSet()
            batch.water.filter { it.date in waterDates }.forEach { write ->
                val ref = SyncRefs.water(write.date)
                val existing = syncMarks.get(ref)?.toDomain()
                syncMarks.upsert(
                    SyncMark(
                        ref = ref,
                        kind = SyncKind.WATER,
                        state = SyncState.PUSHED,
                        at = existing?.at ?: write.updatedAt,
                        rowId = null,
                    ).toEntity(),
                )
            }

            val weightDates = result.weights.toSet()
            batch.weights.filter { it.date in weightDates }.forEach { write ->
                val ref = SyncRefs.weight(write.date)
                val existing = syncMarks.get(ref)?.toDomain()
                syncMarks.upsert(
                    SyncMark(
                        ref = ref,
                        kind = SyncKind.WEIGHT,
                        state = SyncState.PUSHED,
                        at = existing?.at ?: write.updatedAt,
                        rowId = null,
                    ).toEntity(),
                )
            }

            result.rejected.forEach { rejection ->
                if (rejection.ref !in carried) return@forEach
                val existing = syncMarks.get(rejection.ref)?.toDomain()
                syncMarks.upsert(
                    SyncMark(
                        ref = rejection.ref,
                        kind = SyncKind.ENTRY,
                        state = SyncState.REJECTED,
                        at = existing?.at ?: now,
                        rowId = existing?.rowId ?: derivedRowId(rejection.ref),
                    ).toEntity(),
                )
                syncMarks.upsert(
                    SyncMark(
                        ref = SyncRefs.rejection(rejection.ref),
                        kind = SyncKind.META,
                        state = SyncState.SET,
                        at = now,
                        rowId = null,
                        value = rejection.reason,
                    ).toEntity(),
                )
            }
        }
    }

    override suspend fun applyDays(days: List<ServerDay>, now: Long) {
        database.withTransaction {
            val allMarks = syncMarks.all().map { it.toDomain() }
            val marksByRow = allMarks.filter { it.rowId != null }.associateBy { it.rowId }
            days.forEach { day ->
                val local = entries.forDate(day.date).map { entry ->
                    val mark = marksByRow[entry.id]
                    LocalEntry(
                        id = entry.id,
                        ref = mark?.ref ?: SyncRefs.derived(entry.id, entry.createdAt),
                        updatedAt = mark?.at ?: entry.createdAt,
                        // A rejection is local too: the server must not replace what will be edited.
                        queued = mark == null ||
                            mark.state == SyncState.QUEUED ||
                            mark.state == SyncState.TOMBSTONE ||
                            mark.state == SyncState.REJECTED,
                    )
                }
                val decision = SyncReconcile.decide(local, day, allMarks)
                // A pulled entry must leave the same day row `log` writes; a duplicate is ignored.
                var wroteDay = false
                decision.insert.forEach { server ->
                    val entity = server.toEntryEntity() ?: return@forEach
                    val id = entries.insert(entity)
                    wroteDay = true
                    syncMarks.upsert(
                        SyncMark(
                            ref = server.ref,
                            kind = SyncKind.ENTRY,
                            state = SyncState.PUSHED,
                            at = server.updatedAt,
                            rowId = id,
                        ).toEntity(),
                    )
                }
                decision.adopt.forEach { (id, server) ->
                    val stored = entries.byId(id) ?: return@forEach
                    entries.update(stored.adopt(server))
                    wroteDay = true
                    syncMarks.upsert(
                        SyncMark(
                            ref = server.ref,
                            kind = SyncKind.ENTRY,
                            state = SyncState.PUSHED,
                            at = server.updatedAt,
                            rowId = id,
                        ).toEntity(),
                    )
                }
                if (wroteDay) {
                    this@DiaryRepository.days.insert(DayEntity(date = day.date, createdAt = now))
                }
                decision.deleteIds.forEach { id ->
                    syncMarks.byRowId(id)?.let { syncMarks.delete(it.ref) }
                    entries.deleteById(id)
                }
                decision.waterAdopt?.let { ml ->
                    water.setTotal(WaterEntity(date = day.date, millilitres = ml, updatedAt = now))
                    syncMarks.upsert(
                        SyncMark(
                            ref = SyncRefs.water(day.date),
                            kind = SyncKind.WATER,
                            state = SyncState.PUSHED,
                            at = now,
                            rowId = null,
                        ).toEntity(),
                    )
                }
                decision.weightAdopt?.let { kg ->
                    weights.set(WeightEntity(date = day.date, kg = kg, createdAt = now))
                    syncMarks.upsert(
                        SyncMark(
                            ref = SyncRefs.weight(day.date),
                            kind = SyncKind.WEIGHT,
                            state = SyncState.PUSHED,
                            at = now,
                            rowId = null,
                        ).toEntity(),
                    )
                }
            }
        }
    }

    override suspend fun applyState(state: ServerState, now: Long) {
        database.withTransaction {
            val targets = state.targets?.toTargetEntity(now)
            if (targets != null) {
                targetDao.upsert(targets)
                syncMarks.upsert(
                    SyncMark(
                        ref = SyncRefs.TARGETS,
                        kind = SyncKind.META,
                        state = SyncState.SET,
                        at = now,
                        rowId = null,
                        value = "server",
                    ).toEntity(),
                )
            } else {
                val local = settingsDao.get() ?: SettingsDefaults.settings
                targetDao.upsert(targetsFor(local))
                syncMarks.delete(SyncRefs.TARGETS)
            }
        }
    }

    override suspend fun pruneTombstones(now: Long) {
        val tombstones = SyncQueue.prunable(syncMarks.all().map { it.toDomain() }, now)
        tombstones.forEach { syncMarks.delete(it.ref) }
    }

    override suspend fun recordAttempt(
        outcome: SyncFailureKind?,
        today: String,
        protocol: Int?,
        now: Long,
    ) {
        database.withTransaction {
            putMeta(SyncRefs.ATTEMPT, protocol?.toString(), now)
            if (outcome == null) {
                putMeta(SyncRefs.SUCCESS, today, now)
                syncMarks.delete(SyncRefs.FAILURE)
            } else {
                putMeta(SyncRefs.FAILURE, failureValue(outcome), now)
            }
        }
    }

    private fun failureValue(failure: SyncFailureKind): String = when (failure) {
        SyncFailureKind.Unreachable -> "unreachable"
        SyncFailureKind.TokenRefused -> "token_refused"
        SyncFailureKind.NoHistory -> "no_history"
        is SyncFailureKind.Protocol -> "protocol:${failure.reported}"
        is SyncFailureKind.Rejected -> "rejected:${failure.ref}"
    }

    private fun derivedRowId(ref: String): Long? =
        if (ref.startsWith("lf:")) {
            ref.removePrefix("lf:").substringBefore(':').toLongOrNull()
        } else {
            null
        }

    private suspend fun putMeta(ref: String, value: String?, at: Long = clock()) {
        syncMarks.upsert(
            SyncMark(
                ref = ref,
                kind = SyncKind.META,
                state = SyncState.SET,
                at = at,
                rowId = null,
                value = value,
            ).toEntity(),
        )
    }

    fun today(): String = DayKey.today()

    private suspend fun ensureTarget(settings: SettingsEntity) {
        if (targetDao.get() == null) targetDao.upsert(targetsFor(settings))
    }

    private fun targetsFor(settings: SettingsEntity): TargetEntity {
        val daily = Targets.daily(
            stats = settings.bodyStats(),
            weeklyRateKg = settings.goalRateKgPerWeek,
            preset = settings.dietPreset(),
        )
        return TargetEntity(
            kcal = daily.kcal,
            proteinG = daily.proteinG,
            carbohydrateG = daily.carbohydrateG,
            fatG = daily.fatG,
            netCarbCeilingG = Presets.effectiveCeiling(settings.netCarbCeilingG, settings.dietPreset()),
            computedAt = clock(),
        )
    }
}
