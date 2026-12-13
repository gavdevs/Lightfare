package dev.loosewire.lightfare.data

import dev.loosewire.lightfare.data.remote.StubHttpServer
import dev.loosewire.lightfare.data.remote.SyncClient
import dev.loosewire.lightfare.domain.Handshake
import dev.loosewire.lightfare.domain.PendingBatch
import dev.loosewire.lightfare.domain.PushBatch
import dev.loosewire.lightfare.domain.PushEntry
import dev.loosewire.lightfare.domain.PushResult
import dev.loosewire.lightfare.domain.ServerDay
import dev.loosewire.lightfare.domain.ServerState
import dev.loosewire.lightfare.domain.SyncAnswer
import dev.loosewire.lightfare.domain.SyncConfig
import dev.loosewire.lightfare.domain.SyncEngine
import dev.loosewire.lightfare.domain.SyncFailureKind
import dev.loosewire.lightfare.domain.SyncKind
import dev.loosewire.lightfare.domain.SyncMark
import dev.loosewire.lightfare.domain.SyncState
import dev.loosewire.lightfare.domain.SyncStatusLine
import dev.loosewire.lightfare.domain.SyncStatusView
import dev.loosewire.lightfare.domain.SyncStore
import dev.loosewire.lightfare.domain.SyncTotals
import dev.loosewire.lightfare.domain.SyncTrigger
import dev.loosewire.lightfare.domain.WaterWrite
import dev.loosewire.lightfare.domain.WeightWrite
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.net.URLDecoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val TODAY = "2026-12-11"
private const val NOW = 1_765_468_800_000L

private val RANGE_FROM = Regex("\"from\":\"([0-9-]{10})\"")
private val RANGE_TO = Regex("\"to\":\"([0-9-]{10})\"")

class SyncFlowTest {
    @Test
    fun theAcceptedLoopPushesThreeEntriesReplaysSafelyAndAdoptsAPlan() = runBlocking {
        val stub = ContractStub()
        val store = FakeStore(SyncConfig(origin = stub.baseUrl, enabled = true, token = null))
        val engine = SyncEngine(store, SyncClient(stub.baseUrl), clock = { NOW }, today = { TODAY })

        store.log(TODAY, "BREAKFAST", "Oats", 60.0, NOW)
        store.log(TODAY, "LUNCH", "Rice", 150.0, NOW + 1)
        store.log(TODAY, "DINNER", "Salmon", 120.0, NOW + 2)

        val first = engine.run()
        assertEquals("SYNCED $TODAY", first.status)
        assertEquals(3, stub.items.size)
        assertEquals(setOf("breakfast", "lunch", "dinner"), stub.items.values.map { it.meal }.toSet())
        assertEquals(60.0, stub.items.values.first { it.name == "Oats" }.grams)

        val second = engine.run()
        assertEquals("SYNCED $TODAY", second.status)
        assertEquals(3, stub.items.size)

        stub.plan = SyncTotals(
            kcal = 2100.0,
            proteinG = 160.0,
            carbsG = 190.0,
            fatG = 70.0,
            fiberG = null,
            sugarG = null,
            sodiumMg = null,
            micros = emptyMap(),
            netCarbCeilingG = 50.0,
        )
        val third = engine.run()
        assertTrue(store.targetsFromServer)
        assertEquals("SYNCED $TODAY", third.status)

        val oats = stub.items.values.first { it.name == "Oats" }
        store.delete(oats.ref, NOW + 10)
        val fourth = engine.run()
        assertFalse(stub.items.containsKey(oats.ref))
        assertTrue(stub.deleted.contains(oats.ref))
        assertEquals(SyncState.TOMBSTONE_PUSHED, store.marks[oats.ref]?.state)
        assertEquals("SYNCED $TODAY", fourth.status)

        store.configValue = store.configValue.copy(enabled = false)
        val requestsBefore = stub.requests
        val off = engine.run()
        assertEquals("OFF", off.status)
        assertEquals(requestsBefore, stub.requests)

        store.configValue = store.configValue.copy(enabled = true)
        store.log(TODAY, "SNACKS", "Apple", 100.0, NOW + 20)
        stub.close()
        val failed = engine.run()
        assertEquals("SERVER UNREACHABLE — 1 PENDING", failed.status)
        assertEquals(1, store.pendingCount())
    }

