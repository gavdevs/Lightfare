package dev.loosewire.lightfare.domain

import java.net.URI
import java.util.Locale
import java.util.UUID

/** The stored sync configuration: all three live as metadata rows in `sync_marks`. */
data class SyncConfig(val origin: String?, val enabled: Boolean, val token: String?)

/** Where a mark is in the queue's life. `SET` is only for the reserved `sync:` metadata rows. */
enum class SyncState { QUEUED, PUSHED, TOMBSTONE, TOMBSTONE_PUSHED, REJECTED, SET }

enum class SyncKind { ENTRY, WATER, WEIGHT, META }

data class SyncMark(
    val ref: String,
    val kind: SyncKind,
    val state: SyncState,
    val at: Long,
    val rowId: Long?,
    val value: String? = null,
)

/**
 * Every reference the app puts on the wire. Entry refs are UUIDs assigned at log time; rows that
 * predate sync derive a stable ref from their identity instead, so no existing row had to change.
 */
object SyncRefs {
    const val MAX_LENGTH = 64

    const val ORIGIN = "sync:origin"
    const val ENABLED = "sync:enabled"
    const val TOKEN = "sync:token"
    const val ATTEMPT = "sync:attempt"
    const val SUCCESS = "sync:success"
    const val FAILURE = "sync:failure"
    const val TARGETS = "sync:targets"

    fun derived(entryId: Long, createdAt: Long): String = "lf:$entryId:$createdAt"

    /**
     * Editing a row keeps the reference it already answers to, so a re-portioned web row is pushed
     * back on its own ref; only a row with no mark derives one from its identity.
     */
    fun forEdit(existing: SyncMark?, entryId: Long, createdAt: Long): String =
        existing?.ref ?: derived(entryId, createdAt)

    fun newEntryRef(): String = UUID.randomUUID().toString().lowercase(Locale.US)

    fun water(date: String): String = "water:$date"

    fun weight(date: String): String = "weight:$date"

    fun rejection(ref: String): String = "sync:reject:$ref"

    fun isReserved(ref: String): Boolean = ref.startsWith("sync:")
}

/**
 * Port of the LP3 client's proven origin rule: http/https, a host, no credentials, query or
 * fragment, and no path. The stored value has no trailing slash; the client appends `/trpc/...`.
 */
object ServerOrigin {
    fun normalize(value: String): String {
        val uri = try {
            URI(value.trim())
        } catch (_: java.net.URISyntaxException) {
            throw IllegalArgumentException(INVALID)
        }
        require(uri.scheme == "http" || uri.scheme == "https") { INVALID }
        require(!uri.host.isNullOrBlank()) { INVALID }
        require(uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null) {
            "Server URL must not contain credentials, a query or a fragment."
        }
        require(uri.path.isNullOrEmpty() || uri.path == "/") {
            "Enter the server origin, without /trpc or another path."
        }
        return uri.toString().trimEnd('/')
    }

    private const val INVALID = "Enter an http:// or https:// server origin."
}

/** The queue's pure selection rules. The store supplies the marks, markless rows included. */
object SyncQueue {
    const val RETENTION_MS: Long = 30L * 24L * 60L * 60L * 1_000L

    fun pending(marks: List<SyncMark>): List<SyncMark> =
        marks.filter { it.state == SyncState.QUEUED || it.state == SyncState.TOMBSTONE }

    /**
     * The dates with no weight mark of any state, oldest first, at most [limit]. A rejected or
     * pushed mark still means the date was handled: only a date that has never been marked is
     * selected for its derived `weight:<date>` reference, so no day is duplicated or re-pushed.
     */
    fun unmarkedWeights(
        dates: List<String>,
        marks: List<SyncMark>,
        limit: Int,
    ): List<String> {
        if (limit <= 0) return emptyList()
        val marked = marks.asSequence()
            .filter { it.kind == SyncKind.WEIGHT }
            .map { it.ref.removePrefix("weight:") }
            .toSet()
        return dates.distinct().sorted().filter { it !in marked }.take(limit)
    }

    /**
     * Weight references whose date no longer has a row. They are deleted rather than retried: a
     * queued mark cannot be sent once its value is gone.
     */
    fun orphanWeightRefs(marks: List<SyncMark>, storedDates: Set<String>): List<String> =
        marks.asSequence()
            .filter { it.kind == SyncKind.WEIGHT }
            .filter { it.ref.removePrefix("weight:") !in storedDates }
            .map { it.ref }
            .toList()

    fun prunable(
        marks: List<SyncMark>,
        now: Long,
        retentionMs: Long = RETENTION_MS,
    ): List<SyncMark> = marks.filter {
        it.state == SyncState.TOMBSTONE_PUSHED && now - it.at > retentionMs
    }

    /**
     * Any local edit queues the row again. A rejection is final only until the row is edited;
     * editing a pushed row is also a new client change. The prior state is deliberately discarded.
     */
    fun edited(): SyncState = SyncState.QUEUED
}

