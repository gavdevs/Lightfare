package dev.loosewire.lightfare.ui

import androidx.compose.runtime.Composable
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightIcons
import dev.loosewire.lightfare.data.FastingFeature
import dev.loosewire.lightfare.domain.DayKey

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
    MENU,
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
     * The history a destination hands its panel: that panel alone, whatever stack was open. A
     * destination is not a layer.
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

/**
 * The history a menu row hands its destination: the destination standing on the menu, which itself
 * stands on home. Two screens above home, so the destination's own ellipsis pops the menu along with
 * it, instead of landing on it and stacking a second one.
 */
fun menuDoor(target: Panel): PanelHistory = PanelHistory(listOf(Panel.MENU, target))

/** Fasting is reachable only while its feature switch is on. */
fun routeAllowed(target: Panel, fastingFeatureOn: Boolean): Boolean =
    fastingFeatureOn || target != Panel.FAST

/**
 * The logged item's own action row — trash at the left, the circled check at the right, the same
 * two writes it has always had. An action row, not navigation: neither item opens a panel.
 */
@Composable
fun EntryActions(
    onTrash: (() -> Unit)?,
    onCheck: (() -> Unit)?,
    confirmingDelete: Boolean = false,
) {
    val trash = onTrash?.let {
        LightBarButton.LightIcon(
            icon = LightIcons.TRASH,
            onClick = it,
            contentDescription = if (confirmingDelete) "Confirm delete" else "Delete",
            sizeUnits = CONTROL_GLYPH_UNITS,
        )
    }
    val check = onCheck?.let { checkInCircleBarButton("Save", it) }
    LightBottomBar(items = listOfNotNull(trash, check))
}

/**
 * The panel's door from [current]. A door is a destination, not a layer: the panels stacked above
 * home are popped first, then the target opens with [PanelHistory.rooted]. Tapping the panel
 * already open does nothing, and home is reached by popping alone. [history]'s length is the
 * number of screens above home, one pop each.
 *
 * The menu is a door too, so it always stands on home: its `TODAY` row is one back, and so is its
 * own back control. [current] is the row the menu marks.
 */
fun <T> SimpleLightScreen<T>.openPanel(
    target: Panel,
    current: Panel,
    history: PanelHistory,
) {
    if (target == current) return
    // One predicate guards every route, so no screen can reach a feature its owner turned off.
    if (!routeAllowed(target, FastingFeature.on())) return
    repeat(history.panels.size) { goBack() }
    if (target == Panel.HOME) return
    // A door is a root-level destination, so quick add opens on today, never on a past day the
    // user happened to be reading.
    val today = DayKey.today()
    when (target) {
        Panel.MENU -> navigateTo({ MenuScreen(it, current) })
        Panel.DIARY -> navigateTo({ DiaryScreen(it, today, history.rooted(Panel.DIARY)) })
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