    @Test
    fun thePullWindowAndSuccessDayAreThePhonesDay() = runBlocking {
        ContractStub().apply { handshakeToday = "2026-12-20" }.use { stub ->
            val store = FakeStore(SyncConfig(origin = stub.baseUrl, enabled = true, token = null))
            val engine = SyncEngine(
                store,
                SyncClient(stub.baseUrl),
                clock = { NOW },
                today = { TODAY },
            )

            val report = engine.run()

            assertEquals("SYNCED $TODAY", report.status)
            val daysPath = stub.paths.single { it.startsWith("/trpc/device.days") }
            val input = URLDecoder.decode(daysPath, "UTF-8")
            assertTrue(input.contains("\"from\":\"2026-12-05\""))
            assertTrue(input.contains("\"to\":\"2026-12-11\""))
        }
    }

    @Test
    fun onlyAdvertisedReadsAreCalled() = runBlocking {
        ContractStub().apply { capabilities = listOf("entries") }.use { stub ->
            val store = FakeStore(SyncConfig(origin = stub.baseUrl, enabled = true, token = null))
            val engine = SyncEngine(store, SyncClient(stub.baseUrl), clock = { NOW }, today = { TODAY })
            store.log(TODAY, "BREAKFAST", "Oats", 60.0, NOW)

            val report = engine.run()

            assertEquals("SYNCED $TODAY", report.status)
            assertTrue(stub.paths.any { it == "/trpc/device.push" })
            assertFalse(stub.paths.any { it.startsWith("/trpc/device.days") })
            assertFalse(stub.paths.any { it.startsWith("/trpc/device.state") })
        }
    }

    @Test
    fun anEmptyCapabilityListAdvertisesNoReads() = runBlocking {
        ContractStub().apply { capabilities = emptyList() }.use { stub ->
            val store = FakeStore(SyncConfig(origin = stub.baseUrl, enabled = true, token = null))
            val engine = SyncEngine(store, SyncClient(stub.baseUrl), clock = { NOW }, today = { TODAY })

            val report = engine.run()

            assertEquals("SYNCED $TODAY", report.status)
            assertFalse(stub.paths.any { it.startsWith("/trpc/device.days") })
            assertFalse(stub.paths.any { it.startsWith("/trpc/device.state") })
        }
    }

    @Test
    fun theFullCapabilityStubGetsBothReads() = runBlocking {
        ContractStub().use { stub ->
            val store = FakeStore(SyncConfig(origin = stub.baseUrl, enabled = true, token = null))
            val engine = SyncEngine(store, SyncClient(stub.baseUrl), clock = { NOW }, today = { TODAY })

            val report = engine.run()

            assertEquals("SYNCED $TODAY", report.status)
            assertTrue(stub.paths.any { it.startsWith("/trpc/device.days") })
            assertTrue(stub.paths.any { it.startsWith("/trpc/device.state") })
        }
    }

    @Test
    fun anExplicitSyncAsksForThirtyOneDaysInOneRequest() = runBlocking {
        ContractStub().use { stub ->
            val store = FakeStore(SyncConfig(origin = stub.baseUrl, enabled = true, token = null))
            val engine = SyncEngine(
                store,
                SyncClient(stub.baseUrl),
                clock = { NOW },
                today = { TODAY },
            )

            val report = engine.run(SyncTrigger.EXPLICIT)

            assertEquals("SYNCED $TODAY", report.status)
            assertTrue(report.ok)
            val reads = stub.paths.filter { it.startsWith("/trpc/device.days") }
            assertEquals(1, reads.size, "one request, never 31")
            val input = URLDecoder.decode(reads.single(), "UTF-8")
            assertTrue(input.contains("\"from\":\"2026-11-11\""), input)
            assertTrue(input.contains("\"to\":\"$TODAY\""), input)
        }
    }

