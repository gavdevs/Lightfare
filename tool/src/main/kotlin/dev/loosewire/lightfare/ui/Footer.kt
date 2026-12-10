package dev.loosewire.lightfare.ui

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightBottomBarItem
import com.thelightphone.sdk.ui.LightIconConfiguration
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.gridUnitsAsDp
import dev.loosewire.lightfare.domain.DayKey

/** The approved footer: a three-unit bar with one-and-a-half-unit glyphs. */
private const val FOOTER_HEIGHT_UNITS = 3f

/** Every panel the user can stand on. Home is the root and is never stacked above another. */
enum class Panel {
    HOME,
    DIARY,
    ADD,
    SETTINGS,
    FAST,
    COPY,
    ENTRY_EDIT,
    WATER,
    WEIGHT,
    HEIGHT,
    LIBRARY,
}

/**
 * The panels opened above home, oldest first. A panel passes the stack it stands on to the panel
 * it opens, so every screen holds the history a single back step unwinds: home → diary → food
 * detail reads as `[DIARY, ENTRY_EDIT]` on the detail. Backing out hands control to the screen
 * that pushed this one, which already holds the shorter stack.
 */
data class PanelHistory(val panels: List<Panel> = emptyList()) {
    fun push(panel: Panel): PanelHistory = PanelHistory(panels + panel)

    /**
     * The history a footer door hands its panel: that panel alone, whatever stack was open. The
     * door is a destination, not a layer.
     */
    fun rooted(panel: Panel): PanelHistory = PanelHistory(listOf(panel))

    companion object {
        val ROOT = PanelHistory()
    }
}

/** A root-level destination: the day the panel needs and the history it stands on. */
data class PanelDoor(val date: String, val history: PanelHistory)

/** The library door: the search panel alone, on today, never a layer over another panel. */
fun libraryDoor(today: String = DayKey.today()): PanelDoor =
    PanelDoor(today, PanelHistory.ROOT.rooted(Panel.LIBRARY))

/** The home day block's door: today's diary alone, on the day the block was tapped. */
fun diaryDoor(today: String = DayKey.today()): PanelDoor =
    PanelDoor(today, PanelHistory.ROOT.rooted(Panel.DIARY))

/** The control a footer slot carries. */
enum class FooterSlot { HOME, FASTING, QUICK_ADD, LIBRARY, SETTINGS, TRASH, CHECK }

/** The fixed navigation row, left to right: five controls on every panel. */
private val NAVIGATION_SLOTS = listOf(
    FooterSlot.HOME,
    FooterSlot.FASTING,
    FooterSlot.QUICK_ADD,
    FooterSlot.LIBRARY,
    FooterSlot.SETTINGS,
)

/**
 * The exact control each panel's footer carries. Every panel shows the same five doors; only the
 * logged item swaps them for its own two controls, trash at the left and check at the right,
 * leaving the centre empty.
 *
 * Pure on purpose: the mapping is a contract, so it is tested without composing a bar.
 */
fun footerSlots(panel: Panel): List<FooterSlot?> = when (panel) {
    Panel.ENTRY_EDIT -> listOf(FooterSlot.TRASH, null, FooterSlot.CHECK)
    else -> NAVIGATION_SLOTS
}

/** The panel a navigation slot opens; the item view's two controls open none. */
fun footerTarget(slot: FooterSlot): Panel? = when (slot) {
    FooterSlot.HOME -> Panel.HOME
    FooterSlot.FASTING -> Panel.FAST
    FooterSlot.QUICK_ADD -> Panel.ADD
    FooterSlot.LIBRARY -> Panel.LIBRARY
    FooterSlot.SETTINGS -> Panel.SETTINGS
    FooterSlot.TRASH, FooterSlot.CHECK -> null
}

/**
 * The persistent footer. It is the same five doors on every panel; the logged item replaces the
 * row with trash and check, the only two places it writes.
 */
@Composable
fun Footer(
    panel: Panel,
    onOpen: ((Panel) -> Unit)? = null,
    onTrash: (() -> Unit)? = null,
    onCheck: (() -> Unit)? = null,
    confirmingDelete: Boolean = false,
) {
    LightBottomBar(
        modifier = Modifier.height(FOOTER_HEIGHT_UNITS.gridUnitsAsDp()),
        items = footerSlots(panel).map { slot ->
            slot?.let {
                footerItem(
                    slot = it,
                    onOpen = onOpen,
                    onTrash = onTrash,
                    onCheck = onCheck,
                    confirmingDelete = confirmingDelete,
                )
            }
        },
    )
}

@Composable
private fun footerItem(
    slot: FooterSlot,
    onOpen: ((Panel) -> Unit)?,
    onTrash: (() -> Unit)?,
    onCheck: (() -> Unit)?,
    confirmingDelete: Boolean,
): LightBottomBarItem? {
    return when (slot) {
        FooterSlot.HOME -> glyphBarButton(Glyph.HOUSE, "Home") { onOpen?.invoke(Panel.HOME) }
        FooterSlot.FASTING ->
            icon(LightIcons.ALARM, "Fasting") { onOpen?.invoke(Panel.FAST) }

        FooterSlot.QUICK_ADD -> icon(LightIcons.ADD, "Add food") { onOpen?.invoke(Panel.ADD) }
        FooterSlot.LIBRARY ->
            icon(LightIcons.LARGE_LIST, "Library") { onOpen?.invoke(Panel.LIBRARY) }

        FooterSlot.SETTINGS ->
            icon(LightIcons.SETTINGS, "Settings") { onOpen?.invoke(Panel.SETTINGS) }

        FooterSlot.TRASH -> onTrash?.let {
            icon(LightIcons.TRASH, if (confirmingDelete) "Confirm delete" else "Delete", it)
        }

        FooterSlot.CHECK -> onCheck?.let { glyphBarButton(Glyph.CHECK_CIRCLE, "Save", it) }
    }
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

/**
 * The footer's door from [current]. A door is a destination, not a layer: the panels stacked above
 * home are popped first, then the target opens with [PanelHistory.rooted]. Tapping the panel
 * already open does nothing, and home is reached by popping alone. [history]'s length is the
 * number of screens above home, one pop each.
 */
fun <T> SimpleLightScreen<T>.openPanel(
    target: Panel,
    current: Panel,
    history: PanelHistory,
) {
    if (target == current) return
    repeat(history.panels.size) { goBack() }
    if (target == Panel.HOME) return
    // A door is a root-level destination, so quick add opens on today, never on a past day the
    // user happened to be reading.
    val today = DayKey.today()
    when (target) {
        Panel.FAST -> navigateTo({ FastScreen(it, history.rooted(Panel.FAST)) })
        Panel.ADD -> navigateTo({ AddScreen(it, today, null, history.rooted(Panel.ADD)) })
        Panel.LIBRARY -> {
            val door = libraryDoor()
            navigateTo({ AddScreen(it, door.date, null, door.history, library = true) })
        }
        Panel.SETTINGS -> navigateTo({ SettingsScreen(it, history.rooted(Panel.SETTINGS)) })
        else -> Unit
    }
}
