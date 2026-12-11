package dev.loosewire.lightfare.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightIcon
import com.thelightphone.sdk.ui.LightIconConfiguration
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeColors
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import dev.loosewire.lightfare.data.FastingFeature
import dev.loosewire.lightfare.domain.DayKey

/** One destination on the menu: its word, the panel it opens, and the mark beside it. */
data class MenuRow(
    val label: String,
    val panel: Panel,
    val mark: MenuMark,
    val current: Boolean,
    val enabled: Boolean,
)

/** A row's mark: an SDK drawable, or one of the app's own one-weight glyphs. */
sealed interface MenuMark {
    data class Sdk(val icon: LightIconConfiguration) : MenuMark
    data class Local(val glyph: Glyph) : MenuMark
}

/**
 * The six destinations in the owner's order, with the row the menu was opened from marked and the
 * fasting row inert while its feature switch is off. Pure, so the contract is tested without
 * composing.
 */
fun menuRows(opening: Panel, fastingFeatureOn: Boolean = FastingFeature.on()): List<MenuRow> {
    val rows = listOf(
        Triple("TODAY", Panel.HOME, MenuMark.Sdk(LightIcons.ACCEPT)),
        Triple("DIARY", Panel.DIARY, MenuMark.Sdk(LightIcons.LIST)),
        Triple("LOG FOOD", Panel.ADD, MenuMark.Local(Glyph.PLUS_IN_CIRCLE)),
        Triple("FASTING", Panel.FAST, MenuMark.Sdk(LightIcons.ALARM)),
        Triple("SEARCH FOODS", Panel.LIBRARY, MenuMark.Sdk(LightIcons.SEARCH)),
        Triple("SETTINGS", Panel.SETTINGS, MenuMark.Sdk(LightIcons.SETTINGS)),
    )
    return rows.map { (label, panel, mark) ->
        MenuRow(
            label = label,
            panel = panel,
            mark = mark,
            current = panel == opening,
            enabled = routeAllowed(panel, fastingFeatureOn),
        )
    }
}

/**
 * The menu: the full-page list of destinations behind the ellipsis. It holds no state, so it is a
 * plain [SimpleLightScreen] with back on the top bar and no second menu control.
 *
 * [opening] is the panel the menu was pressed on — the one row that reads light and does nothing.
 * A row pushes its panel with [menuDoor] so the menu stays underneath: one back step lands on it,
 * and the panel's own ellipsis pops both rather than stacking a second menu.
 */
class MenuScreen(
    sealedActivity: SealedLightActivity,
    private val opening: Panel,
) : SimpleLightScreen<Unit>(sealedActivity) {

    @Composable
    override fun Content() {
        LightTheme(colors = LightThemeColors.Dark) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                PanelTopBar(title = "MENU", onBack = { goBack() })
                // Six rows and six rules: the same list as the LightOS home screen, never scrolling.
                menuRows(opening).forEach { row ->
                    MenuItem(row)
                    Hairline()
                }
            }
        }
    }

    @Composable
    private fun MenuItem(row: MenuRow) {
        // The marked and switched-off row dims its mark and its word to the same secondary ink.
        val dimmed = row.current || !row.enabled
        val markModifier = if (dimmed) Modifier.alpha(SECONDARY_INK_ALPHA) else Modifier
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(3f.gridUnitsAsDp())
                .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp())
                .lightClickable(enabled = row.enabled && !row.current) {
                    openRow(row.panel)
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.width(CONTROL_GLYPH_UNITS.gridUnitsAsDp()),
                contentAlignment = Alignment.Center,
            ) {
                when (val mark = row.mark) {
                    is MenuMark.Sdk -> LightIcon(
                        icon = mark.icon,
                        modifier = markModifier,
                        size = CONTROL_GLYPH_UNITS,
                        contentDescription = null,
                    )

                    is MenuMark.Local -> GlyphIcon(
                        glyph = mark.glyph,
                        modifier = markModifier,
                        sizeUnits = CONTROL_GLYPH_UNITS,
                    )
                }
            }
            Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
            RoleText(
                text = row.label,
                role = Role.ITEM,
                lighten = dimmed,
            )
        }
    }

    /**
     * A row is a destination, not a layer: the menu is already the top screen, so the target is
     * pushed with [menuDoor] instead of [openPanel], which would pop the menu first.
     */
    private fun openRow(target: Panel) {
        if (target == Panel.MENU || !routeAllowed(target, FastingFeature.on())) return
        if (target == Panel.HOME) {
            goBack()
            return
        }
        val history = menuDoor(target)
        val today = DayKey.today()
        when (target) {
            Panel.DIARY -> navigateTo({ DiaryScreen(it, today, history) })
            Panel.ADD -> navigateTo({ AddScreen(it, today, null, history) })
            Panel.FAST -> navigateTo({ FastScreen(it, history) })
            Panel.LIBRARY -> navigateTo({ AddScreen(it, today, null, history, library = true) })
            Panel.SETTINGS -> navigateTo({ SettingsScreen(it, history) })
            else -> Unit
        }
    }
}