    @Test
    fun theAutomaticAttemptStillAsksForSevenDays() = runBlocking {
        ContractStub().use { stub ->
            val store = FakeStore(SyncConfig(origin = stub.baseUrl, enabled = true, token = null))
            val engine = SyncEngine(
                store,
                SyncClient(stub.baseUrl),
                clock = { NOW },
                today = { TODAY },
            )

            engine.run()

            val reads = stub.paths.filter { it.startsWith("/trpc/device.days") }
            assertEquals(1, reads.size)
            val input = URLDecoder.decode(reads.single(), "UTF-8")
            assertTrue(input.contains("\"from\":\"2026-12-05\""), input)
            assertTrue(input.contains("\"to\":\"$TODAY\""), input)
        }
    }

    @Test
    fun theDayPullReadsOneDateAndLeavesTheQueueAlone() = runBlocking {
        ContractStub().use { stub ->
            val store = FakeStore(SyncConfig(origin = stub.baseUrl, enabled = true, token = null))
            val engine = SyncEngine(
                store,
                SyncClient(stub.baseUrl),
                clock = { NOW },
                today = { TODAY },
            )
            store.log(TODAY, "BREAKFAST", "Oats", 60.0, NOW)
            stub.items["web-mon"] = StubItem("web-mon", "2026-12-07", "dinner", "Soup", 300.0, NOW)
            stub.items["web-today"] = StubItem("web-today", TODAY, "lunch", "Rice", 150.0, NOW)

            val report = engine.run(SyncTrigger.DAY, "2026-12-07")

            assertTrue(report.ok)
            assertTrue(store.entries.containsKey("web-mon"))
            // The range is the one date: the other day's server row was never asked for.
            assertFalse(store.entries.containsKey("web-today"))
            val reads = stub.paths.filter { it.startsWith("/trpc/device.days") }
            assertEquals(1, reads.size)
            val input = URLDecoder.decode(reads.single(), "UTF-8")
            assertTrue(input.contains("\"from\":\"2026-12-07\""), input)
            assertTrue(input.contains("\"to\":\"2026-12-07\""), input)
            // A day pull is a pull: no push and no plan read, and the queue is untouched.
            assertFalse(stub.paths.any { it == "/trpc/device.push" })
            assertFalse(stub.paths.any { it.startsWith("/trpc/device.state") })
            assertEquals(1, store.pendingCount())
        }
    }

    @Test
    fun aDayPullThatCannotReachTheServerIsOneFailedReport() = runBlocking {
        val stub = ContractStub()
        val store = FakeStore(SyncConfig(origin = stub.baseUrl, enabled = true, token = null))
        val engine = SyncEngine(store, SyncClient(stub.baseUrl), clock = { NOW })
        stub.close()

        val report = engine.run(SyncTrigger.DAY, "2026-12-07")

        assertFalse(report.ok)
        assertEquals("SERVER UNREACHABLE — 0 PENDING", report.status)
    }

    @Test
    fun aServerWithNoHistoryReadSaysSoInsteadOfNothing() = runBlocking {
        ContractStub().apply { capabilities = listOf("entries", "water", "weights") }.use { stub ->
            val store = FakeStore(SyncConfig(origin = stub.baseUrl, enabled = true, token = null))
            val engine = SyncEngine(store, SyncClient(stub.baseUrl), clock = { NOW })

            val explicit = engine.run(SyncTrigger.EXPLICIT)
            assertFalse(explicit.ok)
            assertEquals("SERVER HAS NO HISTORY", explicit.status)

            val day = engine.run(SyncTrigger.DAY, "2026-12-07")
            assertFalse(day.ok)
            assertEquals("SERVER HAS NO HISTORY", day.status)
        }
    }
}

private data class FakeEntry(
    val ref: String,
    val date: String,
    val meal: String,
    val name: String,
    val grams: Double,
    val updatedAt: Long,
)

