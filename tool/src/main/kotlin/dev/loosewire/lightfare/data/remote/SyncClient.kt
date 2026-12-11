package dev.loosewire.lightfare.data.remote

import dev.loosewire.lightfare.domain.Handshake
import dev.loosewire.lightfare.domain.PushBatch
import dev.loosewire.lightfare.domain.PushResult
import dev.loosewire.lightfare.domain.ServerDay
import dev.loosewire.lightfare.domain.ServerState
import dev.loosewire.lightfare.domain.SyncAnswer
import dev.loosewire.lightfare.domain.SyncFailureKind
import dev.loosewire.lightfare.domain.SyncRemote
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class SyncRequest(
    val method: String,
    val url: String,
    val headers: Map<String, String>,
    val body: String?,
)

data class SyncResponse(val status: Int, val body: String)

/** Seam for the JVM tests: the client never touches a socket through this interface. */
fun interface SyncTransport {
    fun execute(request: SyncRequest): SyncResponse
}

/** The app's transport. No request is ever retried here; the queue owns retries. */
internal fun urlConnectionTransport(
    connectTimeoutMs: Int,
    readTimeoutMs: Int,
): SyncTransport = SyncTransport { request ->
    val connection = URL(request.url).openConnection() as HttpURLConnection
    try {
        connection.requestMethod = request.method
        connection.connectTimeout = connectTimeoutMs
        connection.readTimeout = readTimeoutMs
        connection.instanceFollowRedirects = true
        request.headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
        request.body?.let { body ->
            connection.doOutput = true
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() } ?: ""
        SyncResponse(status, body)
    } finally {
        connection.disconnect()
    }
}

/**
 * The tRPC device.* client. The origin is already normalised by [dev.loosewire.lightfare.domain.ServerOrigin];
 * a bearer header is added only when the owner stored a token. Every failure maps onto the
 * contract's four words, so the row can render it without a second vocabulary.
 */
class SyncClient(
    private val origin: String,
    private val token: String? = null,
    @Suppress("UNUSED_PARAMETER") private val clock: () -> Long = System::currentTimeMillis,
    internal val connectTimeoutMs: Int = 8_000,
    internal val readTimeoutMs: Int = 15_000,
    private val transport: SyncTransport = urlConnectionTransport(connectTimeoutMs, readTimeoutMs),
) : SyncRemote {
    private val base = origin.trimEnd('/')

    override suspend fun handshake(): SyncAnswer<Handshake> {
        val answer = execute(
            method = "GET",
            path = SyncJson.queryPath("device.handshake", null),
            body = null,
            handshake = true,
        )
        return when (answer) {
            is SyncAnswer.Failed -> answer
            is SyncAnswer.Ok -> {
                val handshake = SyncJson.parseHandshakeData(answer.value)
                when {
                    handshake == null ->
                        SyncAnswer.Failed(SyncFailureKind.Unreachable, "invalid handshake")
                    handshake.protocol != 1 ->
                        SyncAnswer.Failed(
                            SyncFailureKind.Protocol(handshake.protocol),
                            "server speaks protocol ${handshake.protocol}",
                        )
                    else -> SyncAnswer.Ok(handshake)
                }
            }
        }
    }

    override suspend fun push(batch: PushBatch): SyncAnswer<PushResult> = parse(
        execute("POST", PROCEDURE_PUSH, SyncJson.pushBody(batch), handshake = false),
        SyncJson::parsePushData,
    )

    override suspend fun days(from: String, to: String): SyncAnswer<List<ServerDay>> = parse(
        execute("GET", SyncJson.daysPath(from, to), null, handshake = false),
        SyncJson::parseDaysData,
    )

    override suspend fun state(): SyncAnswer<ServerState> = parse(
        execute("GET", SyncJson.queryPath("device.state", null), null, handshake = false),
        SyncJson::parseStateData,
    )

    private fun <T> parse(
        answer: SyncAnswer<JsonElement>,
        decode: (JsonElement?) -> T?,
    ): SyncAnswer<T> = when (answer) {
        is SyncAnswer.Failed -> answer
        is SyncAnswer.Ok -> decode(answer.value)?.let { SyncAnswer.Ok(it) }
            ?: SyncAnswer.Failed(SyncFailureKind.Unreachable, "invalid response")
    }

    private fun execute(
        method: String,
        path: String,
        body: String?,
        handshake: Boolean,
    ): SyncAnswer<JsonElement> {
        val headers = buildMap {
            put("Accept", "application/json")
            if (body != null) put("Content-Type", "application/json")
            token?.takeIf { it.isNotBlank() }?.let { put("Authorization", "Bearer $it") }
        }
        val response = try {
            transport.execute(SyncRequest(method, base + path, headers, body))
        } catch (error: IOException) {
            return SyncAnswer.Failed(SyncFailureKind.Unreachable, error.message ?: "network error")
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            return SyncAnswer.Failed(SyncFailureKind.Unreachable, error.message ?: "network error")
        }

        if (response.status == 401 || response.status == 403) {
            return SyncAnswer.Failed(SyncFailureKind.TokenRefused, "HTTP ${response.status}")
        }

        val root = runCatching { json.parseToJsonElement(response.body) }.getOrNull() as? JsonObject
        if (root != null && root["error"] != null) {
            val message = SyncJson.errorMessage(response.body) ?: "server error"
            if (handshake && SyncJson.isUnknownProcedure(message)) {
                // The server did not answer the handshake at all: protocol 0 is the honest count.
                return SyncAnswer.Failed(SyncFailureKind.Protocol(0), message)
            }
            return SyncAnswer.Failed(SyncFailureKind.Unreachable, message)
        }
        if (response.status !in 200..299) {
            return SyncAnswer.Failed(SyncFailureKind.Unreachable, "HTTP ${response.status}")
        }
        if (root == null) {
            return SyncAnswer.Failed(
                SyncFailureKind.Unreachable,
                "non-JSON response (HTTP ${response.status})",
            )
        }
        val data = (root["result"] as? JsonObject)?.get("data")
            ?: return SyncAnswer.Failed(SyncFailureKind.Unreachable, "response has no data")
        return SyncAnswer.Ok(data)
    }

    private companion object {
        const val PROCEDURE_PUSH = "/trpc/device.push"
        val json = Json { ignoreUnknownKeys = true }
    }
}
