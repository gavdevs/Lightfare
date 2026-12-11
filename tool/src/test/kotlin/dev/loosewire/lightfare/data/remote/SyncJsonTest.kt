package dev.loosewire.lightfare.data.remote

import dev.loosewire.lightfare.domain.PushBatch
import dev.loosewire.lightfare.domain.PushEntry
import dev.loosewire.lightfare.domain.SyncMicro
import dev.loosewire.lightfare.domain.SyncTotals
import dev.loosewire.lightfare.domain.WaterWrite
import dev.loosewire.lightfare.domain.WeightWrite
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SyncJsonTest {
    private fun totals() = SyncTotals(
        kcal = 233.4,
        proteinG = 8.6,
        carbsG = 39.7,
        fatG = null,
        fiberG = 6.1,
        sugarG = 0.0,
        sodiumMg = 3.6,
        micros = mapOf("potassium_mg" to SyncMicro("Potassium", "mg", 220.0)),
    )

    private fun batch() = PushBatch(
        entries = listOf(
            PushEntry(
                ref = "9f2c",
                delete = false,
                updatedAt = 1_765_468_800_000,
                date = "2026-12-11",
                meal = "breakfast",
                name = "Rolled oats, dry",
                grams = 60.0,
                sourceRef = "1100000",
                totals = totals(),
            ),
        ),
        water = listOf(WaterWrite("2026-12-11", 1750.0, 1_765_468_800_000)),
        weights = listOf(WeightWrite("2026-12-11", 84.2, 1_765_468_800_000)),
    )

    @Test
    fun aPushCarriesTheContractShapeAndWholePortionTotals() {
        val root = Json.parseToJsonElement(SyncJson.pushBody(batch())).jsonObject
        val entry = root["entries"]!!.jsonArray.single().jsonObject
        assertEquals("9f2c", (entry["clientRef"] as JsonPrimitive).content)
        assertEquals("upsert", (entry["op"] as JsonPrimitive).content)
        assertEquals("grams", (entry["quantityKind"] as JsonPrimitive).content)
        assertTrue(entry["portionName"] is kotlinx.serialization.json.JsonNull)
        assertEquals(1_765_468_800_000, (entry["clientUpdatedAt"] as JsonPrimitive).longOrNull)
        assertEquals("breakfast", (entry["mealType"] as JsonPrimitive).content)
        assertEquals(60.0, (entry["grams"] as JsonPrimitive).doubleOrNull)

        val totals = entry["totals"]!!.jsonObject
        assertEquals(233.4, (totals["kcal"] as JsonPrimitive).doubleOrNull)
        assertEquals(0.0, (totals["sugarG"] as JsonPrimitive).doubleOrNull)
        // A null nutrient is omitted, never written as zero.
        assertFalse(totals.containsKey("fatG"))
        val potassium = totals["micros"]!!.jsonObject["potassium_mg"]!!.jsonObject
        assertEquals(220.0, (potassium["value"] as JsonPrimitive).doubleOrNull)

        val water = root["water"]!!.jsonArray.single().jsonObject
        assertEquals(1750.0, (water["ml"] as JsonPrimitive).doubleOrNull)
        val weight = root["weights"]!!.jsonArray.single().jsonObject
        assertEquals(84.2, (weight["kg"] as JsonPrimitive).doubleOrNull)
    }

    @Test
    fun aDeleteCarriesOnlyItsRefOperationAndTime() {
        val delete = PushBatch(
            entries = listOf(
                PushEntry("1a4b", true, 1_765_468_900_000, "", "", "", 0.0, null, null),
            ),
            water = emptyList(),
            weights = emptyList(),
        )
        val entry = Json.parseToJsonElement(SyncJson.pushBody(delete))
            .jsonObject["entries"]!!.jsonArray.single().jsonObject
        assertEquals(setOf("clientRef", "op", "clientUpdatedAt"), entry.keys)
        assertEquals("delete", (entry["op"] as JsonPrimitive).content)
    }

    @Test
    fun aPushResponseParsesEveryList() {
        val body = """
            {"result":{"data":{"accepted":["a"],"stale":["b"],"deleted":["c"],
            "water":["2026-12-11"],"weights":["2026-12-11"],
            "rejected":[{"clientRef":"d","reason":"grams must be > 0"}]}}}
        """.trimIndent()
        val result = SyncJson.parsePush(body)!!
        assertEquals(listOf("a"), result.accepted)
        assertEquals(listOf("b"), result.stale)
        assertEquals(listOf("c"), result.deleted)
        assertEquals(listOf("2026-12-11"), result.water)
        assertEquals(listOf("2026-12-11"), result.weights)
        assertEquals("d", result.rejected.single().ref)
        assertEquals("grams must be > 0", result.rejected.single().reason)
    }

    @Test
    fun aDaysResponseKeepsDeletionsWaterAndWeight() {
        val body = """
            {"result":{"data":{"serverDate":"2026-12-11","days":[{"date":"2026-12-11",
            "entries":[{"clientRef":"a","updatedAt":10,"mealType":"breakfast","name":"Oats",
            "grams":60,"totals":{"kcal":233.4,"proteinG":8.6}}],
            "deleted":["b"],"waterMl":1750,"weightKg":84.2}]}}}
        """.trimIndent()
        val days = SyncJson.parseDays(body)!!
        val day = days.single()
        assertEquals("2026-12-11", day.date)
        assertEquals("a", day.entries.single().ref)
        assertEquals(233.4, day.entries.single().totals?.kcal)
        assertEquals(listOf("b"), day.deleted)
        assertEquals(1750.0, day.waterMl)
        assertEquals(84.2, day.weightKg)
    }

    @Test
    fun aStateWithoutAPlanHasNoTargets() {
        val body = """
            {"result":{"data":{"serverDate":"2026-12-11","targets":null,"plan":null,
            "waterGoalMl":2500,"weightKg":84.2}}}
        """.trimIndent()
        val state = SyncJson.parseState(body)!!
        assertNull(state.targets)
        assertNull(state.planName)
        assertEquals(2500.0, state.waterGoalMl)
    }

    @Test
    fun aStateWithAPlanCarriesItsTargetsAndCeiling() {
        val body = """
            {"result":{"data":{"serverDate":"2026-12-11",
            "targets":{"kcal":2100,"proteinG":160,"carbsG":190,"fatG":70,"netCarbCeilingG":50},
            "plan":{"name":"Week 3 cut"},"waterGoalMl":2500,"weightKg":84.2}}}
        """.trimIndent()
        val state = SyncJson.parseState(body)!!
        assertEquals(2100.0, state.targets?.kcal)
        assertEquals(50.0, state.targets?.netCarbCeilingG)
        assertEquals("Week 3 cut", state.planName)
    }

    @Test
    fun theEnvelopeReaderPrefersARealErrorOverMissingData() {
        val body = """{"error":{"message":"No procedure found on path \"device.handshake\"",
            "json":{"message":"No procedure found"}}}"""
        assertEquals("No procedure found on path \"device.handshake\"", SyncJson.errorMessage(body))
        assertTrue(SyncJson.isUnknownProcedure(SyncJson.errorMessage(body)!!))
        assertNull(SyncJson.resultData(body))
    }

    @Test
    fun theDaysPathIsAGetWithAnEncodedInput() {
        val path = SyncJson.daysPath("2026-12-05", "2026-12-11")
        assertTrue(path.startsWith("/trpc/device.days?input="))
        assertFalse(path.contains("{"))
    }

    @Test
    fun aPushBodyHasAllThreeListsEvenWhenEmpty() {
        val root = Json.parseToJsonElement(
            SyncJson.pushBody(PushBatch(emptyList(), emptyList(), emptyList())),
        ).jsonObject
        assertTrue(root["entries"] is JsonArray)
        assertTrue(root["water"] is JsonArray)
        assertTrue(root["weights"] is JsonArray)
        assertEquals(emptyList(), (root["entries"] as JsonArray).toList())
    }
}