/** The engine's storage seam in memory; only what the acceptance loop observes. */
private class FakeStore(var configValue: SyncConfig) : SyncStore {
    val entries = mutableMapOf<String, FakeEntry>()
    val marks = mutableMapOf<String, SyncMark>()
    val water = mutableMapOf<String, Double>()
    val weights = mutableMapOf<String, Double>()
    var targetsFromServer = false
    var lastSuccess: String? = null
    var failure: String? = null

    fun log(date: String, meal: String, name: String, grams: Double, at: Long) {
        val ref = "${name.lowercase()}-$date"
        entries[ref] = FakeEntry(ref, date, meal, name, grams, at)
        marks[ref] = SyncMark(ref, SyncKind.ENTRY, SyncState.QUEUED, at, null)
    }

    fun delete(ref: String, at: Long) {
        entries.remove(ref)
        marks[ref] = SyncMark(ref, SyncKind.ENTRY, SyncState.TOMBSTONE, at, null)
    }

    override suspend fun config(): SyncConfig = configValue

    override suspend fun pendingBatch(limit: Int): PendingBatch {
        val pending = marks.values
            .filter { it.state == SyncState.QUEUED || it.state == SyncState.TOMBSTONE }
            .sortedBy { it.at }
            .take(limit)
        val pushedEntries = pending.mapNotNull { mark ->
            when (mark.kind) {
                SyncKind.ENTRY -> if (mark.state == SyncState.TOMBSTONE) {
                    PushEntry(mark.ref, true, mark.at, "", "", "", 0.0, null, null)
                } else {
                    entries[mark.ref]?.let { entry ->
                        PushEntry(
                            ref = entry.ref,
                            delete = false,
                            updatedAt = mark.at,
                            date = entry.date,
                            meal = entry.meal.lowercase(),
                            name = entry.name,
                            grams = entry.grams,
                            sourceRef = null,
                            totals = null,
                        )
                    }
                }
                else -> null
            }
        }
        val waterWrites = pending.filter { it.kind == SyncKind.WATER }.mapNotNull { mark ->
            water[mark.ref.removePrefix("water:")]?.let {
                WaterWrite(mark.ref.removePrefix("water:"), it, mark.at)
            }
        }
        val weightWrites = pending.filter { it.kind == SyncKind.WEIGHT }.mapNotNull { mark ->
            weights[mark.ref.removePrefix("weight:")]?.let {
                WeightWrite(mark.ref.removePrefix("weight:"), it, mark.at)
            }
        }
        return PendingBatch(pushedEntries, waterWrites, weightWrites)
    }

    override suspend fun pendingCount(): Int =
        marks.values.count { it.state == SyncState.QUEUED || it.state == SyncState.TOMBSTONE }

    override suspend fun status(now: Long): String {
        val rejected = marks.values.filter { it.state == SyncState.REJECTED }
        return SyncStatusLine.of(
            SyncStatusView(
                enabled = configValue.enabled,
                origin = configValue.origin,
                pending = pendingCount(),
                lastSuccessDay = lastSuccess,
                failure = failure,
                rejectedCount = rejected.size,
                firstRejectionReason = null,
            ),
        )
    }

    override suspend fun applyPush(batch: PendingBatch, result: PushResult, now: Long) {
        (result.accepted + result.stale).forEach { ref ->
            marks[ref]?.let { marks[ref] = it.copy(state = SyncState.PUSHED) }
        }
        result.deleted.forEach { ref ->
            marks[ref]?.let { marks[ref] = it.copy(state = SyncState.TOMBSTONE_PUSHED, at = now) }
        }
        result.water.forEach { date ->
            marks["water:$date"]?.let { marks["water:$date"] = it.copy(state = SyncState.PUSHED) }
        }
        result.weights.forEach { date ->
            marks["weight:$date"]?.let { marks["weight:$date"] = it.copy(state = SyncState.PUSHED) }
        }
        result.rejected.forEach { rejection ->
            marks[rejection.ref]?.let { marks[rejection.ref] = it.copy(state = SyncState.REJECTED) }
        }
    }

