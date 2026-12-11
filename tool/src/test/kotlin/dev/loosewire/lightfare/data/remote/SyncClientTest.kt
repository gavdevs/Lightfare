package dev.loosewire.lightfare.data.remote

import dev.loosewire.lightfare.domain.PushBatch
import dev.loosewire.lightfare.domain.PushEntry
import dev.loosewire.lightfare.domain.SyncAnswer
import dev.loosewire.lightfare.domain.SyncFailureKind
import kotlinx.coroutines.runBlocking
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SyncClientTest {
    private fun batch(grams: Double = 60.0) = PushBatch(
        entries = listOf(
            PushEntry(
                ref = "9f2c",
                delete = false,
                updatedAt = 1_765_468_800_000,
                date = "2026-12-11",
                meal = "breakfast",
                name = "Oats",
                grams = grams,
                sourceRef = null,
                totals = null,
            ),
        ),
        water = emptyList(),
        weights = emptyList(),
    )

    private fun handshakeBody(protocol: Int) =
        """{"result":{"data":{"protocol":$protocol,"capabilities":["entries"],"today":"2026-12-11"}}}"""

    private fun pushBody(vararg fields: String) =
        """{"result":{"data":{${fields.joinToString(",")}}}}"""

    @Test
    fun anAcceptedPushIsAnAnswer() {
        StubHttpServer { 200 to pushBody("\"accepted\":[\"9f2c\"]", "\"stale\":[]") }.use { stub ->
            val client = SyncClient(stub.baseUrl)
            val answer = runBlocking { client.push(batch()) }
            val ok = assertIs<SyncAnswer.Ok<*>>(answer)
            assertEquals("9f2c", (ok.value as dev.loosewire.lightfare.domain.PushResult).accepted.single())
        }
    }

    @Test
    fun aReplayedBatchIsByteIdentical() {
        StubHttpServer { 200 to pushBody("\"accepted\":[\"9f2c\"]") }.use { stub ->
            val client = SyncClient(stub.baseUrl)
            runBlocking {
                assertIs<SyncAnswer.Ok<*>>(client.push(batch()))
                assertIs<SyncAnswer.Ok<*>>(client.push(batch()))
            }
            val bodies = synchronized(stub.received) {
                stub.received.filter { it.path == "/trpc/device.push" }.map { it.body }
            }
            assertEquals(2, bodies.size)
            assertEquals(bodies[0], bodies[1])
        }
    }

    @Test
    fun aStaleAnswerIsNotAFailure() {
        StubHttpServer { 200 to pushBody("\"stale\":[\"9f2c\"]") }.use { stub ->
            val answer = runBlocking { SyncClient(stub.baseUrl).push(batch()) }
            val result = assertIs<SyncAnswer.Ok<dev.loosewire.lightfare.domain.PushResult>>(answer).value
            assertEquals(listOf("9f2c"), result.stale)
        }
    }

    @Test
    fun aRejectedAnswerKeepsItsReason() {
        StubHttpServer {
            200 to pushBody(
                "\"rejected\":[{\"clientRef\":\"9f2c\",\"reason\":\"grams must be > 0\"}]",
            )
        }.use { stub ->
            val answer = runBlocking { SyncClient(stub.baseUrl).push(batch()) }
            val result = assertIs<SyncAnswer.Ok<dev.loosewire.lightfare.domain.PushResult>>(answer).value
            assertEquals("grams must be > 0", result.rejected.single().reason)
        }
    }

    @Test
    fun a401IsATokenRefusal() {
        StubHttpServer { 401 to "{}" }.use { stub ->
            val answer = runBlocking { SyncClient(stub.baseUrl).push(batch()) }
            val failed = assertIs<SyncAnswer.Failed>(answer)
            assertEquals(SyncFailureKind.TokenRefused, failed.failure)
        }
    }

    @Test
    fun aDifferentHandshakeProtocolIsNamed() {
        StubHttpServer { 200 to handshakeBody(2) }.use { stub ->
            val answer = runBlocking { SyncClient(stub.baseUrl).handshake() }
            val failed = assertIs<SyncAnswer.Failed>(answer)
            assertEquals(SyncFailureKind.Protocol(2), failed.failure)
        }
    }

    @Test
    fun anUnknownProcedureHandshakeIsProtocolZero() {
        val body = """{"error":{"message":"No procedure found on path \"device.handshake\"","json":{"message":"No procedure found"}}}"""
        StubHttpServer { 404 to body }.use { stub ->
            val answer = runBlocking { SyncClient(stub.baseUrl).handshake() }
            val failed = assertIs<SyncAnswer.Failed>(answer)
            assertEquals(SyncFailureKind.Protocol(0), failed.failure)
        }
    }

    @Test
    fun aSilentServerTimesOutAsUnreachable() {
        val silent = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        val thread = Thread {
            runCatching {
                silent.accept().use { Thread.sleep(2_000) }
            }
        }.apply { isDaemon = true; start() }
        try {
            val client = SyncClient(
                origin = "http://127.0.0.1:${silent.localPort}",
                connectTimeoutMs = 250,
                readTimeoutMs = 250,
            )
            val answer = runBlocking { client.handshake() }
            val failed = assertIs<SyncAnswer.Failed>(answer)
            assertEquals(SyncFailureKind.Unreachable, failed.failure)
        } finally {
            runCatching { silent.close() }
            thread.interrupt()
        }
    }

    @Test
    fun aClosedPortIsUnreachable() {
        val port = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1")).use { it.localPort }
        val answer = runBlocking { SyncClient("http://127.0.0.1:$port").handshake() }
        val failed = assertIs<SyncAnswer.Failed>(answer)
        assertEquals(SyncFailureKind.Unreachable, failed.failure)
    }

    @Test
    fun theBearerHeaderExistsOnlyWithAToken() {
        var auth: String? = null
        StubHttpServer { request ->
            auth = request.headers["authorization"]
            200 to handshakeBody(1)
        }.use { stub ->
            runBlocking { SyncClient(stub.baseUrl, token = "s3cret").handshake() }
            assertEquals("Bearer s3cret", auth)
            runBlocking { SyncClient(stub.baseUrl).handshake() }
            assertEquals(null, auth)
        }
    }

    @Test
    fun aSuccessfulHandshakeAnswersItsCapabilities() {
        StubHttpServer { 200 to handshakeBody(1) }.use { stub ->
            val answer = runBlocking { SyncClient(stub.baseUrl).handshake() }
            val handshake = assertIs<SyncAnswer.Ok<dev.loosewire.lightfare.domain.Handshake>>(answer).value
            assertEquals(1, handshake.protocol)
            assertEquals(listOf("entries"), handshake.capabilities)
            assertTrue(handshake.today == "2026-12-11")
        }
    }
}
