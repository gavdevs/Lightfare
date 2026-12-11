package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class SyncStatusTest {
    private fun view(
        enabled: Boolean = true,
        origin: String? = "http://isengard:8091",
        pending: Int = 0,
        success: String? = null,
        failure: String? = null,
        rejected: Int = 0,
        reason: String? = null,
    ) = SyncStatusView(
        enabled = enabled,
        origin = origin,
        pending = pending,
        lastSuccessDay = success,
        failure = failure,
        rejectedCount = rejected,
        firstRejectionReason = reason,
    )

    @Test
    fun offIsTheOnlyLineWhenNothingIsConfigured() {
        assertEquals("OFF", SyncStatusLine.of(view(enabled = false)))
        assertEquals("OFF", SyncStatusLine.of(view(origin = null)))
    }

    @Test
    fun aSuccessNamesItsDay() {
        assertEquals("SYNCED 2026-12-11", SyncStatusLine.of(view(success = "2026-12-11")))
    }

    @Test
    fun pendingCountsTheQueue() {
        assertEquals("3 ENTRIES PENDING", SyncStatusLine.of(view(pending = 3)))
    }

    @Test
    fun eachServerFailureHasItsOwnWords() {
        assertEquals(
            "SERVER UNREACHABLE — 3 PENDING",
            SyncStatusLine.of(view(pending = 3, failure = "unreachable")),
        )
        assertEquals("TOKEN REFUSED", SyncStatusLine.of(view(failure = "token_refused")))
        assertEquals(
            "SERVER SPEAKS PROTOCOL 2",
            SyncStatusLine.of(view(failure = "protocol:2")),
        )
        assertEquals(
            "SERVER SPEAKS PROTOCOL 0",
            SyncStatusLine.of(view(failure = "protocol:0")),
        )
    }

    @Test
    fun aRejectionNamesTheFirstReason() {
        assertEquals(
            "2 REJECTED — grams must be > 0",
            SyncStatusLine.of(view(rejected = 2, reason = "grams must be > 0")),
        )
    }

    @Test
    fun thePrecedenceMatchesTheContract() {
        // Off beats everything.
        assertEquals("OFF", SyncStatusLine.of(view(enabled = false, failure = "token_refused")))
        // A refused token beats a protocol mismatch, which beats unreachable.
        assertEquals(
            "TOKEN REFUSED",
            SyncStatusLine.of(view(failure = "token_refused", pending = 1)),
        )
        assertEquals(
            "SERVER SPEAKS PROTOCOL 2",
            SyncStatusLine.of(view(failure = "protocol:2", pending = 1)),
        )
        assertEquals(
            "SERVER UNREACHABLE — 1 PENDING",
            SyncStatusLine.of(view(failure = "unreachable", pending = 1, rejected = 2)),
        )
        // A rejection beats pending, which beats success, which beats a configured but idle app.
        assertEquals(
            "2 REJECTED — reason",
            SyncStatusLine.of(view(rejected = 2, reason = "reason", pending = 1, success = "2026-12-11")),
        )
        assertEquals(
            "1 ENTRIES PENDING",
            SyncStatusLine.of(view(pending = 1, success = "2026-12-11")),
        )
        assertEquals("ON", SyncStatusLine.of(view()))
    }
}