/** The wire vocabulary is lowercase and `SNACKS` is `snack`; an unknown value is never guessed. */
object SyncMeals {
    fun toWire(meal: String): String? = when (meal.uppercase(Locale.US)) {
        "BREAKFAST" -> "breakfast"
        "LUNCH" -> "lunch"
        "DINNER" -> "dinner"
        "SNACKS", "SNACK" -> "snack"
        else -> null
    }

    fun fromWire(meal: String): String? = when (meal.lowercase(Locale.US)) {
        "breakfast" -> "BREAKFAST"
        "lunch" -> "LUNCH"
        "dinner" -> "DINNER"
        "snack", "snacks" -> "SNACKS"
        else -> null
    }
}

/** When one foreground attempt is due. No connectivity callback exists under the SDK. */
object SyncGate {
    const val ATTEMPT_INTERVAL_MS: Long = 60L * 60L * 1_000L
    const val DEBOUNCE_MS: Long = 60L * 1_000L

    fun shouldAttempt(
        enabled: Boolean,
        originStored: Boolean,
        pending: Int,
        lastAttemptAt: Long?,
        now: Long,
    ): Boolean = enabled && originStored &&
        (pending > 0 || lastAttemptAt == null || now - lastAttemptAt > ATTEMPT_INTERVAL_MS)

    fun shouldStartAfterRecentAttempt(
        lastAttemptAt: Long?,
        now: Long,
        debounceMs: Long = DEBOUNCE_MS,
    ): Boolean = lastAttemptAt == null || now - lastAttemptAt >= debounceMs
}

/**
 * Process-level guard shared by Home and Settings: opening a second screen seconds after the
 * first must not start a second request while the first is still in flight. The database's
 * `sync:attempt` covers the longer window; this covers the gap before an attempt completes.
 */
object SyncForeground {
    private var startedAt: Long? = null

    @Synchronized
    fun start(now: Long, debounceMs: Long = SyncGate.DEBOUNCE_MS): Boolean {
        val last = startedAt
        if (last != null && now - last < debounceMs) return false
        startedAt = now
        return true
    }

    @Synchronized
    fun reset() {
        startedAt = null
    }
}

/** Everything the status line needs, read from the marks and the rows they point at. */
data class SyncStatusView(
    val enabled: Boolean,
    val origin: String?,
    val pending: Int,
    val lastSuccessDay: String?,
    val failure: String?,
    val rejectedCount: Int,
    val firstRejectionReason: String?,
)

/**
 * The complete failure vocabulary the row renders. Precedence is deliberate: off first, then the
 * three server refusals, then rejected rows, then the queue, then the last success.
 */
object SyncStatusLine {
    fun of(view: SyncStatusView): String {
        if (!view.enabled || view.origin.isNullOrBlank()) return "OFF"
        when (val failure = view.failure) {
            "token_refused" -> return "TOKEN REFUSED"
            "no_history" -> return "SERVER HAS NO HISTORY"
            null -> Unit
            else -> if (failure.startsWith("protocol:")) {
                val reported = failure.removePrefix("protocol:").toIntOrNull() ?: 0
                return "SERVER SPEAKS PROTOCOL $reported"
            } else {
                return "SERVER UNREACHABLE — ${view.pending} PENDING"
            }
        }
        if (view.rejectedCount > 0) {
            return "${view.rejectedCount} REJECTED — ${view.firstRejectionReason ?: "UNKNOWN"}"
        }
        if (view.pending > 0) return "${view.pending} PENDING"
        view.lastSuccessDay?.let { return "SYNCED $it" }
        return "ON"
    }
}

/** One local entry, reduced to what reconciliation compares. */
data class LocalEntry(
    val id: Long,
    val ref: String,
    val updatedAt: Long,
    /** True when a local change (or a rejection) must not be overwritten by the server. */
    val queued: Boolean,
)

data class DayDecision(
    val insert: List<ServerEntry>,
    val adopt: List<Pair<Long, ServerEntry>>,
    val deleteIds: List<Long>,
    val waterAdopt: Double?,
    val weightAdopt: Double?,
)

/** The five reconcile rules from `docs/sync-protocol.md`, in contract order. */
object SyncReconcile {
    fun decide(
        local: List<LocalEntry>,
        day: ServerDay,
        marks: List<SyncMark>,
    ): DayDecision {
        val byRef = local.associateBy { it.ref }
        val insert = mutableListOf<ServerEntry>()
        val adopt = mutableListOf<Pair<Long, ServerEntry>>()
        day.entries.forEach { server ->
            val match = byRef[server.ref]
            when {
                match == null -> insert += server
                match.queued -> Unit
                server.updatedAt > match.updatedAt -> adopt += match.id to server
            }
        }
        val deleteIds = day.deleted.mapNotNull { ref ->
            byRef[ref]?.takeUnless { it.queued }?.id
        }
        val waterQueued = marks.any {
            it.ref == SyncRefs.water(day.date) && it.state == SyncState.QUEUED
        }
        val weightQueued = marks.any {
            it.ref == SyncRefs.weight(day.date) && it.state == SyncState.QUEUED
        }
        return DayDecision(
            insert = insert,
            adopt = adopt,
            deleteIds = deleteIds,
            waterAdopt = day.waterMl?.takeUnless { waterQueued },
            weightAdopt = day.weightKg?.takeUnless { weightQueued },
        )
    }
}

