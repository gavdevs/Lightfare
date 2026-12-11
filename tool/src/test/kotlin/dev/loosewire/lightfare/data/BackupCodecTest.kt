package dev.loosewire.lightfare.data

import dev.loosewire.lightfare.domain.Presets
import dev.loosewire.lightfare.domain.Water
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackupCodecTest {
    private val document = BackupDocument(
        exportedAt = 1_700_000_000_000L,
        days = listOf(DayBackup("2026-12-08", 1L), DayBackup("2026-12-09", 2L)),
        entries = listOf(
            EntryBackup(
                id = 7,
                date = "2026-12-09",
                meal = "LUNCH",
                foodId = 12_345,
                name = "Banana",
                grams = 118.0,
                quantity = 1.0,
                unit = "serving",
                servingGrams = 118.0,
                nutrients = NutrientBackup(
                    energyKcal = 105.0,
                    proteinG = 1.3,
                    carbohydrateG = 27.0,
                    fibreG = 3.1,
                    vitaminDMcg = null,
                ),
                createdAt = 9L,
            ),
        ),
        customFoods = listOf(
            CustomFoodBackup(
                id = 3,
                name = "Home soup",
                servingGrams = 300.0,
                servingLabel = "bowl",
                nutrients = NutrientBackup(energyKcal = 220.0, sodiumMg = 610.0),
                createdAt = 10L,
            ),
        ),
        barcodes = listOf(BarcodeBackup("0123456789012", 12_345, "Banana")),
        water = listOf(WaterBackup(date = "2026-12-09", millilitres = 500.0, updatedAt = 11L)),
        fasts = listOf(FastBackup(1, 1_000L, 2_000L, 16), FastBackup(2, 3_000L, null, 18)),
        skips = listOf(MealSkipBackup("2026-12-09", "LUNCH", 13L)),
        settings = SettingsBackup(
            unitSystem = "IMPERIAL",
            heightCm = 178.0,
            weightKg = 75.0,
            age = 30,
            sex = "MALE",
            activity = "MODERATE",
            goalWeightKg = 70.0,
            goalRateKgPerWeek = -0.25,
            dietPreset = "KETO",
            waterGoalMl = 2500.0,
            fastingPresetHours = 18,
            defaultUnit = "GRAM",
            updatedAt = 12L,
            fastingEnabled = true,
            netCarbCeilingG = 45.0,
            fatSecretEnabled = true,
            fastingFeatureOn = false,
        ),
    )

    @Test
    fun roundTripKeepsEveryFieldAndUnknownNutrients() {
        val decoded = BackupCodec.decode(BackupCodec.encode(document))
        assertEquals(document, decoded)
        assertNull(decoded.entries.single().nutrients.vitaminDMcg)
        assertNull(decoded.fasts.last().endMillis)
    }

    @Test
    fun entityMappingPreservesNullsAndIdentity() {
        val entry = document.entries.single().toEntity()
        assertEquals(7L, entry.id)
        assertEquals(105.0, entry.energyKcal)
        assertNull(entry.vitaminDMcg)
        assertEquals(document.entries.single(), entry.toBackup())

        val food = document.customFoods.single().toEntity()
        assertEquals(610.0, food.sodiumMg)
        assertNull(food.fibreG)
        assertEquals(document.customFoods.single(), food.toBackup())

        val settings = document.settings!!.toEntity()
        assertEquals("GRAM", settings.defaultUnit)
        assertTrue(settings.fastingEnabled)
        assertEquals(45.0, settings.netCarbCeilingG)
        assertTrue(settings.fatSecretEnabled)
        assertFalse(settings.fastingFeatureOn)
        assertEquals(document.settings, settings.toBackup())

        val skip = document.skips.single().toEntity()
        assertEquals("LUNCH", skip.meal)
        assertEquals(document.skips.single(), skip.toBackup())
    }

    @Test
    fun rejectsAnUnknownSchema() {
        val text = BackupCodec.encode(document).replace("\"schema\":5", "\"schema\":6")
        val error = assertFailsWith<IllegalArgumentException> { BackupCodec.decode(text) }
        assertEquals("Unsupported backup schema 6", error.message)
    }

    @Test
    fun aSchemaFourBackupImportsWithOnlineSearchOff() {
        val legacy = """
            {"schema":4,"exportedAt":1,"settings":{
              "unitSystem":"METRIC","heightCm":178.0,"weightKg":75.0,"age":30,
              "sex":"MALE","activity":"MODERATE","goalWeightKg":70.0,
              "goalRateKgPerWeek":-0.25,"dietPreset":"KETO","waterGoalMl":2500.0,
              "fastingPresetHours":16,"defaultUnit":"SERVING","updatedAt":1,
              "fastingEnabled":true}}
        """.trimIndent()
        val settings = BackupCodec.decode(legacy).settings!!.toEntity()
        assertFalse(settings.fatSecretEnabled)
        assertTrue(settings.fastingEnabled)
        // A backup made before the feature switch existed restores with fasting on.
        assertTrue(settings.fastingFeatureOn)
    }

    @Test
    fun aBackupWithoutTheFastingFeatureFieldRestoresItOn() {
        val legacy = """
            {"schema":5,"exportedAt":1,"settings":{
              "unitSystem":"METRIC","heightCm":178.0,"weightKg":75.0,"age":30,
              "sex":"MALE","activity":"MODERATE","goalWeightKg":70.0,
              "goalRateKgPerWeek":-0.25,"dietPreset":"KETO","waterGoalMl":2500.0,
              "fastingPresetHours":18,"defaultUnit":"SERVING","updatedAt":1,
              "fastingEnabled":true,"fatSecretEnabled":false}}
        """.trimIndent()
        val settings = BackupCodec.decode(legacy).settings!!.toEntity()
        assertTrue(settings.fastingFeatureOn)
        assertEquals(18, settings.fastingPresetHours)
        assertTrue(settings.fastingEnabled)
    }

    @Test
    fun aSchemaOneBackupStillImportsWithFastingOff() {
        val legacy = """
            {"schema":1,"exportedAt":1,"settings":{
              "unitSystem":"METRIC","heightCm":178.0,"weightKg":75.0,"age":30,
              "sex":"MALE","activity":"MODERATE","goalWeightKg":70.0,
              "goalRateKgPerWeek":-0.25,"dietPreset":"KETO","waterGoalMl":2500.0,
              "fastingPresetHours":16,"defaultUnit":"SERVING","updatedAt":1}}
        """.trimIndent()
        val decoded = BackupCodec.decode(legacy)
        val settings = decoded.settings!!.toEntity()
        assertFalse(settings.fastingEnabled)
        assertNull(settings.netCarbCeilingG)
        assertEquals(Water.DEFAULT_CONTAINER_ML, settings.waterContainerMl)
        assertTrue(decoded.skips.isEmpty())
        assertEquals(30.0, Presets.effectiveCeiling(settings.netCarbCeilingG, settings.dietPreset()))
    }

    @Test
    fun aLegacyBackupSumsWaterRowsIntoOneDailyTotal() {
        val legacy = """
            {"schema":3,"exportedAt":1,"water":[
              {"id":1,"date":"2026-12-09","millilitres":250.0,"createdAt":5},
              {"id":2,"date":"2026-12-09","millilitres":250.0,"createdAt":6},
              {"id":3,"date":"2026-12-09","millilitres":250.0,"createdAt":7},
              {"id":4,"date":"2026-12-10","millilitres":500.0,"createdAt":8}]}
        """.trimIndent()
        val daily = BackupCodec.decode(legacy).water.dailyWater()
        assertEquals(2, daily.size)
        assertEquals(750.0, daily.first().millilitres)
        assertEquals(7L, daily.first().updatedAt)
        assertEquals(500.0, daily.last().millilitres)
    }

    @Test
    fun freshSettingsDefaultFastingAndOnlineSearchToOff() {
        val settings = SettingsDefaults.settings
        assertFalse(settings.fastingEnabled)
        assertFalse(settings.fatSecretEnabled)
        assertTrue(settings.fastingFeatureOn)
        assertNull(settings.netCarbCeilingG)
    }

    @Test
    fun rejectsNonJson() {
        assertFailsWith<IllegalArgumentException> { BackupCodec.decode("hello") }
    }
}
