package dev.loosewire.lightfare.data.remote

import dev.loosewire.lightfare.data.FoodChoice
import dev.loosewire.lightfare.data.FoodRepository
import dev.loosewire.lightfare.data.RemoteFoodCache
import dev.loosewire.lightfare.data.toChoice
import dev.loosewire.lightfare.domain.RemoteFailure

/**
 * The bundled matches, then, when the call produced data, the Fat Secret rows. Bundled search is
 * an exact-token prefix match over local text, so its rows are the more precise answers and — the
 * only ones with household portions — they belong above the provider's fuzzy hits.
 */
data class FoodSearch(
    val results: List<FoodChoice>,
    val failure: RemoteFailure? = null,
)

/**
 * Composes the bundled catalogue with Fat Secret. The owner's setting is the gate: with it off
 * not one call reaches the client — search reads the bundled catalogue, and the notice says so.
 * Every failure returns the bundled rows and the failure that the add screen turns into its
 * one-line notice, so logging is never blocked. Cache hits resolve with the setting off, so a
 * food already logged from Fat Secret stays readable.
 */
class RemoteFoodSearch(
    private val bundled: FoodRepository,
    private val cache: RemoteFoodCache,
    private val client: FoodProvider,
    private val enabled: suspend () -> Boolean,
) {
    val configured: Boolean get() = client.configured

    suspend fun search(text: String, limit: Int = 40): FoodSearch {
        val local = bundled.search(text, limit)
        if (!enabled()) return FoodSearch(local, RemoteFailure.DISABLED)
        if (!client.configured) return FoodSearch(local)
        return when (val remote = client.search(text)) {
            is RemoteResult.Ok -> FoodSearch(local + remote.value.map { it.toChoice() })
            is RemoteResult.Failed -> FoodSearch(local, remote.failure)
        }
    }

    /** The detail call is mandatory before logging: a search row is a preview, not the vector. */
    suspend fun resolve(choice: FoodChoice): RemoteResult<FoodChoice> {
        val id = choice.remoteId ?: return RemoteResult.Ok(choice)
        cache.food(id)?.let { return RemoteResult.Ok(it.toChoice()) }
        if (!enabled()) return RemoteResult.Failed(RemoteFailure.DISABLED)
        return when (val detail = client.detail(id)) {
            is RemoteResult.Ok -> {
                cache.store(detail.value)
                RemoteResult.Ok(detail.value.toChoice())
            }
            is RemoteResult.Failed -> detail
        }
    }

    suspend fun barcode(code: String): RemoteResult<FoodChoice?> {
        cache.barcode(code)?.let { return RemoteResult.Ok(it.toChoice()) }
        if (!enabled()) return RemoteResult.Failed(RemoteFailure.DISABLED)
        return when (val found = client.barcode(code)) {
            is RemoteResult.Ok -> {
                val food = found.value ?: return RemoteResult.Ok(null)
                cache.store(food)
                cache.linkBarcode(code, food)
                RemoteResult.Ok(food.toChoice())
            }
            is RemoteResult.Failed -> found
        }
    }

    suspend fun rememberBarcode(code: String, choice: FoodChoice) {
        val id = choice.remoteId ?: return
        cache.food(id)?.let { cache.linkBarcode(code, it) }
    }
}