// ---- wire-neutral models ----

data class PushEntry(
    val ref: String,
    val delete: Boolean,
    val updatedAt: Long,
    val date: String,
    val meal: String,
    val name: String,
    val grams: Double,
    val sourceRef: String?,
    val totals: SyncTotals?,
)

data class SyncTotals(
    val kcal: Double?,
    val proteinG: Double?,
    val carbsG: Double?,
    val fatG: Double?,
    val fiberG: Double?,
    val sugarG: Double?,
    val sodiumMg: Double?,
    val micros: Map<String, SyncMicro>,
    /** Only `device.state` uses this; entry totals never carry a ceiling. */
    val netCarbCeilingG: Double? = null,
)

data class SyncMicro(val name: String, val unit: String, val value: Double?)

data class PushBatch(
    val entries: List<PushEntry>,
    val water: List<WaterWrite>,
    val weights: List<WeightWrite>,
)

data class WaterWrite(val date: String, val ml: Double, val updatedAt: Long)

data class WeightWrite(val date: String, val kg: Double, val updatedAt: Long)

data class PushResult(
    val accepted: List<String>,
    val stale: List<String>,
    val deleted: List<String>,
    val water: List<String>,
    val weights: List<String>,
    val rejected: List<Rejection>,
)

data class Rejection(val ref: String, val reason: String)

data class ServerEntry(
    val ref: String,
    val date: String,
    val meal: String,
    val name: String,
    val grams: Double,
    val totals: SyncTotals?,
    val updatedAt: Long,
)

data class ServerDay(
    val date: String,
    val entries: List<ServerEntry>,
    val deleted: List<String>,
    val waterMl: Double?,
    val weightKg: Double?,
)

data class ServerState(
    val serverDate: String,
    val targets: SyncTotals?,
    val planName: String?,
    val waterGoalMl: Double?,
    val weightKg: Double?,
)

/**
 * The server's answer to `device.handshake`. [today] exists to warn when phone and server
 * disagree; it is never used to correct the phone's local day.
 */
data class Handshake(val protocol: Int, val capabilities: List<String>, val today: String?)

data class PendingBatch(
    val entries: List<PushEntry>,
    val water: List<WaterWrite>,
    val weights: List<WeightWrite>,
) {
    val size: Int get() = entries.size + water.size + weights.size
    val isEmpty: Boolean get() = entries.isEmpty() && water.isEmpty() && weights.isEmpty()
}

// ---- nutrient vectors on the wire ----

/** Whole-portion totals as the row shows them, not per 100 g. Missing stays missing. */
fun NutrientAmounts.toSyncTotals(): SyncTotals = SyncTotals(
    kcal = energyKcal,
    proteinG = proteinG,
    carbsG = carbohydrateG,
    fatG = fatG,
    fiberG = fibreG,
    sugarG = sugarsG,
    sodiumMg = sodiumMg,
    micros = buildMap {
        potassiumMg?.let { put("potassium_mg", SyncMicro("Potassium", "mg", it)) }
        calciumMg?.let { put("calcium_mg", SyncMicro("Calcium", "mg", it)) }
        ironMg?.let { put("iron_mg", SyncMicro("Iron", "mg", it)) }
        magnesiumMg?.let { put("magnesium_mg", SyncMicro("Magnesium", "mg", it)) }
        zincMg?.let { put("zinc_mg", SyncMicro("Zinc", "mg", it)) }
        vitaminAMcg?.let { put("vitamin_a_mcg", SyncMicro("Vitamin A", "µg", it)) }
        vitaminCMg?.let { put("vitamin_c_mg", SyncMicro("Vitamin C", "mg", it)) }
        vitaminDMcg?.let { put("vitamin_d_mcg", SyncMicro("Vitamin D", "µg", it)) }
        vitaminB12Mcg?.let { put("vitamin_b12_mcg", SyncMicro("Vitamin B12", "µg", it)) }
        folateMcg?.let { put("folate_mcg", SyncMicro("Folate", "µg", it)) }
    },
)

fun SyncTotals.toNutrientAmounts(): NutrientAmounts = NutrientAmounts(
    energyKcal = kcal,
    proteinG = proteinG,
    carbohydrateG = carbsG,
    fatG = fatG,
    fibreG = fiberG,
    sugarsG = sugarG,
    sodiumMg = sodiumMg,
    potassiumMg = micros["potassium_mg"]?.value,
    calciumMg = micros["calcium_mg"]?.value,
    ironMg = micros["iron_mg"]?.value,
    magnesiumMg = micros["magnesium_mg"]?.value,
    zincMg = micros["zinc_mg"]?.value,
    vitaminAMcg = micros["vitamin_a_mcg"]?.value,
    vitaminCMg = micros["vitamin_c_mg"]?.value,
    vitaminDMcg = micros["vitamin_d_mcg"]?.value,
    vitaminB12Mcg = micros["vitamin_b12_mcg"]?.value,
    folateMcg = micros["folate_mcg"]?.value,
)
