package dev.loosewire.lightfare.data

import dev.loosewire.lightfare.domain.NutrientAmounts
import dev.loosewire.lightfare.domain.PushEntry
import dev.loosewire.lightfare.domain.ServerEntry
import dev.loosewire.lightfare.domain.SyncKind
import dev.loosewire.lightfare.domain.SyncMark
import dev.loosewire.lightfare.domain.SyncMeals
import dev.loosewire.lightfare.domain.SyncState
import dev.loosewire.lightfare.domain.SyncTotals
import dev.loosewire.lightfare.domain.toNutrientAmounts
import dev.loosewire.lightfare.domain.toSyncTotals
import java.util.Locale

/**
 * The Room binding's glue: storage strings, entity/domain mark mapping and the two snapshot
 * conversions the push and the pull need. No rules live here; domain/Sync.kt owns those.
 */
internal fun SyncKind.storage(): String = name.lowercase(Locale.US)

internal fun SyncState.storage(): String = name.lowercase(Locale.US)

internal fun SyncMarkEntity.toDomain(): SyncMark = SyncMark(
    ref = ref,
    kind = SyncKind.entries.firstOrNull { it.name.equals(kind, ignoreCase = true) }
        ?: SyncKind.META,
    state = SyncState.entries.firstOrNull { it.name.equals(state, ignoreCase = true) }
        ?: SyncState.SET,
    at = at,
    rowId = rowId,
    value = value,
)

internal fun SyncMark.toEntity(): SyncMarkEntity = SyncMarkEntity(
    ref = ref,
    kind = kind.storage(),
    state = state.storage(),
    at = at,
    rowId = rowId,
    value = value,
)

/** A queued entry as the contract sees it: whole-portion totals, grams-only, a stable source ref. */
internal fun EntryEntity.pushEntry(ref: String, updatedAt: Long): PushEntry = PushEntry(
    ref = ref,
    delete = false,
    updatedAt = updatedAt,
    date = date,
    meal = SyncMeals.toWire(meal) ?: meal.lowercase(Locale.US),
    name = name,
    grams = grams,
    sourceRef = foodId?.toString() ?: remoteFoodId,
    totals = amounts().toSyncTotals(),
)

internal fun ServerEntry.toEntryEntity(): EntryEntity? {
    val meal = SyncMeals.fromWire(meal) ?: return null
    return EntryEntity(
        date = date,
        meal = meal,
        foodId = null,
        remoteFoodId = null,
        name = name,
        grams = grams,
        quantity = grams,
        unit = "GRAM",
        servingGrams = 100.0,
        energyKcal = null,
        proteinG = null,
        fatG = null,
        saturatedFatG = null,
        carbohydrateG = null,
        fibreG = null,
        sugarsG = null,
        sodiumMg = null,
        potassiumMg = null,
        calciumMg = null,
        ironMg = null,
        magnesiumMg = null,
        zincMg = null,
        vitaminAMcg = null,
        vitaminCMg = null,
        vitaminDMcg = null,
        vitaminB12Mcg = null,
        folateMcg = null,
        // Derived once from the server's totals and grams, so the row can be re-portioned here.
        per100gJson = vectorJson(),
        createdAt = updatedAt,
    ).withAmounts(totals?.toNutrientAmounts() ?: NutrientAmounts())
}

/** Adopting the server's row keeps the local id, so any later mark still points at the row. */
internal fun EntryEntity.adopt(entry: ServerEntry): EntryEntity = copy(
    meal = SyncMeals.fromWire(entry.meal) ?: meal,
    name = entry.name,
    grams = entry.grams,
    quantity = entry.grams,
    unit = "GRAM",
    servingGrams = 100.0,
    foodId = null,
    remoteFoodId = null,
    // The server's write is a new portion, so the vector is derived again from its own totals.
    per100gJson = entry.vectorJson(),
    createdAt = entry.updatedAt,
).withAmounts(entry.totals?.toNutrientAmounts() ?: NutrientAmounts())

internal fun SyncTotals.toTargetEntity(now: Long): TargetEntity? {
    val kcal = kcal ?: return null
    val protein = proteinG ?: return null
    val carbs = carbsG ?: return null
    val fat = fatG ?: return null
    return TargetEntity(
        kcal = kcal,
        proteinG = protein,
        carbohydrateG = carbs,
        fatG = fat,
        netCarbCeilingG = netCarbCeilingG,
        computedAt = now,
    )
}
