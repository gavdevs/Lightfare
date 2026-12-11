package dev.loosewire.lightfare.data.remote

import dev.loosewire.lightfare.domain.Handshake
import dev.loosewire.lightfare.domain.PushBatch
import dev.loosewire.lightfare.domain.PushEntry
import dev.loosewire.lightfare.domain.PushResult
import dev.loosewire.lightfare.domain.Rejection
import dev.loosewire.lightfare.domain.ServerDay
import dev.loosewire.lightfare.domain.ServerEntry
import dev.loosewire.lightfare.domain.ServerState
import dev.loosewire.lightfare.domain.SyncMicro
import dev.loosewire.lightfare.domain.SyncTotals
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.net.URLEncoder
import java.util.Locale

/**
 * The contract's JSON, translated by hand from the wire-neutral models. Only the tRPC envelope
 * is understood: `{result:{data:...}}` on success, `{error:{message,json:{message}}}` on failure.
 * A missing number stays absent or null; a measured zero is written as zero.
 */
object SyncJson {
    private val json = Json { ignoreUnknownKeys = true }

    fun queryPath(procedure: String, input: JsonObject?): String {
        val path = "/trpc/$procedure"
        if (input == null) return path
        val compact = input.toString()
        return "$path?input=" + URLEncoder.encode(compact, "UTF-8").replace("+", "%20")
    }

    fun daysPath(from: String, to: String): String = queryPath(
        "device.days",
        buildJsonObject {
            put("from", from)
            put("to", to)
        },
    )

    fun pushBody(batch: PushBatch): String = buildJsonObject {
        putJsonArray("entries") { batch.entries.forEach { add(entryJson(it)) } }
        putJsonArray("water") {
            batch.water.forEach { write ->
                addJsonObject {
                    put("date", write.date)
                    put("ml", write.ml)
                    put("clientUpdatedAt", write.updatedAt)
                }
            }
        }
        putJsonArray("weights") {
            batch.weights.forEach { write ->
                addJsonObject {
                    put("date", write.date)
                    put("kg", write.kg)
                    put("clientUpdatedAt", write.updatedAt)
                }
            }
        }
    }.toString()

    private fun entryJson(entry: PushEntry): JsonObject = buildJsonObject {
        put("clientRef", entry.ref)
        put("op", if (entry.delete) "delete" else "upsert")
        put("clientUpdatedAt", entry.updatedAt)
        if (!entry.delete) {
            put("date", entry.date)
            put("mealType", entry.meal)
            put("name", entry.name)
            put("grams", entry.grams)
            put("quantityKind", "grams")
            put("portionName", JsonNull)
            entry.sourceRef?.let { put("sourceRef", it) }
            entry.totals?.let { put("totals", totalsJson(it)) }
        }
    }

    private fun totalsJson(totals: SyncTotals): JsonObject = buildJsonObject {
        totals.kcal?.let { put("kcal", it) }
        totals.proteinG?.let { put("proteinG", it) }
        totals.carbsG?.let { put("carbsG", it) }
        totals.fatG?.let { put("fatG", it) }
        totals.fiberG?.let { put("fiberG", it) }
        totals.sugarG?.let { put("sugarG", it) }
        totals.sodiumMg?.let { put("sodiumMg", it) }
        val known = totals.micros.filterValues { it.value != null }
        if (known.isNotEmpty()) {
            putJsonObject("micros") {
                known.forEach { (code, micro) ->
                    putJsonObject(code) {
                        put("name", micro.name)
                        put("unit", micro.unit)
                        put("value", micro.value)
                    }
                }
            }
        }
    }

    // ---- envelope ----

    fun resultData(body: String): JsonElement? {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject
            ?: return null
        return (root["result"] as? JsonObject)?.get("data")
    }

    fun errorMessage(body: String): String? {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject
            ?: return null
        val error = root["error"] as? JsonObject ?: return null
        return (error["message"] as? JsonPrimitive)?.contentOrNull
            ?: ((error["json"] as? JsonObject)?.get("message") as? JsonPrimitive)?.contentOrNull
    }

    fun isUnknownProcedure(message: String): Boolean {
        val text = message.lowercase(Locale.US)
        return text.contains("no procedure") ||
            text.contains("not_found") ||
            (text.contains("procedure") && (text.contains("not found") || text.contains("does not exist")))
    }

    // ---- responses ----

    fun parseHandshake(body: String): Handshake? = parseHandshakeData(resultData(body))

