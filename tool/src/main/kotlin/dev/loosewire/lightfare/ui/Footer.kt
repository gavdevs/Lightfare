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
import dev.loosewire.lightfare.data.FastingFeature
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
enum class FooterSlot { HOME, DIARY, QUICK_ADD, FASTING, SETTINGS, TRASH, CHECK }

/** The fixed navigation row, left to right: home, diary, quick add, fasting, settings. */
private val NAVIGATION_WITH_FASTING = listOf(
    FooterSlot.HOME,
    FooterSlot.DIARY,
    FooterSlot.QUICK_ADD,
    FooterSlot.FASTING,
    FooterSlot.SETTINGS,
)

/** Without the feature, the four remaining doors keep their order and spread across the bar. */
private val NAVIGATION_WITHOUT_FASTING = listOf(
    FooterSlot.HOME,
    FooterSlot.DIARY,
    FooterSlot.QUICK_ADD,
    FooterSlot.SETTINGS,
)

/**
 * The exact control each panel's footer carries. Every panel shows the same doors — four while
 * fasting is off, five while it is on; only the logged item swaps them for its own two controls,
 * trash at the left and check at the right, leaving the centre empty.
 *
 * Pure on purpose: the mapping is a contract, so it is tested without composing a bar.
 */
fun footerSlots(
    panel: Panel,
    fastingFeatureOn: Boolean = FastingFeature.on(),
): List<FooterSlot?> = when (panel) {
    Panel.ENTRY_EDIT -> listOf(FooterSlot.TRASH, null, FooterSlot.CHECK)
    else -> if (fastingFeatureOn) NAVIGATION_WITH_FASTING else NAVIGATION_WITHOUT_FASTING
}

/** Fasting is reachable only while its feature switch is on. */
fun routeAllowed(target: Panel, fastingFeatureOn: Boolean): Boolean =
    fastingFeatureOn || target != Panel.FAST

/** The panel a navigation slot opens; the item view's two controls open none. */
fun footerTarget(slot: FooterSlot, fastingFeatureOn: Boolean = true): Panel? {
    val target = when (slot) {
        FooterSlot.HOME -> Panel.HOME
        FooterSlot.DIARY -> Panel.DIARY
        FooterSlot.QUICK_ADD -> Panel.ADD
        FooterSlot.FASTING -> Panel.FAST
        FooterSlot.SETTINGS -> Panel.SETTINGS
        FooterSlot.TRASH, FooterSlot.CHECK -> null
    }
    return target?.takeIf { routeAllowed(it, fastingFeatureOn) }
}

/**
 * The SDK drawable a navigation slot carries. The five navigation doors use the SDK's own set so
 * the bar has one family and no locally drawn mark; the logged item's check has no SDK drawable
 * and is drawn by [checkInCircleBarButton] instead, so it maps to null.
 */
fun footerIcon(slot: FooterSlot): LightIconConfiguration? = when (slot) {
    FooterSlot.HOME -> LightIcons.ACCEPT
    FooterSlot.DIARY -> LightIcons.LIST
    FooterSlot.QUICK_ADD -> LightIcons.ADD
    FooterSlot.FASTING -> LightIcons.ALARM
    FooterSlot.SETTINGS -> LightIcons.SETTINGS
    FooterSlot.TRASH -> LightIcons.TRASH
    FooterSlot.CHECK -> null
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
    fastingFeatureOn: Boolean = FastingFeature.on(),
) {
    LightBottomBar(
        modifier = Modifier.height(FOOTER_HEIGHT_UNITS.gridUnitsAsDp()),
        items = footerSlots(panel, fastingFeatureOn).map { slot ->
            slot?.let {
                footerItem(
                    slot = it,
                    onOpen = onOpen,
                    onTrash = onTrash,
                    onCheck = onCheck,
                    confirmingDelete = confirmingDelete,
                    fastingFeatureOn = fastingFeatureOn,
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
    fastingFeatureOn: Boolean,
): LightBottomBarItem? {
    return when (slot) {
        FooterSlot.TRASH -> onTrash?.let {
            icon(
                icon = footerIcon(slot)!!,
                description = if (confirmingDelete) "Confirm delete" else "Delete",
                onClick = it,
            )
        }
        FooterSlot.CHECK -> onCheck?.let { checkInCircleBarButton("Save", it) }
        else -> icon(
            icon = footerIcon(slot)!!,
            description = footerDescription(slot),
            onClick = { footerTarget(slot, fastingFeatureOn)?.let { onOpen?.invoke(it) } },
        )
    }
}

private fun footerDescription(slot: FooterSlot): String = when (slot) {
    FooterSlot.HOME -> "Home"
    FooterSlot.DIARY -> "Diary"
    FooterSlot.QUICK_ADD -> "Add food"
    FooterSlot.FASTING -> "Fasting"
    FooterSlot.SETTINGS -> "Settings"
    FooterSlot.TRASH -> "Delete"
    FooterSlot.CHECK -> "Save"
}

@Composable
private fun icon(
    icon: LightIconConfiguration,
    description: String,
    onClick: () -> Unit,
): LightBarButton = LightBarButton.LightIcon(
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
    // One predicate guards every route, so no screen can reach a feature its owner turned off.
    if (!routeAllowed(target, FastingFeature.on())) return
    repeat(history.panels.size) { goBack() }
    if (target == Panel.HOME) return
    // A door is a root-level destination, so quick add opens on today, never on a past day the
    // user happened to be reading.
    val today = DayKey.today()
    when (target) {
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
