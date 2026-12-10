package dev.loosewire.lightfare.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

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
        water = listOf(WaterBackup(1, "2026-12-09", 500.0, 11L)),
        fasts = listOf(FastBackup(1, 1_000L, 2_000L, 16), FastBackup(2, 3_000L, null, 18)),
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
            fastingPresetHours = 16,
            defaultUnit = "GRAM",
            updatedAt = 12L,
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
        assertEquals(document.settings, settings.toBackup())
    }

    @Test
    fun rejectsAnotherSchema() {
        val text = BackupCodec.encode(document).replace("\"schema\":1", "\"schema\":2")
        val error = assertFailsWith<IllegalArgumentException> { BackupCodec.decode(text) }
        assertEquals("Unsupported backup schema 2", error.message)
    }

    @Test
    fun rejectsNonJson() {
        assertFailsWith<IllegalArgumentException> { BackupCodec.decode("hello") }
    }
}
