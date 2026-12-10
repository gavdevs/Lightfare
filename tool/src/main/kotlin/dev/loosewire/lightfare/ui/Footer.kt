package dev.loosewire.lightfare.ui

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightBottomBarItem
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.gridUnitsAsDp

/** The approved footer: a three-unit bar with one-and-a-half-unit glyphs. */
private const val FOOTER_HEIGHT_UNITS = 3f
private const val FOOTER_GLYPH_UNITS = 1.5f

/** Every panel the user can stand on. Home is the root and is never stacked above another. */
enum class Panel { HOME, DIARY, ADD, SETTINGS, FAST, COPY, ENTRY_EDIT, WATER }

/**
 * The panels opened above home, oldest first. A panel passes the stack it stands on to the panel
 * it opens, so every screen holds the history a single back step unwinds: home → diary → food
 * detail reads as `[DIARY, ENTRY_EDIT]` on the detail. Backing out hands control to the screen
 * that pushed this one, which already holds the shorter stack.
 */
data class PanelHistory(val panels: List<Panel> = emptyList()) {
    val atRoot: Boolean get() = panels.isEmpty()

    fun push(panel: Panel): PanelHistory = PanelHistory(panels + panel)

    /** `Home` only where there is no previous panel; every opened panel exits with `Back`. */
    fun exitDescription(): String = if (atRoot) "Home" else "Back"

    companion object {
        val ROOT = PanelHistory()
    }
}

/**
 * Persistent three-slot footer: exit icon on the left, add in the centre, diary on the right.
 *
 * The left slot is the only back control, so every opened panel shows back there. At the root it
 * is the fasting alarm, which is the only way into the fasting page; a bar with no fasting route
 * (none today) keeps the slot empty rather than drawing a dead target.
 */
@Composable
fun Footer(
    history: PanelHistory,
    onBack: (() -> Unit)?,
    onAdd: (() -> Unit)?,
    onDiary: () -> Unit,
    onFast: (() -> Unit)? = null,
) {
    LightBottomBar(
        modifier = Modifier.height(FOOTER_HEIGHT_UNITS.gridUnitsAsDp()),
        items = listOf<LightBottomBarItem?>(
            when {
                !history.atRoot -> LightBarButton.LightIcon(
                    icon = LightIcons.BACK,
                    onClick = onBack,
                    contentDescription = history.exitDescription(),
                    sizeUnits = FOOTER_GLYPH_UNITS,
                )

                onFast != null -> LightBarButton.LightIcon(
                    icon = LightIcons.ALARM,
                    onClick = onFast,
                    contentDescription = "Fasting",
                    sizeUnits = FOOTER_GLYPH_UNITS,
                )

                else -> null
            },
            onAdd?.let { add ->
                LightBarButton.LightIcon(
                    icon = LightIcons.ADD,
                    onClick = add,
                    contentDescription = "Add food",
                    sizeUnits = FOOTER_GLYPH_UNITS,
                )
            },
            LightBarButton.LightIcon(
                icon = LightIcons.LIST,
                onClick = onDiary,
                contentDescription = "Diary",
                sizeUnits = FOOTER_GLYPH_UNITS,
            ),
        ),
    )
}
