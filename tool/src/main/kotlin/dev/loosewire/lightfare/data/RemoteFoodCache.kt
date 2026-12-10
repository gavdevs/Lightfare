package dev.loosewire.lightfare.data

import dev.loosewire.lightfare.data.remote.RemoteFood
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * The Fat Secret cache: a fetched food is written once and read whole by id, so a logged entry
 * renders on a later day with no network. Reads parse defensively; a corrupt row is a cache miss,
 * never a crash.
 */
class RemoteFoodCache(
    private val foods: RemoteFoodDao,
    private val barcodes: RemoteBarcodeDao,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend fun store(food: RemoteFood) {
        foods.upsert(food.toEntity(clock()))
    }

    suspend fun food(id: String): RemoteFood? = foods.byId(id)?.toRemoteFood()

    suspend fun linkBarcode(code: String, food: RemoteFood) {
        barcodes.upsert(
            RemoteBarcodeEntity(
                barcode = code,
                remoteFoodId = food.id,
                foodName = food.name,
                createdAt = clock(),
            ),
        )
    }

    suspend fun barcode(code: String): RemoteFood? {
        val link = barcodes.byBarcode(code) ?: return null
        return foods.byId(link.remoteFoodId)?.toRemoteFood()
    }
}

private val REMOTE_JSON = Json { ignoreUnknownKeys = true }

internal fun RemoteFood.toEntity(fetchedAt: Long): RemoteFoodEntity = RemoteFoodEntity(
    foodId = id,
    name = name,
    brand = brand,
    nutrientsJson = REMOTE_JSON.encodeToString(NutrientBackup.serializer(), per100g.toBackup()),
    servingsJson = REMOTE_JSON.encodeToString(ListSerializer(FoodServing.serializer()), servings),
    fetchedAt = fetchedAt,
)

internal fun RemoteFoodEntity.toRemoteFood(): RemoteFood? = runCatching {
    RemoteFood(
        id = foodId,
        name = name,
        brand = brand,
        per100g = REMOTE_JSON.decodeFromString(NutrientBackup.serializer(), nutrientsJson).toAmounts(),
        servings = REMOTE_JSON.decodeFromString(ListSerializer(FoodServing.serializer()), servingsJson),
    )
}.getOrNull()
