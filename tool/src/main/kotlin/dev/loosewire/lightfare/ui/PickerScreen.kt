package dev.loosewire.lightfare.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightIcon
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeColors
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable

/**
 * The one full-page picker: a title, one row per option, and `goBack(index)` on a tap. It holds no
 * state, so the caller keeps its view model and receives the chosen index as the result.
 *
 * [selectedIndex] is -1 when nothing in this set is current. The option strings are already
 * display text; this screen never re-cases them.
 */
class PickerScreen(
    sealedActivity: SealedLightActivity,
    private val title: String,
    private val options: List<String>,
    private val selectedIndex: Int,
) : SimpleLightScreen<Int>(sealedActivity) {

    @Composable
    override fun Content() {
        LightTheme(colors = LightThemeColors.Dark) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                PanelTopBar(title = title, onBack = { goBack() })

                FareScroll(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
                ) {
                    Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
                    options.forEachIndexed { index, label ->
                        PickerRow(
                            label = label,
                            selected = index == selectedIndex,
                            onClick = { goBack(index) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .lightClickable(
                role = Role.RadioButton,
                onClickLabel = if (selected) "$label, selected" else label,
                onClick = onClick,
            )
            .heightIn(min = 3f.gridUnitsAsDp())
            .wrapContentHeight(Alignment.CenterVertically)
            .semantics(mergeDescendants = true) {
                contentDescription = if (selected) "$label, selected" else label
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            LightText(
                text = label,
                variant = LightTextVariant.Paragraph,
                align = TextAlign.Center,
                lighten = !selected,
            )
            if (selected) {
                // The phone's own unfilled circle, set against the label: a small mark of confirmation
                // beside the word, not a bullet at the far edge of the row.
                Spacer(modifier = Modifier.width((MARK_GAP_UNITS).gridUnitsAsDp()))
                LightIcon(
                    icon = LightIcons.CIRCLE,
                    size = SELECTION_MARK_UNITS,
                    contentDescription = null,
                )
            }
        }
    }
}

/** The selection mark: small enough to read as punctuation beside the label, not as a leading icon. */
private const val SELECTION_MARK_UNITS = 0.6f

/** The gap between the label and its mark. */
private const val MARK_GAP_UNITS = 0.3f