    override suspend fun applyDays(days: List<ServerDay>, now: Long) {
        days.forEach { day ->
            day.entries.forEach { server ->
                val mark = marks[server.ref]
                when {
                    mark == null -> {
                        val entry = FakeEntry(
                            server.ref,
                            day.date,
                            server.meal,
                            server.name,
                            server.grams,
                            server.updatedAt,
                        )
                        entries[server.ref] = entry
                        marks[server.ref] = SyncMark(
                            server.ref,
                            SyncKind.ENTRY,
                            SyncState.PUSHED,
                            server.updatedAt,
                            null,
                        )
                    }
                    mark.state == SyncState.QUEUED -> Unit
                    server.updatedAt > mark.at -> {
                        entries[server.ref] = FakeEntry(
                            server.ref,
                            day.date,
                            server.meal,
                            server.name,
                            server.grams,
                            server.updatedAt,
                        )
                        marks[server.ref] = mark.copy(state = SyncState.PUSHED, at = server.updatedAt)
                    }
                }
            }
            day.deleted.forEach { ref ->
                if (marks[ref]?.state == SyncState.PUSHED) {
                    entries.remove(ref)
                    marks.remove(ref)
                }
            }
            val waterQueued = marks["water:${day.date}"]?.state == SyncState.QUEUED
            day.waterMl?.takeUnless { waterQueued }?.let { water[day.date] = it }
            val weightQueued = marks["weight:${day.date}"]?.state == SyncState.QUEUED
            day.weightKg?.takeUnless { weightQueued }?.let { weights[day.date] = it }
        }
    }

    override suspend fun applyState(state: ServerState, now: Long) {
        targetsFromServer = state.targets != null
    }

    override suspend fun pruneTombstones(now: Long) = Unit

    override suspend fun recordAttempt(
        outcome: SyncFailureKind?,
        today: String,
        protocol: Int?,
        now: Long,
    ) {
        if (outcome == null) {
            lastSuccess = today
            failure = null
        } else {
            failure = when (outcome) {
                SyncFailureKind.Unreachable -> "unreachable"
                SyncFailureKind.TokenRefused -> "token_refused"
                SyncFailureKind.NoHistory -> "no_history"
                is SyncFailureKind.Protocol -> "protocol:${outcome.reported}"
                is SyncFailureKind.Rejected -> "rejected:${outcome.ref}"
            }
        }
    }
}

private data class StubItem(
    val ref: String,
    val date: String,
    val meal: String,
    val name: String,
    val grams: Double,
    val updatedAt: Long,
)

/** A server implementing the four procedures over an in-memory diary. */
private class ContractStub : AutoCloseable {
    val items = mutableMapOf<String, StubItem>()
    val deleted = mutableSetOf<String>()
    var plan: SyncTotals? = null
    var capabilities = listOf("entries", "water", "weights", "targets", "days")
    var handshakeToday = TODAY
    var requests = 0
        private set
    private val server = StubHttpServer { request -> handle(request) }
    val baseUrl: String get() = server.baseUrl
    val paths: List<String> get() = server.received.map { it.path }

    override fun close() {
        server.close()
    }

    private fun handle(request: dev.loosewire.lightfare.data.remote.ReceivedRequest): Pair<Int, String> {
        requests++
        return when {
            request.path.startsWith("/trpc/device.handshake") -> 200 to envelope(
                buildJsonObject {
                    put("protocol", 1)
                    putJsonArray("capabilities") { capabilities.forEach { add(it) } }
                    put("today", handshakeToday)
                },
            )
            request.path == "/trpc/device.push" -> handlePush(request.body)
            request.path.startsWith("/trpc/device.days") -> handleDays(request.path)
            request.path == "/trpc/device.state" -> handleState()
            else -> 404 to error("No procedure found on path \"device.unknown\"")
        }
    }

