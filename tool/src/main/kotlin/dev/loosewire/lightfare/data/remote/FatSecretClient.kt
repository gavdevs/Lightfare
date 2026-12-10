package dev.loosewire.lightfare.data.remote

import dev.loosewire.lightfare.domain.RemoteFailure
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Base64

/**
 * How this build reaches Fat Secret. A distributed build is [direct] = false and asks the proxy
 * in `api/` by URL carrying no credentials at all; the owner's own build is [direct] = true and
 * holds the client-credentials pair. [configured] is true when the chosen path can answer.
 */
data class FatSecretConfig(
    val clientId: String = "",
    val clientSecret: String = "",
    val proxyUrl: String = "",
    val direct: Boolean = true,
) {
    val configured: Boolean
        get() = if (direct) {
            clientId.isNotBlank() && clientSecret.isNotBlank()
        } else {
            proxyUrl.isNotBlank()
        }
}

data class HttpRequest(
    val method: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val body: String? = null,
)

data class HttpResponse(val status: Int, val body: String) {
    val ok: Boolean get() = status in 200..299
}

/** Seam for the JVM tests: the client never touches the network in a unit test. */
fun interface HttpTransport {
    fun execute(request: HttpRequest): HttpResponse
}

/** The app's only transport. Four separate timeout values are deliberately absent: 5 s / 8 s. */
class UrlConnectionTransport : HttpTransport {
    override fun execute(request: HttpRequest): HttpResponse {
        val connection = URL(request.url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = request.method
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = true
            request.headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
            request.body?.let { body ->
                connection.doOutput = true
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() } ?: ""
            return HttpResponse(status, body)
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val CONNECT_TIMEOUT_MS = 5_000
        const val READ_TIMEOUT_MS = 8_000
    }
}

sealed interface RemoteResult<out T> {
    data class Ok<T>(val value: T) : RemoteResult<T>
    data class Failed(val failure: RemoteFailure, val detail: String = "") : RemoteResult<Nothing>
}

/**
 * The network seam [RemoteFoodSearch] holds, so a test can prove it is never called when the
 * owner has the setting off.
 */
interface FoodProvider {
    val configured: Boolean
    suspend fun search(expression: String): RemoteResult<List<RemoteFood>>
    suspend fun detail(foodId: String): RemoteResult<RemoteFood>
    suspend fun barcode(code: String): RemoteResult<RemoteFood?>
}

/**
 * Fat Secret Platform client, ported from HealthForge's working implementation. In direct mode it
 * mints a client-credentials token in the `premier barcode` scope and calls the upstream REST
 * paths; a token is minted once and cached until five minutes before expiry, and a 401
 * (or error 13) re-mints it exactly once. No other retries. In proxy mode it calls the `api/`
 * Worker's `/v1/...` paths and mints nothing: the credentials are Worker secrets.
 */
class FatSecretClient(
    private val config: FatSecretConfig,
    private val transport: HttpTransport = UrlConnectionTransport(),
    private val clock: () -> Long = System::currentTimeMillis,
) : FoodProvider {
    private var token: Token? = null

    override val configured: Boolean get() = config.configured

    override suspend fun search(expression: String): RemoteResult<List<RemoteFood>> {
        val call = if (config.direct) {
            authorized(
                endpoint(
                    SEARCH_PATH,
                    mapOf(
                        "search_expression" to expression,
                        "max_results" to MAX_RESULTS.toString(),
                        "format" to "json",
                    ),
                ),
            )
        } else {
            proxy(SEARCH_PROXY + "?q=" + encode(expression))
        }
        if (call is Call.Failure) return call.asFailed()
        val parsed = parseSearch((call as Call.Success).json)
            ?: return RemoteResult.Failed(RemoteFailure.ERROR, "unrecognized Fat Secret search response")
        return RemoteResult.Ok(parsed)
    }

    override suspend fun detail(foodId: String): RemoteResult<RemoteFood> {
        val call = if (config.direct) {
            authorized(endpoint(FOOD_PATH, mapOf("food_id" to foodId, "format" to "json")))
        } else {
            proxy(FOOD_PROXY + encode(foodId))
        }
        if (call is Call.Failure) return call.asFailed()
        val food = parseFood((call as Call.Success).json)
            ?: return RemoteResult.Failed(RemoteFailure.ERROR, "no usable serving for Fat Secret food $foodId")
        return RemoteResult.Ok(food)
    }

    /** Not found is an answer (null); a Basic key's missing scope is [RemoteFailure.SCAN_UNSUPPORTED]. */
    override suspend fun barcode(code: String): RemoteResult<RemoteFood?> {
        val gtin = toGtin13(code)
            ?: return RemoteResult.Failed(RemoteFailure.ERROR, "not a barcode: $code")
        val call = if (config.direct) {
            authorized(
                endpoint(
                    BARCODE_PATH,
                    mapOf("barcode" to gtin, "region" to "US", "format" to "json"),
                ),
            )
        } else {
            proxy(BARCODE_PROXY + encode(gtin))
        }
        if (call is Call.Failure) {
            if (call.isNotFound()) return RemoteResult.Ok(null)
            return call.asFailed()
        }
        val food = parseFood((call as Call.Success).json)
            ?: return RemoteResult.Ok(null)
        return RemoteResult.Ok(food)
    }

    /** One proxy request: no token, and the Worker's JSON error reason is the notice to draw. */
    private fun proxy(pathAndQuery: String): Call {
        val base = config.proxyUrl.trim().trimEnd('/')
        if (base.isEmpty()) return Call.Failure(RemoteFailure.NOT_CONFIGURED, "no proxy url")
        return httpJson(
            HttpRequest(
                method = "GET",
                url = base + pathAndQuery,
                headers = mapOf("Accept" to "application/json"),
            ),
            proxy = true,
        )
    }

    private suspend fun authorized(url: String): Call {
        val first = accessToken()
        if (first is TokenResult.Failed) {
            return Call.Failure(first.failure, first.detail)
        }
        var response = get(url, (first as TokenResult.Ok).value)
        if (response is Call.Failure && (response.status == 401 || response.code == CODE_INVALID_TOKEN)) {
            token = null
            val retry = accessToken()
            if (retry is TokenResult.Failed) {
                return Call.Failure(RemoteFailure.SIGN_IN_FAILED, retry.detail)
            }
            response = get(url, (retry as TokenResult.Ok).value)
        }
        return response
    }

    private fun get(url: String, bearer: String): Call = httpJson(
        HttpRequest(
            method = "GET",
            url = url,
            headers = mapOf(
                "Authorization" to "Bearer $bearer",
                "Accept" to "application/json",
            ),
        ),
    )

    private suspend fun accessToken(): TokenResult {
        val cached = token
        if (cached != null && cached.expiresAt > clock()) return TokenResult.Ok(cached.value)
        if (!config.configured) return TokenResult.Failed(RemoteFailure.NOT_CONFIGURED, "no credentials")

        val basic = Base64.getEncoder()
            .encodeToString("${config.clientId}:${config.clientSecret}".toByteArray(Charsets.UTF_8))
        val call = httpJson(
            HttpRequest(
                method = "POST",
                url = TOKEN_URL,
                headers = mapOf(
                    "Authorization" to "Basic $basic",
                    "Content-Type" to "application/x-www-form-urlencoded",
                    "Accept" to "application/json",
                ),
                body = "grant_type=client_credentials&scope=" + encode(TOKEN_SCOPE),
            ),
        )
        if (call is Call.Failure) {
            return TokenResult.Failed(RemoteFailure.SIGN_IN_FAILED, call.detail)
        }
        val json = (call as Call.Success).json as? JsonObject
            ?: return TokenResult.Failed(RemoteFailure.SIGN_IN_FAILED, "unrecognized token response")
        val access = json["access_token"].textOrNull()
            ?: return TokenResult.Failed(RemoteFailure.SIGN_IN_FAILED, "token response has no access_token")
        val expiresInMs = (json["expires_in"].numberOrNull() ?: 3600.0).times(1_000.0).toLong()
        val margin = minOf(TOKEN_MARGIN_MS, expiresInMs / 2)
        token = Token(access, clock() + expiresInMs - margin)
        return TokenResult.Ok(access)
    }

    private fun httpJson(request: HttpRequest, proxy: Boolean = false): Call {
        val response = try {
            transport.execute(request)
        } catch (error: IOException) {
            return Call.Failure(RemoteFailure.OFFLINE, error.message ?: "network error")
        }
        if (PLATFORM_ERROR.containsMatchIn(response.body)) {
            return Call.Failure(RemoteFailure.NETWORK_UNAVAILABLE, "Fat Secret platform error page", response.status)
        }
        val json = runCatching { JSON.parseToJsonElement(response.body) }.getOrNull()
            ?: return Call.Failure(
                if (response.status == 401 || response.status == 403) {
                    RemoteFailure.SIGN_IN_FAILED
                } else {
                    RemoteFailure.ERROR
                },
                "non-JSON response (HTTP ${response.status})",
                response.status,
            )
        apiError(json)?.let { error ->
            val failure = if (proxy) proxyFailure(error.code) else failureFor(error.code)
            return Call.Failure(failure, error.message, response.status, error.code)
        }
        if (!response.ok) {
            return Call.Failure(
                when {
                    response.status == 429 -> RemoteFailure.NETWORK_UNAVAILABLE
                    response.status == 401 || response.status == 403 -> RemoteFailure.SIGN_IN_FAILED
                    proxy && response.status == 404 -> RemoteFailure.NOT_FOUND
                    else -> RemoteFailure.ERROR
                },
                "HTTP ${response.status}",
                response.status,
            )
        }
        return Call.Success(json)
    }

    private fun endpoint(path: String, params: Map<String, String>): String =
        BASE_URL + path + "?" + params.entries.joinToString("&") { (key, value) ->
            "${encode(key)}=${encode(value)}"
        }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun failureFor(code: String): RemoteFailure = when (code) {
        CODE_INVALID_TOKEN -> RemoteFailure.SIGN_IN_FAILED
        CODE_MISSING_SCOPE -> RemoteFailure.SCAN_UNSUPPORTED
        CODE_UNAUTHORISED_IP -> RemoteFailure.NETWORK_UNAVAILABLE
        else -> RemoteFailure.ERROR
    }

    /** The Worker's own reasons, mapped onto the notices the app already draws. */
    private fun proxyFailure(reason: String): RemoteFailure = when (reason) {
        "rate_limited" -> RemoteFailure.NETWORK_UNAVAILABLE
        "not_configured" -> RemoteFailure.SIGN_IN_FAILED
        "unknown_barcode", "not_found" -> RemoteFailure.NOT_FOUND
        else -> RemoteFailure.ERROR
    }

    private fun apiError(json: JsonElement): ApiError? {
        val obj = json as? JsonObject ?: return null
        return when (val error = obj["error"]) {
            is JsonObject -> ApiError(
                code = error["code"].textOrNull() ?: "",
                message = error["message"].textOrNull() ?: "",
            )
            is JsonPrimitive -> ApiError(error.contentOrNull ?: "", "")
            else -> null
        }
    }

    private data class Token(val value: String, val expiresAt: Long)

    private sealed interface TokenResult {
        data class Ok(val value: String) : TokenResult
        data class Failed(val failure: RemoteFailure, val detail: String) : TokenResult
    }

    private sealed interface Call {
        data class Success(val json: JsonElement) : Call
        data class Failure(
            val failure: RemoteFailure,
            val detail: String,
            val status: Int = 0,
            val code: String? = null,
        ) : Call
    }

    private fun Call.Failure.asFailed(): RemoteResult.Failed =
        RemoteResult.Failed(failure, detail)

    private fun Call.Failure.isNotFound(): Boolean =
        status == 404 || NOT_FOUND.containsMatchIn(detail)

    private data class ApiError(val code: String, val message: String)

    private fun JsonElement?.textOrNull(): String? = when (this) {
        is JsonPrimitive -> contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        else -> null
    }

    private fun JsonElement?.numberOrNull(): Double? = when (this) {
        is JsonPrimitive -> if (isString) contentOrNull?.trim()?.toDoubleOrNull() else doubleOrNull
        else -> null
    }

    private companion object {
        const val BASE_URL = "https://platform.fatsecret.com"
        const val TOKEN_URL = "https://oauth.fatsecret.com/connect/token"
        const val SEARCH_PATH = "/rest/foods/search/v3"
        const val FOOD_PATH = "/rest/food/v3"
        const val BARCODE_PATH = "/rest/food/barcode/find-by-id/v3"
        const val SEARCH_PROXY = "/v1/search"
        const val FOOD_PROXY = "/v1/food/"
        const val BARCODE_PROXY = "/v1/barcode/"
        const val TOKEN_SCOPE = "premier barcode"
        const val MAX_RESULTS = 8
        const val TOKEN_MARGIN_MS = 5 * 60_000L
        const val CODE_INVALID_TOKEN = "13"
        const val CODE_MISSING_SCOPE = "14"
        const val CODE_UNAUTHORISED_IP = "21"
        val PLATFORM_ERROR = Regex("An error occurred while processing your request", RegexOption.IGNORE_CASE)
        val NOT_FOUND = Regex("not\\s*found|no\\s+food", RegexOption.IGNORE_CASE)
        val JSON = Json { ignoreUnknownKeys = true }
    }
}
