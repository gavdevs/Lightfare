package dev.loosewire.lightfare.data.remote

import androidx.sqlite.db.SupportSQLiteQuery
import dev.loosewire.lightfare.data.CustomFoodDao
import dev.loosewire.lightfare.data.CustomFoodEntity
import dev.loosewire.lightfare.data.FoodChoice
import dev.loosewire.lightfare.data.FoodDao
import dev.loosewire.lightfare.data.FoodEntity
import dev.loosewire.lightfare.data.FoodNutrientEntity
import dev.loosewire.lightfare.data.FoodPortionEntity
import dev.loosewire.lightfare.data.FoodRepository
import dev.loosewire.lightfare.data.RemoteBarcodeDao
import dev.loosewire.lightfare.data.RemoteBarcodeEntity
import dev.loosewire.lightfare.data.RemoteFoodCache
import dev.loosewire.lightfare.data.RemoteFoodDao
import dev.loosewire.lightfare.data.RemoteFoodEntity
import dev.loosewire.lightfare.domain.FoodSource
import dev.loosewire.lightfare.domain.NutrientAmounts
import dev.loosewire.lightfare.domain.RemoteFailure
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** The bundled catalogue is local and exact, so its rows lead a mixed result list. */
class RemoteFoodSearchTest {
    private class BundledFoods(private val foods: List<FoodEntity>) : FoodDao {
        override suspend fun food(id: Long) = foods.firstOrNull { it.id == id }
        override suspend fun nutrients(foodId: Long) = emptyList<FoodNutrientEntity>()
        override suspend fun nutrientsFor(foodIds: List<Long>) = emptyList<FoodNutrientEntity>()
        override suspend fun portions(foodId: Long) = emptyList<FoodPortionEntity>()
        override suspend fun search(query: SupportSQLiteQuery) = foods
    }

    private object NoCustomFoods : CustomFoodDao {
        override suspend fun insert(food: CustomFoodEntity) = error("unused")
        override suspend fun insertIgnoring(food: CustomFoodEntity) = error("unused")
        override suspend fun search(query: String) = emptyList<CustomFoodEntity>()
        override suspend fun byId(id: Long) = error("unused")
        override suspend fun all() = error("unused")
        override suspend fun deleteAll() = error("unused")
    }

    private class MemoryRemoteFoods : RemoteFoodDao {
        val rows = mutableMapOf<String, RemoteFoodEntity>()
        override suspend fun upsert(food: RemoteFoodEntity) {
            rows[food.foodId] = food
        }

        override suspend fun byId(foodId: String) = rows[foodId]
    }

    private class MemoryRemoteBarcodes : RemoteBarcodeDao {
        val rows = mutableMapOf<String, RemoteBarcodeEntity>()
        override suspend fun upsert(link: RemoteBarcodeEntity) {
            rows[link.barcode] = link
        }

        override suspend fun byBarcode(barcode: String) = rows[barcode]
    }

    private val bundledFood = FoodEntity(
        id = 7,
        name = "Peanut butter, smooth style",
        brand = "",
        category = "Legumes and Legume Products",
        servingGrams = 32.0,
        servingLabel = "2 tbsp",
    )

    private val searchBody = """
        {"foods_search":{"results":{"food":{
          "food_id":"3384","food_name":"Peanut Butter","brand_name":"Skippy",
          "servings":{"serving":{
            "serving_description":"1 serving","metric_serving_amount":"32",
            "metric_serving_unit":"g","calories":"190"
          }}
        }}}}
    """.trimIndent()

    private val barcodeBody = """
        {"food":{
          "food_id":"50268544","food_name":"Mayonesa","brand_name":"Mccormick",
          "servings":{"serving":{
            "serving_description":"1 tbsp","metric_serving_amount":"15",
            "metric_serving_unit":"g","calories":"90"
          }}
        }}
    """.trimIndent()

    private fun search(
        transport: HttpTransport,
        foods: RemoteFoodDao = MemoryRemoteFoods(),
        barcodes: RemoteBarcodeDao = MemoryRemoteBarcodes(),
    ) = RemoteFoodSearch(
        bundled = FoodRepository(BundledFoods(listOf(bundledFood)), NoCustomFoods),
        cache = RemoteFoodCache(foods, barcodes),
        client = FatSecretClient(FatSecretConfig("id", "secret"), transport),
        enabled = { true },
    )

    /** Proves the gate: every member throws, so a single call would fail the test. */
    private object UnreachableClient : FoodProvider {
        override val configured = true
        override suspend fun search(expression: String): RemoteResult<List<RemoteFood>> =
            error("the client must not be called with the setting off")

        override suspend fun detail(foodId: String): RemoteResult<RemoteFood> =
            error("the client must not be called with the setting off")

        override suspend fun barcode(code: String): RemoteResult<RemoteFood?> =
            error("the client must not be called with the setting off")
    }

