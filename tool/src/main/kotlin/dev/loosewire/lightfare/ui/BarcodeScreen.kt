package dev.loosewire.lightfare.ui

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.LightQrCodeScanner
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarcodeFormats
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeColors
import com.thelightphone.sdk.ui.LightThemeTokens

/** Full-screen camera scanner; returns the decoded barcode string to the Add screen. */
class BarcodeScreen(sealedActivity: SealedLightActivity) :
    SimpleLightScreen<String>(sealedActivity) {

    @Composable
    override fun Content() {
        var scanned by remember { mutableStateOf<String?>(null) }

        LightTheme(colors = LightThemeColors.Dark) {
            LightQrCodeScanner(
                title = "SCAN BARCODE",
                formats = PRODUCT_BARCODES,
                onScanned = { value -> if (value.isNotBlank()) scanned = value },
                onScannedBarcode = { result ->
                    if (result.value.isNotBlank()) scanned = result.value
                },
                onBack = { goBack() },
                modifier = Modifier.background(LightThemeTokens.colors.background),
            )
        }

        LaunchedEffect(scanned) {
            scanned?.let { goBack(it) }
        }
    }

    private companion object {
        val PRODUCT_BARCODES = listOf(
            LightBarcodeFormats.EAN_13,
            LightBarcodeFormats.EAN_8,
            LightBarcodeFormats.UPC_A,
            LightBarcodeFormats.UPC_E,
            LightBarcodeFormats.CODE_128,
        )
    }
}