    fun parseHandshakeData(data: JsonElement?): Handshake? {
        val obj = data as? JsonObject ?: return null
        val protocol = obj.intOrNull("protocol") ?: return null
        return Handshake(
            protocol = protocol,
            capabilities = obj.strings("capabilities"),
            today = obj.stringOrNull("today"),
        )
    }

    fun parsePush(body: String): PushResult? = parsePushData(resultData(body))

    fun parsePushData(data: JsonElement?): PushResult? {
        val obj = data as? JsonObject ?: return null
        return PushResult(
            accepted = obj.strings("accepted"),
            stale = obj.strings("stale"),
            deleted = obj.strings("deleted"),
            water = obj.strings("water"),
            weights = obj.strings("weights"),
            rejected = (obj["rejected"] as? JsonArray)?.mapNotNull { element ->
                val item = element as? JsonObject ?: return@mapNotNull null
                val ref = item.stringOrNull("clientRef") ?: return@mapNotNull null
                Rejection(ref = ref, reason = item.stringOrNull("reason") ?: "")
            } ?: emptyList(),
        )
    }

    fun parseDays(body: String): List<ServerDay>? = parseDaysData(resultData(body))

    fun parseDaysData(data: JsonElement?): List<ServerDay>? {
        val obj = data as? JsonObject ?: return null
        val days = obj["days"] as? JsonArray ?: return null
        return days.mapNotNull { day -> parseDay(day as? JsonObject ?: return@mapNotNull null) }
    }

    private fun parseDay(obj: JsonObject): ServerDay? {
        val date = obj.stringOrNull("date") ?: return null
        val entries = (obj["entries"] as? JsonArray)?.mapNotNull { element ->
            parseEntry(element as? JsonObject ?: return@mapNotNull null, date)
        } ?: emptyList()
        return ServerDay(
            date = date,
            entries = entries,
            deleted = obj.strings("deleted"),
            waterMl = obj.doubleOrNull("waterMl"),
            weightKg = obj.doubleOrNull("weightKg"),
        )
    }

    private fun parseEntry(obj: JsonObject, date: String): ServerEntry? {
        val ref = obj.stringOrNull("clientRef") ?: return null
        return ServerEntry(
            ref = ref,
            date = date,
            meal = obj.stringOrNull("mealType") ?: return null,
            name = obj.stringOrNull("name") ?: "",
            grams = obj.doubleOrNull("grams") ?: 0.0,
            totals = parseTotals(obj["totals"]),
            updatedAt = obj.longOrNull("updatedAt") ?: 0L,
        )
    }

    fun parseState(body: String): ServerState? = parseStateData(resultData(body))

    fun parseStateData(data: JsonElement?): ServerState? {
        val obj = data as? JsonObject ?: return null
        val plan = obj["plan"] as? JsonObject
        return ServerState(
            serverDate = obj.stringOrNull("serverDate") ?: "",
            targets = parseTotals(obj["targets"]),
            planName = plan?.stringOrNull("name"),
            waterGoalMl = obj.doubleOrNull("waterGoalMl"),
            weightKg = obj.doubleOrNull("weightKg"),
        )
    }

    private fun parseTotals(element: JsonElement?): SyncTotals? {
        val obj = element as? JsonObject ?: return null
        val micros = (obj["micros"] as? JsonObject)?.mapValues { (_, value) ->
            val micro = value as? JsonObject
            SyncMicro(
                name = micro?.stringOrNull("name") ?: "",
                unit = micro?.stringOrNull("unit") ?: "",
                value = micro?.doubleOrNull("value"),
            )
        } ?: emptyMap()
        return SyncTotals(
            kcal = obj.doubleOrNull("kcal"),
            proteinG = obj.doubleOrNull("proteinG"),
            carbsG = obj.doubleOrNull("carbsG"),
            fatG = obj.doubleOrNull("fatG"),
            fiberG = obj.doubleOrNull("fiberG"),
            sugarG = obj.doubleOrNull("sugarG"),
            sodiumMg = obj.doubleOrNull("sodiumMg"),
            micros = micros,
            netCarbCeilingG = obj.doubleOrNull("netCarbCeilingG"),
        )
    }

    // ---- small JSON accessors ----

    private fun JsonObject.stringOrNull(key: String): String? =
        (get(key) as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.doubleOrNull(key: String): Double? =
        (get(key) as? JsonPrimitive)?.doubleOrNull

    private fun JsonObject.longOrNull(key: String): Long? =
        (get(key) as? JsonPrimitive)?.longOrNull

    private fun JsonObject.intOrNull(key: String): Int? =
        (get(key) as? JsonPrimitive)?.intOrNull

    private fun JsonObject.strings(key: String): List<String> =
        (get(key) as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            ?: emptyList()
}
