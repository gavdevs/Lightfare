package dev.loosewire.lightfare.data.remote

import dev.loosewire.lightfare.domain.RemoteFailure
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class FatSecretClientTest {
    private class FakeTransport(
        private val handler: (HttpRequest) -> HttpResponse,
    ) : HttpTransport {
        val requests = mutableListOf<HttpRequest>()

        override fun execute(request: HttpRequest): HttpResponse {
            requests += request
            return handler(request)
        }
    }

    private val searchBody = """
        {
          "foods_search": {
            "results": {
              "food": {
                "food_id": "1",
                "food_name": "Apple",
                "servings": {
                  "serving": {
                    "serving_description": "100 g",
                    "metric_serving_amount": "100",
                    "metric_serving_unit": "g",
                    "calories": "52"
                  }
                }
              }
            }
          }
        }
    """.trimIndent()

    private fun tokenBody(token: String) =
        """{"access_token":"$token","token_type":"Bearer","expires_in":86400}"""

    @Test
    fun theTokenIsMintedOnceAndReusedAcrossSearches() = runBlocking {
        var tokenCount = 0
        val transport = FakeTransport { request ->
            if (request.method == "POST") {
                tokenCount++
                HttpResponse(200, tokenBody("token-$tokenCount"))
            } else {
                HttpResponse(200, searchBody)
            }
        }
        val client = FatSecretClient(FatSecretConfig("id", "secret"), transport)

        assertIs<RemoteResult.Ok<List<RemoteFood>>>(client.search("apple"))
        assertIs<RemoteResult.Ok<List<RemoteFood>>>(client.search("apple"))

        assertEquals(1, tokenCount)
        assertEquals(
            "token-1",
            transport.requests.first { it.method == "GET" }.headers["Authorization"]?.removePrefix("Bearer "),
        )
    }

    @Test
    fun aTokenIsRefreshedShortlyBeforeItExpires() = runBlocking {
        var now = 1_000_000L
        var tokenCount = 0
        val transport = FakeTransport { request ->
            if (request.method == "POST") {
                tokenCount++
                HttpResponse(200, tokenBody("token-$tokenCount"))
            } else {
                HttpResponse(200, searchBody)
            }
        }
        val client = FatSecretClient(FatSecretConfig("id", "secret"), transport) { now }

        client.search("apple")
        now += 86_400_000L - 5 * 60_000L - 1
        client.search("apple")
        assertEquals(1, tokenCount)

        now += 2
        client.search("apple")
        assertEquals(2, tokenCount)
    }

    @Test
    fun aRejectedTokenIsRemintedOnceAndTheCallIsRetried() = runBlocking {
        var tokenCount = 0
        var gets = 0
        val transport = FakeTransport { request ->
            if (request.method == "POST") {
                tokenCount++
                HttpResponse(200, tokenBody("token-$tokenCount"))
            } else {
                gets++
                if (gets == 1) HttpResponse(401, "") else HttpResponse(200, searchBody)
            }
        }
        val client = FatSecretClient(FatSecretConfig("id", "secret"), transport)

        assertIs<RemoteResult.Ok<List<RemoteFood>>>(client.search("apple"))

        assertEquals(2, tokenCount)
        assertEquals(2, gets)
        assertEquals(
            "token-2",
            transport.requests.last().headers["Authorization"]?.removePrefix("Bearer "),
        )
    }

    @Test
    fun aDeadNetworkIsOfflineRatherThanAFailureOfTheFood() = runBlocking {
        val transport = FakeTransport { request ->
            if (request.method == "POST") {
                HttpResponse(200, tokenBody("token"))
            } else {
                throw IOException("network is unreachable")
            }
        }
        val client = FatSecretClient(FatSecretConfig("id", "secret"), transport)

        val result = client.search("apple")

        assertIs<RemoteResult.Failed>(result)
        assertEquals(RemoteFailure.OFFLINE, result.failure)
    }

    @Test
    fun rejectedCredentialsAreASignInFailure() = runBlocking {
        val transport = FakeTransport { HttpResponse(401, "") }
        val client = FatSecretClient(FatSecretConfig("id", "secret"), transport)

        val result = client.search("apple")

        assertIs<RemoteResult.Failed>(result)
        assertEquals(RemoteFailure.SIGN_IN_FAILED, result.failure)
        assertTrue(transport.requests.all { it.method == "POST" })
    }

    @Test
    fun anUnauthorisedNetworkNamesTheWhitelistFailure() = runBlocking {
        val transport = FakeTransport { request ->
            if (request.method == "POST") {
                HttpResponse(200, tokenBody("token"))
            } else {
                HttpResponse(
                    200,
                    """{"error":{"code":21,"message":"IP address is not allowed"}}""",
                )
            }
        }
        val client = FatSecretClient(FatSecretConfig("id", "secret"), transport)

        val result = client.search("apple")

        assertIs<RemoteResult.Failed>(result)
        assertEquals(RemoteFailure.NETWORK_UNAVAILABLE, result.failure)
    }

    @Test
    fun thePlatformErrorPageIsNotParsedAsJson() = runBlocking {
        val transport = FakeTransport { request ->
            if (request.method == "POST") {
                HttpResponse(200, tokenBody("token"))
            } else {
                HttpResponse(200, "<html>An error occurred while processing your request</html>")
            }
        }
        val client = FatSecretClient(FatSecretConfig("id", "secret"), transport)

        val result = client.search("apple")

        assertIs<RemoteResult.Failed>(result)
        assertEquals(RemoteFailure.NETWORK_UNAVAILABLE, result.failure)
    }

    @Test
    fun aBasicKeyCannotScanAndSaysSo() = runBlocking {
        val transport = FakeTransport { request ->
            if (request.method == "POST") {
                HttpResponse(200, tokenBody("token"))
            } else {
                HttpResponse(200, """{"error":{"code":14,"message":"Missing scope"}}""")
            }
        }
        val client = FatSecretClient(FatSecretConfig("id", "secret"), transport)

        val result = client.barcode("012345678905")

        assertIs<RemoteResult.Failed>(result)
        assertEquals(RemoteFailure.SCAN_UNSUPPORTED, result.failure)
    }

    @Test
    fun anUnknownBarcodeIsAnAnswerNotAnError() = runBlocking {
        val transport = FakeTransport { request ->
            if (request.method == "POST") {
                HttpResponse(200, tokenBody("token"))
            } else {
                HttpResponse(200, """{"error":{"code":211,"message":"No food item detected"}}""")
            }
        }
        val client = FatSecretClient(FatSecretConfig("id", "secret"), transport)

        val result = client.barcode("012345678905")

        assertIs<RemoteResult.Ok<RemoteFood?>>(result)
        assertNull(result.value)
    }

    @Test
    fun noCredentialsMeansNoNetworkRequest() = runBlocking {
        val transport = FakeTransport { error("the transport must not run") }
        val client = FatSecretClient(FatSecretConfig("id", ""), transport)

        val result = client.search("apple")

        assertIs<RemoteResult.Failed>(result)
        assertEquals(RemoteFailure.NOT_CONFIGURED, result.failure)
        assertTrue(transport.requests.isEmpty())
    }

    @Test
    fun detailRequestsTheFoodPathAndMapsTheServing() = runBlocking {
        val transport = FakeTransport { request ->
            if (request.method == "POST") {
                HttpResponse(200, tokenBody("token"))
            } else {
                HttpResponse(
                    200,
                    """
                    {"food":{"food_id":"42","food_name":"Rice","servings":{"serving":{
                      "serving_description":"1 cup","metric_serving_amount":"120",
                      "metric_serving_unit":"g","calories":"400"
                    }}}}
                    """.trimIndent(),
                )
            }
        }
        val client = FatSecretClient(FatSecretConfig("id", "secret"), transport)

        val result = client.detail("42")

        assertIs<RemoteResult.Ok<RemoteFood>>(result)
        assertEquals("Rice", result.value.name)
        assertEquals(120.0, result.value.servings.single().grams)
        assertTrue(transport.requests.last().url.contains("/rest/food/v3"))
        assertTrue(transport.requests.last().url.contains("food_id=42"))
    }

    private fun proxyClient(transport: HttpTransport) = FatSecretClient(
        FatSecretConfig(proxyUrl = "https://lightfare-api.example", direct = false),
        transport,
    )

    @Test
    fun proxyModeCallsTheWorkersPathsAndMintsNoToken() = runBlocking {
        val foodBody = """
            {"food":{"food_id":"42","food_name":"Rice","servings":{"serving":{
              "serving_description":"1 cup","metric_serving_amount":"120",
              "metric_serving_unit":"g","calories":"400"
            }}}}
        """.trimIndent()
        val transport = FakeTransport { request ->
            when {
                request.url.contains("/v1/food/") -> HttpResponse(200, foodBody)
                request.url.contains("/v1/barcode/") -> HttpResponse(200, foodBody)
                else -> HttpResponse(200, searchBody)
            }
        }
        val client = proxyClient(transport)

        assertIs<RemoteResult.Ok<List<RemoteFood>>>(client.search("peanut butter"))
        assertIs<RemoteResult.Ok<RemoteFood>>(client.detail("42"))
        assertIs<RemoteResult.Ok<RemoteFood?>>(client.barcode("049000000443"))

        assertEquals(
            listOf(
                "https://lightfare-api.example/v1/search?q=peanut+butter",
                "https://lightfare-api.example/v1/food/42",
                "https://lightfare-api.example/v1/barcode/0049000000443",
            ),
            transport.requests.map { it.url },
        )
        assertTrue(transport.requests.all { it.method == "GET" })
        assertTrue(transport.requests.all { it.headers["Authorization"] == null })
    }

    @Test
    fun aWorkerRateLimitIsTheProviderUnavailable() = runBlocking {
        val transport = FakeTransport {
            HttpResponse(429, """{"error":"rate_limited","detail":"daily budget"}""")
        }

        val result = proxyClient(transport).search("apple")

        assertIs<RemoteResult.Failed>(result)
        assertEquals(RemoteFailure.NETWORK_UNAVAILABLE, result.failure)
    }

    @Test
    fun anUnconfiguredWorkerIsTheUnauthorisedNotice() = runBlocking {
        val transport = FakeTransport { HttpResponse(503, """{"error":"not_configured"}""") }

        val result = proxyClient(transport).search("apple")

        assertIs<RemoteResult.Failed>(result)
        assertEquals(RemoteFailure.SIGN_IN_FAILED, result.failure)
    }

    @Test
    fun aWorkerUnknownBarcodeIsNoMatch() = runBlocking {
        val transport = FakeTransport { HttpResponse(404, """{"error":"unknown_barcode"}""") }

        val result = proxyClient(transport).barcode("049000000443")

        assertIs<RemoteResult.Ok<RemoteFood?>>(result)
        assertNull(result.value)
    }

    @Test
    fun bothModesAreConfiguredByThePathTheyActuallyUse() {
        assertTrue(FatSecretConfig("id", "secret", direct = true).configured)
        assertFalse(FatSecretConfig("id", "", direct = true).configured)
        assertTrue(FatSecretConfig(proxyUrl = "https://proxy.example", direct = false).configured)
        assertFalse(FatSecretConfig(direct = false).configured)
    }
}
