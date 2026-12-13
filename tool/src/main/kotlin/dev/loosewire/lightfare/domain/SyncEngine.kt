package dev.loosewire.lightfare.domain

import dev.loosewire.lightfare.data.remote.SyncClient

sealed interface SyncFailureKind {
    data object Unreachable : SyncFailureKind
    data object TokenRefused : SyncFailureKind
    data class Protocol(val reported: Int) : SyncFailureKind
    data class Rejected(val ref: String, val reason: String) : SyncFailureKind

    /** The server came up but advertises no history read, so there is nothing to ask it for. */
    data object NoHistory : SyncFailureKind
}

sealed interface SyncAnswer<out T> {
    data class Ok<T>(val value: T) : SyncAnswer<T>
    data class Failed(val failure: SyncFailureKind, val detail: String) : SyncAnswer<Nothing>
}

/** The network seam. Production is [SyncClient]; the JVM tests bind it to a loopback stub. */
interface SyncRemote {
    suspend fun handshake(): SyncAnswer<Handshake>
    suspend fun push(batch: PushBatch): SyncAnswer<PushResult>
    suspend fun days(from: String, to: String): SyncAnswer<List<ServerDay>>
    suspend fun state(): SyncAnswer<ServerState>
}

/** The storage seam. Room is only one binding; the engine's rules stay on the JVM. */
interface SyncStore {
    suspend fun config(): SyncConfig
    suspend fun pendingBatch(limit: Int): PendingBatch
    suspend fun pendingCount(): Int
    suspend fun status(now: Long): String
    suspend fun applyPush(batch: PendingBatch, result: PushResult, now: Long)
    suspend fun applyDays(days: List<ServerDay>, now: Long)
    suspend fun applyState(state: ServerState, now: Long)
    suspend fun pruneTombstones(now: Long)
    suspend fun recordAttempt(outcome: SyncFailureKind?, today: String, protocol: Int?, now: Long)
}

/** `ok` is false for every failure the status line names, so a caller can show one line itself. */
data class SyncReport(val status: String, val ok: Boolean = true)

/**
 * One attempt, in the contract's order: handshake, push the queue once, pull a bounded window,
 * read the plan, record the outcome. There is no loop, no delay and no retry: a failure ends the
 * attempt and the unchanged marks are what the next foreground sends.
 *
 * A [SyncTrigger.DAY] attempt is the diary's own pull: it reads the one open date and stops there.
 * It pushes nothing and reads no plan — the next automatic attempt owns the queue.
 */
class SyncEngine(
    private val store: SyncStore,
    private val remote: SyncRemote,
    private val clock: () -> Long = System::currentTimeMillis,
    private val today: () -> String = DayKey::today,
) {
    suspend fun run(
        trigger: SyncTrigger = SyncTrigger.AUTOMATIC,
        openDate: String? = null,
    ): SyncReport {
        val now = clock()
        val config = store.config()
        if (!config.enabled || config.origin.isNullOrBlank()) return SyncReport("OFF")

        // The phone's own day is the window and the recorded day; the server's `today` is only a
        // disagreement warning and never corrects either.
        val day = today()
        val handshake = when (val answer = remote.handshake()) {
            is SyncAnswer.Ok -> answer.value
            is SyncAnswer.Failed -> return failed(answer.failure, day, now)
        }
        if (handshake.protocol != 1) {
            return failed(SyncFailureKind.Protocol(handshake.protocol), day, now)
        }

        val capabilities = handshake.capabilities
        val range = SyncWindow.range(trigger, day, openDate)

        if (trigger == SyncTrigger.DAY) {
            return pullSingleDay(range, capabilities, day, handshake.protocol, now)
        }

        val pending = store.pendingBatch(MAX_PUSH_MARKS)
        if (!pending.isEmpty) {
            val batch = PushBatch(pending.entries, pending.water, pending.weights)
            when (val answer = remote.push(batch)) {
                is SyncAnswer.Ok -> store.applyPush(pending, answer.value, now)
                is SyncAnswer.Failed -> return failed(answer.failure, day, now)
            }
        }

        if ("days" in capabilities) {
            when (val answer = remote.days(range.from, range.to)) {
                is SyncAnswer.Ok -> store.applyDays(answer.value, now)
                is SyncAnswer.Failed -> return failed(answer.failure, day, now)
            }
        } else if (trigger == SyncTrigger.EXPLICIT) {
            // The owner asked for history the server cannot serve; that is an answer, not a no-op.
            return failed(SyncFailureKind.NoHistory, day, now)
        }

        if ("targets" in capabilities) {
            val state = when (val answer = remote.state()) {
                is SyncAnswer.Ok -> answer.value
                is SyncAnswer.Failed -> return failed(answer.failure, day, now)
            }
            store.applyState(state, now)
        }

        store.pruneTombstones(now)
        store.recordAttempt(null, day, handshake.protocol, now)
        return SyncReport(store.status(clock()))
    }

    /** The diary's `SYNC DAY`: one date, one read, the same five reconcile rules. */
    private suspend fun pullSingleDay(
        range: SyncRange,
        capabilities: List<String>,
        day: String,
        protocol: Int,
        now: Long,
    ): SyncReport {
        if ("days" !in capabilities) return failed(SyncFailureKind.NoHistory, day, now)
        val days = when (val answer = remote.days(range.from, range.to)) {
            is SyncAnswer.Ok -> answer.value
            is SyncAnswer.Failed -> return failed(answer.failure, day, now)
        }
        store.applyDays(days, now)
        store.recordAttempt(null, day, protocol, now)
        return SyncReport(store.status(clock()))
    }

    private suspend fun failed(
        failure: SyncFailureKind,
        day: String,
        now: Long,
    ): SyncReport {
        val protocol = (failure as? SyncFailureKind.Protocol)?.reported
        store.recordAttempt(failure, day, protocol, now)
        return SyncReport(store.status(clock()), ok = false)
    }

    companion object {
        const val MAX_PUSH_MARKS = 250

        /**
         * The production engine. The remote is late-bound to the stored config, so turning sync
         * off or changing the origin takes effect on the next attempt without rebuilding anything.
         */
        fun forStore(
            store: SyncStore,
            clock: () -> Long = System::currentTimeMillis,
        ): SyncEngine = SyncEngine(store, ConfigRemote(store), clock)
    }

    /** Reads the config at call time; the engine never reaches the network while sync is off. */
    private class ConfigRemote(private val store: SyncStore) : SyncRemote {
        private suspend fun client(): SyncRemote? {
            val config = store.config()
            val origin = config.origin?.takeIf { it.isNotBlank() } ?: return null
            return SyncClient(origin, config.token)
        }

        private fun noOrigin() =
            SyncAnswer.Failed(SyncFailureKind.Unreachable, "no server origin")

        override suspend fun handshake(): SyncAnswer<Handshake> =
            client()?.handshake() ?: noOrigin()

        override suspend fun push(batch: PushBatch): SyncAnswer<PushResult> =
            client()?.push(batch) ?: noOrigin()

        override suspend fun days(from: String, to: String): SyncAnswer<List<ServerDay>> =
            client()?.days(from, to) ?: noOrigin()

        override suspend fun state(): SyncAnswer<ServerState> =
            client()?.state() ?: noOrigin()
    }
}
