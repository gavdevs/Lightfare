package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FoodSourceTest {
    @Test
    fun everyFailureHasTheExactLineTheSpecNames() {
        assertEquals(
            "ONLINE SEARCH IS OFF · TURN IT ON IN SETTINGS",
            FoodSource.notice(RemoteFailure.DISABLED),
        )
        assertEquals("OFFLINE · BUNDLED FOODS", FoodSource.notice(RemoteFailure.OFFLINE))
        assertEquals("FAT SECRET SIGN-IN FAILED", FoodSource.notice(RemoteFailure.SIGN_IN_FAILED))
        assertEquals(
            "FAT SECRET UNAVAILABLE ON THIS NETWORK",
            FoodSource.notice(RemoteFailure.NETWORK_UNAVAILABLE),
        )
        assertEquals(
            "FAT SECRET KEY CANNOT SCAN BARCODES",
            FoodSource.notice(RemoteFailure.SCAN_UNSUPPORTED),
        )
    }

    @Test
    fun aMissingConfigurationOrAnUnhandledErrorHasNoNoticeLine() {
        assertNull(FoodSource.notice(RemoteFailure.NOT_CONFIGURED))
        assertNull(FoodSource.notice(RemoteFailure.NOT_FOUND))
        assertNull(FoodSource.notice(RemoteFailure.ERROR))
        assertNull(FoodSource.notice(null))
    }
}
