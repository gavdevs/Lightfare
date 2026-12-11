package dev.loosewire.lightfare.data

import dev.loosewire.lightfare.domain.ActivityLevel
import dev.loosewire.lightfare.domain.BodyStats
import dev.loosewire.lightfare.domain.DailyTargets
import dev.loosewire.lightfare.domain.DayKey
import dev.loosewire.lightfare.domain.DayTotals
import dev.loosewire.lightfare.domain.DietPreset
import dev.loosewire.lightfare.domain.FastSpan
import dev.loosewire.lightfare.domain.NutrientAmounts
import dev.loosewire.lightfare.domain.Presets
import dev.loosewire.lightfare.domain.Sex
import dev.loosewire.lightfare.domain.Targets
import dev.loosewire.lightfare.domain.Units
import dev.loosewire.lightfare.domain.Water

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
) {
    private val entries = database.entryDao()
    private val days = database.dayDao()
    private val water = database.waterDao()
    private val fasts = database.fastDao()
    private val weights = database.weightDao()
    private val mealSkips = database.mealSkipDao()
    private val barcodes = database.barcodeDao()
    private val settingsDao = database.settingsDao()
    private val targetDao = database.targetDao()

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

    /** Replaces the day's total. Idempotent, so a wheel that rewrites the same value adds nothing. */
    suspend fun setWaterTotal(date: String, millilitres: Double) {
        val total = if (millilitres.isFinite()) millilitres.coerceAtLeast(0.0) else 0.0
        water.setTotal(WaterEntity(date = date, millilitres = total, updatedAt = clock()))
    }

    /** Today's weigh-in, or null when the day has none. Missing is not zero. */
    suspend fun weightKg(date: String): Double? = weights.kgForDate(date)

    /**
     * Records [date]'s body weight, replacing any earlier weigh-in that day. The latest weight is
     * also the stored body weight the targets are derived from, so settings and home read the new
     * value on their next load. Nothing here touches entries, so calories and macros cannot move.
     */
    suspend fun logWeight(date: String, kilograms: Double) {
        if (!kilograms.isFinite()) return
        weights.set(WeightEntity(date = date, kg = kilograms, createdAt = clock()))
        val current = settings()
        if (current.weightKg != kilograms) saveSettings(current.copy(weightKg = kilograms))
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
            createdAt = clock(),
        )
        val id = entries.insert(entry)
        days.insert(DayEntity(date = date, createdAt = clock()))
        return id
    }

    /** Re-derives the nutrient snapshot from the entry's own mass, never from a display unit. */
    suspend fun updateEntry(
        id: Long,
        quantity: Double,
        unit: Units.ServingUnit,
        grams: Double,
    ) {
        val stored = entries.byId(id) ?: return
        val amounts = if (stored.grams > 0.0) {
            stored.amounts().scaledBy(grams / stored.grams)
        } else {
            stored.amounts()
        }
        entries.update(
            stored.withAmounts(amounts).copy(
                quantity = quantity,
                unit = unit.label,
                grams = grams,
            ),
        )
    }

    suspend fun deleteEntry(id: Long) {
        entries.deleteById(id)
    }

    /** Copies fresh rows into [toDate]; a null [meal] copies the whole day. */
    suspend fun copyEntries(fromDate: String, toDate: String, meal: String?): Int {
        val source = if (meal == null) entries.forDate(fromDate) else entries.forMeal(fromDate, meal)
        if (source.isEmpty()) return 0
        val copies = CopyForward.copies(source, toDate, clock())
        entries.insertAll(copies)
        days.insert(DayEntity(date = toDate, createdAt = clock()))
        return copies.size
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
