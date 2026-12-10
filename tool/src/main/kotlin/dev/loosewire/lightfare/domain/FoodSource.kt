package dev.loosewire.lightfare.domain

/** Why a Fat Secret call did not produce data. The add screen renders [FoodSource.notice]. */
enum class RemoteFailure {
    /** The owner has not turned online search on: no request was made. */
    DISABLED,
    NOT_CONFIGURED,
    OFFLINE,
    SIGN_IN_FAILED,
    NETWORK_UNAVAILABLE,
    SCAN_UNSUPPORTED,
    NOT_FOUND,
    ERROR,
}

/**
 * One provider name per provenance, decided from the food's own source field, so a mixed result
 * list credits each row honestly. The notice strings are the exact lines the spec names.
 */
object FoodSource {
    const val FAT_SECRET = "FAT SECRET"
    const val FAT_SECRET_CREDIT = "POWERED BY FAT SECRET"
    const val USDA = "USDA FOODDATA CENTRAL"
    const val CUSTOM = "CUSTOM FOOD"

    fun notice(failure: RemoteFailure?): String? = when (failure) {
        RemoteFailure.DISABLED -> "ONLINE SEARCH IS OFF · TURN IT ON IN SETTINGS"
        RemoteFailure.OFFLINE -> "OFFLINE · BUNDLED FOODS"
        RemoteFailure.SIGN_IN_FAILED -> "FAT SECRET SIGN-IN FAILED"
        RemoteFailure.NETWORK_UNAVAILABLE -> "FAT SECRET UNAVAILABLE ON THIS NETWORK"
        RemoteFailure.SCAN_UNSUPPORTED -> "FAT SECRET KEY CANNOT SCAN BARCODES"
        RemoteFailure.NOT_CONFIGURED,
        RemoteFailure.NOT_FOUND,
        RemoteFailure.ERROR,
        null -> null
    }
}
