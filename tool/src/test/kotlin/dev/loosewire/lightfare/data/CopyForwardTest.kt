package dev.loosewire.lightfare.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class CopyForwardTest {
    private fun entry(id: Long, grams: Double = 120.0) = EntryEntity(
        id = id,
        date = "2026-12-08",
        meal = "DINNER",
        foodId = 7L,
        name = "Rice",
        grams = grams,
        quantity = 1.0,
        unit = "serving",
        servingGrams = 120.0,
        energyKcal = 156.0,
        proteinG = 3.0,
        fatG = 0.3,
        saturatedFatG = 0.1,
        carbohydrateG = 34.0,
        fibreG = 0.4,
        sugarsG = 0.1,
        sodiumMg = 1.0,
        potassiumMg = 35.0,
        calciumMg = 10.0,
        ironMg = 0.2,
        magnesiumMg = 12.0,
        zincMg = 0.5,
        vitaminAMcg = null,
        vitaminCMg = null,
        vitaminDMcg = null,
        vitaminB12Mcg = null,
        folateMcg = 3.0,
        createdAt = 1L,
    )

    @Test
    fun copiesAreIndependentRowsOnTheTargetDay() {
        val source = listOf(entry(1), entry(2, grams = 80.0))
        val copies = CopyForward.copies(source, "2026-12-09", 2L)

        assertEquals(2, copies.size)
        assertEquals(listOf(0L, 0L), copies.map { it.id })
        assertEquals(setOf("2026-12-09"), copies.map { it.date }.toSet())
        assertEquals(listOf(120.0, 80.0), copies.map { it.grams })
        assertEquals(listOf(2L, 2L), copies.map { it.createdAt })
        assertEquals("2026-12-08", source.first().date)
        assertNotEquals(copies.first(), source.first())
    }
}
