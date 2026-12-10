package dev.loosewire.lightfare.ui

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightBottomBarItem
import com.thelightphone.sdk.ui.LightIconConfiguration
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.gridUnitsAsDp

/** The approved footer: a three-unit bar with one-and-a-half-unit glyphs. */
private const val FOOTER_HEIGHT_UNITS = 3f

/** Every panel the user can stand on. Home is the root and is never stacked above another. */
enum class Panel { HOME, DIARY, ADD, SETTINGS, FAST, COPY, ENTRY_EDIT, WATER, WEIGHT }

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

/** The control a footer slot carries, resolved from the panel alone. */
enum class FooterSlot { BACK, FASTING, QUICK_ADD, DIARY, DELETE, SAVE, CANCEL_DELETE, CONFIRM_DELETE }

/**
 * The exact control each panel's footer carries. Home is the only root panel, so its left slot is
 * always the way into the fasting page; every panel above it uses the same slot to go back. The
 * food detail replaces the usual three controls with delete and save, leaving the centre empty,
 * and turns those two into cancel and confirm while a delete waits for its second press.
 *
 * Pure on purpose: the mapping is a contract, so it is tested without composing a bar.
 */
fun footerSlots(
    panel: Panel,
    quickAddAllowed: Boolean = true,
    confirmingDelete: Boolean = false,
): List<FooterSlot?> = when (panel) {
    Panel.HOME -> listOf(FooterSlot.FASTING, FooterSlot.QUICK_ADD, FooterSlot.DIARY)
    Panel.DIARY -> listOf(
        FooterSlot.BACK,
        if (quickAddAllowed) FooterSlot.QUICK_ADD else null,
        FooterSlot.FASTING,
    )

    Panel.ENTRY_EDIT -> if (confirmingDelete) {
        listOf(FooterSlot.CANCEL_DELETE, null, FooterSlot.CONFIRM_DELETE)
    } else {
        listOf(FooterSlot.DELETE, null, FooterSlot.SAVE)
    }

    else -> listOf(FooterSlot.BACK, FooterSlot.QUICK_ADD, FooterSlot.DIARY)
}

/**
 * Persistent three-slot footer whose controls follow the current panel [footerSlots].
 *
 * At root the left slot is the fasting alarm, which is the only way into the fasting page; above
 * root it is the back control and pops one level. The food detail shows delete and save instead
 * of the usual navigation trio, so it never duplicates the actions inside the panel.
 */
@Composable
fun Footer(
    panel: Panel,
    history: PanelHistory,
    onBack: (() -> Unit)? = null,
    onAdd: (() -> Unit)? = null,
    onDiary: (() -> Unit)? = null,
    onFast: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onSave: (() -> Unit)? = null,
    onCancelDelete: (() -> Unit)? = null,
    onConfirmDelete: (() -> Unit)? = null,
    confirmingDelete: Boolean = false,
) {
    LightBottomBar(
        modifier = Modifier.height(FOOTER_HEIGHT_UNITS.gridUnitsAsDp()),
        items = footerSlots(
            panel = panel,
            quickAddAllowed = onAdd != null,
            confirmingDelete = confirmingDelete,
        ).map { slot ->
            slot?.let {
                footerItem(
                    slot = it,
                    history = history,
                    onBack = onBack,
                    onAdd = onAdd,
                    onDiary = onDiary,
                    onFast = onFast,
                    onDelete = onDelete,
                    onSave = onSave,
                    onCancelDelete = onCancelDelete,
                    onConfirmDelete = onConfirmDelete,
                )
            }
        },
    )
}

private fun footerItem(
    slot: FooterSlot,
    history: PanelHistory,
    onBack: (() -> Unit)?,
    onAdd: (() -> Unit)?,
    onDiary: (() -> Unit)?,
    onFast: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    onSave: (() -> Unit)?,
    onCancelDelete: (() -> Unit)?,
    onConfirmDelete: (() -> Unit)?,
): LightBottomBarItem? = when (slot) {
    FooterSlot.BACK -> onBack?.let { icon(LightIcons.BACK, history.exitDescription(), it) }
    FooterSlot.FASTING -> onFast?.let { icon(LightIcons.ALARM, "Fasting", it) }
    FooterSlot.QUICK_ADD -> onAdd?.let { icon(LightIcons.ADD, "Add food", it) }
    FooterSlot.DIARY -> onDiary?.let { icon(LightIcons.LIST, "Diary", it) }
    FooterSlot.DELETE -> onDelete?.let { icon(LightIcons.DELETE, "Delete", it) }
    FooterSlot.SAVE -> onSave?.let { icon(LightIcons.ACCEPT, "Save", it) }
    FooterSlot.CANCEL_DELETE -> onCancelDelete?.let { icon(LightIcons.CLOSE, "Cancel delete", it) }
    FooterSlot.CONFIRM_DELETE ->
        onConfirmDelete?.let { icon(LightIcons.ACCEPT, "Confirm delete", it) }
}

private fun icon(
    icon: LightIconConfiguration,
    description: String,
    onClick: () -> Unit,
): LightBarButton.LightIcon = LightBarButton.LightIcon(
    icon = icon,
    onClick = onClick,
    contentDescription = description,
    sizeUnits = CONTROL_GLYPH_UNITS,
)