    private fun handlePush(body: String): Pair<Int, String> {
        val root = Json.parseToJsonElement(body).jsonObject
        val accepted = mutableListOf<String>()
        val stale = mutableListOf<String>()
        val deletedNow = mutableListOf<String>()
        val rejected = mutableListOf<Pair<String, String>>()
        root["entries"]?.jsonArray?.forEach { element ->
            val entry = element.jsonObject
            val ref = entry["clientRef"]!!.jsonPrimitive.content
            if (entry["op"]!!.jsonPrimitive.content == "delete") {
                items.remove(ref)
                deleted += ref
                deletedNow += ref
            } else {
                val grams = entry["grams"]!!.jsonPrimitive.doubleOrNull ?: 0.0
                val updatedAt = entry["clientUpdatedAt"]!!.jsonPrimitive.longOrNull ?: 0L
                if (grams <= 0.0) {
                    rejected += ref to "grams must be > 0"
                } else if (items[ref]?.updatedAt?.let { it > updatedAt } == true) {
                    stale += ref
                } else {
                    items[ref] = StubItem(
                        ref = ref,
                        date = entry["date"]!!.jsonPrimitive.content,
                        meal = entry["mealType"]!!.jsonPrimitive.content,
                        name = entry["name"]?.jsonPrimitive?.contentOrNull ?: "",
                        grams = grams,
                        updatedAt = updatedAt,
                    )
                    accepted += ref
                }
            }
        }
        val data = buildJsonObject {
            putJsonArray("accepted") { accepted.forEach { add(it) } }
            putJsonArray("stale") { stale.forEach { add(it) } }
            putJsonArray("deleted") { deletedNow.forEach { add(it) } }
            putJsonArray("water") {}
            putJsonArray("weights") {}
            putJsonArray("rejected") {
                rejected.forEach { (ref, reason) ->
                    addJsonObject {
                        put("clientRef", ref)
                        put("reason", reason)
                    }
                }
            }
        }
        return 200 to envelope(data)
    }

    private fun handleDays(path: String): Pair<Int, String> {
        // The stub honours `from`/`to` like the contract's range: a day pull must only see its date.
        val input = URLDecoder.decode(path, "UTF-8")
        val from = RANGE_FROM.find(input)?.groupValues?.get(1)
        val to = RANGE_TO.find(input)?.groupValues?.get(1)
        val grouped = items.values
            .filter { from == null || it.date >= from }
            .filter { to == null || it.date <= to }
            .groupBy { it.date }
        val days = grouped.map { (date, entries) ->
            buildJsonObject {
                put("date", date)
                putJsonArray("entries") {
                    entries.forEach { entry ->
                        addJsonObject {
                            put("clientRef", entry.ref)
                            put("updatedAt", entry.updatedAt)
                            put("mealType", entry.meal)
                            put("name", entry.name)
                            put("grams", entry.grams)
                        }
                    }
                }
                putJsonArray("deleted") { deleted.forEach { add(it) } }
                put("waterMl", JsonNull)
                put("weightKg", JsonNull)
            }
        }
        val data = buildJsonObject {
            put("serverDate", TODAY)
            putJsonArray("days") { days.forEach { add(it) } }
        }
        return 200 to envelope(data)
    }

    private fun handleState(): Pair<Int, String> {
        val data = buildJsonObject {
            put("serverDate", TODAY)
            val targets = plan
            if (targets == null) {
                put("targets", JsonNull)
                put("plan", JsonNull)
            } else {
                putJsonObject("targets") {
                    targets.kcal?.let { put("kcal", it) }
                    targets.proteinG?.let { put("proteinG", it) }
                    targets.carbsG?.let { put("carbsG", it) }
                    targets.fatG?.let { put("fatG", it) }
                    targets.netCarbCeilingG?.let { put("netCarbCeilingG", it) }
                }
                putJsonObject("plan") { put("name", "Week 3 cut") }
            }
            put("waterGoalMl", 2500.0)
            put("weightKg", 84.2)
        }
        return 200 to envelope(data)
    }

    private fun envelope(data: JsonObject): String = buildJsonObject {
        putJsonObject("result") { put("data", data) }
    }.toString()

    private fun error(message: String): String = buildJsonObject {
        putJsonObject("error") {
            put("message", message)
            putJsonObject("json") { put("message", message) }
        }
    }.toString()
}
