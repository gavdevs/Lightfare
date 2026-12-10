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
 * The drawing a footer slot carries. The SDK's own set is the default, so the five controls share
 * one stroke mass; a local drawing is used only where the set has no glyph at all.
 */
sealed interface FooterGlyph {
    /** A drawable from the SDK's icon set. */
    data class Sdk(val icon: LightIconConfiguration) : FooterGlyph

    /** A local drawing. The SDK ships no house, so home is drawn at the SDK's weight. */
    data class Local(val glyph: Glyph) : FooterGlyph
}

/**
 * The slot → glyph map. Library is a magnifier because the panel is a search page; the SDK's list
 * glyph reads as the diary, which is a different destination.
 */
fun footerGlyph(slot: FooterSlot): FooterGlyph = when (slot) {
    FooterSlot.HOME -> FooterGlyph.Local(Glyph.HOUSE)
    FooterSlot.FASTING -> FooterGlyph.Sdk(LightIcons.ALARM)
    FooterSlot.QUICK_ADD -> FooterGlyph.Sdk(LightIcons.ADD)
    FooterSlot.LIBRARY -> FooterGlyph.Sdk(LightIcons.SEARCH)
    FooterSlot.SETTINGS -> FooterGlyph.Sdk(LightIcons.SETTINGS)
    FooterSlot.TRASH -> FooterGlyph.Sdk(LightIcons.TRASH)
    FooterSlot.CHECK -> FooterGlyph.Local(Glyph.CHECK_CIRCLE)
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
    return when (val glyph = footerGlyph(slot)) {
        is FooterGlyph.Sdk -> when (slot) {
            FooterSlot.TRASH -> onTrash?.let {
                icon(glyph.icon, if (confirmingDelete) "Confirm delete" else "Delete", it)
            }
            else -> icon(
                icon = glyph.icon,
                description = footerDescription(slot),
                onClick = { onOpen?.invoke(footerTarget(slot)!!) },
                scale = footerIconScale(slot),
            )
        }

        is FooterGlyph.Local -> when (slot) {
            FooterSlot.CHECK -> onCheck?.let { glyphBarButton(glyph.glyph, "Save", it) }
            else -> glyphBarButton(glyph.glyph, footerDescription(slot)) {
                onOpen?.invoke(footerTarget(slot)!!)
            }
        }
    }
}

private fun footerDescription(slot: FooterSlot): String = when (slot) {
    FooterSlot.HOME -> "Home"
    FooterSlot.FASTING -> "Fasting"
    FooterSlot.QUICK_ADD -> "Add food"
    FooterSlot.LIBRARY -> "Library"
    FooterSlot.SETTINGS -> "Settings"
    FooterSlot.TRASH -> "Delete"
    FooterSlot.CHECK -> "Save"
}

/**
 * The SDK drawables do not share one viewport margin. `ADD` carries 2.3% more empty height than
 * the rest, so its ink is lifted by the same fraction to sit on the others' line.
 */
private fun footerIconScale(slot: FooterSlot): Float =
    if (slot == FooterSlot.QUICK_ADD) 1.022f else 1f

@Composable
private fun icon(
    icon: LightIconConfiguration,
    description: String,
    onClick: () -> Unit,
    scale: Float = 1f,
): LightBarButton {
    if (scale != 1f) return scaledIconBarButton(icon, description, onClick, scale)
    return LightBarButton.LightIcon(
        icon = icon,
        onClick = onClick,
        contentDescription = description,
        sizeUnits = CONTROL_GLYPH_UNITS,
    )
}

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