    private fun gatedSearch(
        client: FoodProvider = UnreachableClient,
        foods: RemoteFoodDao = MemoryRemoteFoods(),
        barcodes: RemoteBarcodeDao = MemoryRemoteBarcodes(),
    ) = RemoteFoodSearch(
        bundled = FoodRepository(BundledFoods(listOf(bundledFood)), NoCustomFoods),
        cache = RemoteFoodCache(foods, barcodes),
        client = client,
        enabled = { false },
    )

    private fun tokenOr(body: String): (HttpRequest) -> HttpResponse = { request ->
        if (request.method == "POST") {
            HttpResponse(200, """{"access_token":"token","token_type":"Bearer","expires_in":86400}""")
        } else {
            HttpResponse(200, body)
        }
    }

    @Test
    fun bundledMatchesComeBeforeFatSecretHits() = runBlocking {
        val found = search(HttpTransport(tokenOr(searchBody))).search("peanut butter").results

        assertEquals(
            listOf("Peanut butter, smooth style", "Peanut Butter"),
            found.map { it.name },
        )
        assertEquals(7L, found.first().foodId)
        assertEquals("3384", found.last().remoteId)
    }

    @Test
    fun aScannedHitIsCachedUnderItsCodeAndServedOfflineNextTime() = runBlocking {
        var gets = 0
        val transport = HttpTransport { request ->
            if (request.method == "POST") {
                tokenOr(barcodeBody)(request)
            } else {
                gets++
                tokenOr(barcodeBody)(request)
            }
        }
        val foods = MemoryRemoteFoods()
        val barcodes = MemoryRemoteBarcodes()
        val search = search(transport, foods, barcodes)

        val hit = assertIs<RemoteResult.Ok<FoodChoice?>>(search.barcode("049000000443"))

        assertEquals("Mayonesa", hit.value?.name)
        assertEquals("50268544", barcodes.rows["049000000443"]?.remoteFoodId)
        assertNotNull(foods.rows["50268544"])

        val again = assertIs<RemoteResult.Ok<FoodChoice?>>(search.barcode("049000000443"))

        assertEquals("Mayonesa", again.value?.name)
        assertEquals(1, gets, "the second lookup must come from the cache")
    }

    @Test
    fun anUnknownCodeIsNotStoredAsAFood() = runBlocking {
        val foods = MemoryRemoteFoods()
        val barcodes = MemoryRemoteBarcodes()
        val search = search(
            HttpTransport(tokenOr("""{"error":{"code":211,"message":"No food item detected"}}""")),
            foods,
            barcodes,
        )

        val miss = assertIs<RemoteResult.Ok<FoodChoice?>>(search.barcode("012345678905"))

        assertNull(miss.value)
        assertTrue(foods.rows.isEmpty())
        assertTrue(barcodes.rows.isEmpty())
    }

    @Test
    fun withTheSettingOffSearchReturnsBundledRowsAndNeverCallsTheClient() = runBlocking {
        val found = gatedSearch().search("peanut butter")

        assertEquals(listOf("Peanut butter, smooth style"), found.results.map { it.name })
        assertEquals(RemoteFailure.DISABLED, found.failure)
    }

    @Test
    fun withTheSettingOffABarcodeRefusesWithTheNoticeThatNamesSettings() = runBlocking {
        val refused = gatedSearch().barcode("049000000443")

        assertIs<RemoteResult.Failed>(refused)
        assertEquals(RemoteFailure.DISABLED, refused.failure)
        assertEquals("ONLINE SEARCH IS OFF · TURN IT ON IN SETTINGS", FoodSource.notice(refused.failure))
    }

    @Test
    fun withTheSettingOffAnUncachedRemoteFoodIsNotRequested() = runBlocking {
        val refused = gatedSearch().resolve(
            FoodChoice(
                foodId = null,
                name = "Peanut Butter",
                category = "Skippy",
                servingGrams = 32.0,
                servingLabel = "1 serving",
                per100g = NutrientAmounts(energyKcal = 593.0),
                remoteId = "3384",
            ),
        )

        assertIs<RemoteResult.Failed>(refused)
        assertEquals(RemoteFailure.DISABLED, refused.failure)
    }

    @Test
    fun withTheSettingOffACachedRemoteFoodStillResolves() = runBlocking {
        val foods = MemoryRemoteFoods()
        val barcodes = MemoryRemoteBarcodes()
        foods.rows["50268544"] = RemoteFoodEntity(
            foodId = "50268544",
            name = "Mayonesa",
            brand = "Mccormick",
            nutrientsJson = """{"energyKcal":600.0}""",
            servingsJson = """[{"label":"1 tbsp","grams":15.0}]""",
            fetchedAt = 0,
        )
        barcodes.rows["049000000443"] =
            RemoteBarcodeEntity("049000000443", "50268544", "Mayonesa", createdAt = 0)

        val found = gatedSearch(foods = foods, barcodes = barcodes).barcode("049000000443")

        val resolved = assertIs<RemoteResult.Ok<FoodChoice?>>(found)
        assertEquals("Mayonesa", resolved.value?.name)
        assertEquals("50268544", resolved.value?.remoteId)
    }
}
