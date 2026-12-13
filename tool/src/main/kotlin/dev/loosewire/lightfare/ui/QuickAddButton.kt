package dev.loosewire.lightfare.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import dev.loosewire.lightfare.domain.DayKey

/** The plus's touch square: the glyph fits inside it with room for a thumb. */
const val QUICK_ADD_TOUCH_UNITS = 3f

/** The strip a panel reserves at the foot of its scroll: the plus's whole footprint. */
const val QUICK_ADD_RESERVE_UNITS = 2f

/** The ring is centred in the reserved strip: half the difference, above the panel's bottom edge. */
val QUICK_ADD_RING_INSET_UNITS = (QUICK_ADD_RESERVE_UNITS - CONTROL_GLYPH_UNITS) / 2f

/** Which panels carry the floating plus: every panel that logs, and only those. */
fun carriesQuickAdd(panel: Panel): Boolean = when (panel) {
    Panel.HOME,
    Panel.DIARY,
    Panel.SETTINGS,
    Panel.FAST,
    Panel.LIBRARY,
    Panel.WATER,
    Panel.WEIGHT,
    -> true

    Panel.MENU,
    Panel.ADD,
    Panel.ENTRY_EDIT,
    Panel.COPY,
    Panel.HEIGHT,
    -> false
}

/**
 * The floating plus: a 3-unit touch square, a 1.5-unit ring, nothing drawn behind it. The ring sits
 * wholly inside the panel's 2-unit reserve — the touch square reaches above it, the symbol never
 * does.
 */
@Composable
fun QuickAddButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(QUICK_ADD_TOUCH_UNITS.gridUnitsAsDp())
            .lightClickable(onClick = onClick)
            .semantics { contentDescription = "Add food" },
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Bottom-aligned in the touch square, lifted by the inset so the ring fills the reserve.
        Box(modifier = Modifier.padding(bottom = QUICK_ADD_RING_INSET_UNITS.gridUnitsAsDp())) {
            GlyphIcon(Glyph.PLUS_IN_CIRCLE, sizeUnits = CONTROL_GLYPH_UNITS)
        }
    }
}

/**
 * A panel's root: its title row and content, the plus on the centre line at the foot of the content,
 * and the panel's own action row (if it has one) below the plus.
 */
@Composable
fun PanelScaffold(
    onAdd: (() -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LightThemeTokens.colors.background),
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxSize(), content = content)
            if (onAdd != null) {
                QuickAddButton(
                    onClick = onAdd,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
        actions?.invoke()
    }
}

/**
 * The plus's one action: quick add for this hour's meal, pushed above the calling panel. A diary
 * day passes its own date so food lands on the day on screen; every other panel keeps today. A day
 * before today opens the add flow's chooser instead of a meal, so a weigh-in can be logged for it.
 */
fun SimpleLightScreen<*>.quickAdd(history: PanelHistory, date: String = DayKey.today()) {
    val today = DayKey.today()
    navigateTo(
        { AddScreen(it, date, QuickAdd.mealFor(date, today, Meals.forClock()), history.push(Panel.ADD)) },
    )
}
