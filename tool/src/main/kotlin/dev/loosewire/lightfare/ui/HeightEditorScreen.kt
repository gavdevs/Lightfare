package dev.loosewire.lightfare.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightScrollBarPosition
import com.thelightphone.sdk.ui.LightScrollView
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTextField
import com.thelightphone.sdk.ui.LightTextFieldUnderlineStyle
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeColors
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp
import dev.loosewire.lightfare.domain.Units
import java.util.Locale

/**
 * Imperial height is two fields, feet 3-7 and inches 0-11; metric keeps one centimetre field.
 * Centimetres remain canonical, so the metric editor and the stored value never leave that unit.
 */
class HeightEditorScreen(
    sealedActivity: SealedLightActivity,
    initialHeightCm: Double,
    private val system: Units.UnitSystem,
    private val history: PanelHistory,
) : SimpleLightScreen<Double>(sealedActivity) {

    // The text editor takes this screen out of composition, so these live on the screen instance
    // rather than in remember {} and survive the round trip unchanged.
    private var centimetres by mutableDoubleStateOf(initialHeightCm)
    private var feet by mutableIntStateOf(Units.heightFeet(initialHeightCm))
    private var inches by mutableIntStateOf(Units.heightInches(initialHeightCm))
    private var error by mutableStateOf<String?>(null)

    @Composable
    override fun Content() {
        fun editFeet() {
            editText("Height (feet)", feet.toString(), singleLine = true, submitLabel = "NEXT") { result ->
                if (result !is LightTextEditResult.Submitted) return@editText
                val value = result.text.trim().toIntOrNull()
                when {
                    value == null -> error = "ENTER WHOLE FEET"
                    value !in 3..7 -> error = "FEET MUST BE 3-7"
                    else -> {
                        feet = value
                        error = null
                    }
                }
            }
        }

        fun editInches() {
            editText("Height (inches)", inches.toString(), singleLine = true, submitLabel = "SET") { result ->
                if (result !is LightTextEditResult.Submitted) return@editText
                val value = result.text.trim().toIntOrNull()
                when {
                    value == null -> error = "ENTER WHOLE INCHES"
                    value !in 0..11 -> error = "INCHES MUST BE 0-11"
                    else -> {
                        inches = value
                        error = null
                    }
                }
            }
        }

        fun editCentimetres() {
            editText(
                "Height (centimetres)",
                Format.quantity(centimetres),
                singleLine = true,
                submitLabel = "SET",
            ) { result ->
                if (result !is LightTextEditResult.Submitted) return@editText
                val value = result.text.trim().toDoubleOrNull()
                when {
                    value == null -> error = "ENTER A NUMBER"
                    value !in 50.0..300.0 -> error = "HEIGHT MUST BE 50-300 CM"
                    else -> {
                        centimetres = value
                        error = null
                    }
                }
            }
        }

        fun save() {
            if (system == Units.UnitSystem.METRIC) {
                if (centimetres !in 50.0..300.0) {
                    error = "HEIGHT MUST BE 50-300 CM"
                } else {
                    goBack(centimetres)
                }
            } else {
                when {
                    feet !in 3..7 -> error = "FEET MUST BE 3-7"
                    inches !in 0..11 -> error = "INCHES MUST BE 0-11"
                    else -> goBack(Units.heightCm(feet, inches))
                }
            }
        }

        LightTheme(colors = LightThemeColors.Dark) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                PanelTopBar(title = "HEIGHT", onBack = { goBack() })

                LightScrollView(
                    scrollBarPosition = LightScrollBarPosition.None,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
                ) {
                    Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))
                    Kicker(if (system == Units.UnitSystem.METRIC) "CENTIMETRES" else "US HEIGHT")

                    if (system == Units.UnitSystem.METRIC) {
                        LightTextField(
                            label = "HEIGHT",
                            value = Format.quantity(centimetres),
                            placeholder = "50-300 cm",
                            underlineStyleOverrides = LightTextFieldUnderlineStyle(widthFraction = 1f),
                            onClick = { editCentimetres() },
                        )
                    } else {
                        LightTextField(
                            label = "FEET",
                            value = feet.toString(),
                            placeholder = "3-7",
                            underlineStyleOverrides = LightTextFieldUnderlineStyle(widthFraction = 1f),
                            onClick = { editFeet() },
                        )
                        Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))
                        LightTextField(
                            label = "INCHES",
                            value = inches.toString(),
                            placeholder = "0-11",
                            underlineStyleOverrides = LightTextFieldUnderlineStyle(widthFraction = 1f),
                            onClick = { editInches() },
                        )
                        LightText(
                            text = "3-7 FEET · 0-11 INCHES · SAVED IN CENTIMETRES",
                            variant = LightTextVariant.Detail,
                            lighten = true,
                            modifier = Modifier.padding(top = 0.75f.gridUnitsAsDp()),
                        )
                    }

                    error?.let {
                        LightText(
                            text = it.uppercase(Locale.US),
                            variant = LightTextVariant.Detail,
                            lighten = true,
                            modifier = Modifier.padding(top = 0.75f.gridUnitsAsDp()),
                        )
                    }

                    Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
                }

                LightBottomBar(
                    items = listOf(
                        LightBarButton.Text(text = "CANCEL", onClick = { goBack() }),
                        LightBarButton.Text(text = "SAVE", onClick = { save() }),
                    ),
                )

                Footer(
                    panel = Panel.HEIGHT,
                    onOpen = { openPanel(it, Panel.HEIGHT, history) },
                )
            }
        }
    }
}
