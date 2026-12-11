package dev.loosewire.lightfare.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcon
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import dev.loosewire.lightfare.domain.MacroShade
import dev.loosewire.lightfare.domain.MacroShares
import dev.loosewire.lightfare.domain.Macros
import kotlinx.coroutines.delay
import java.time.Clock
import java.time.LocalTime

/** The only panel inset. Both sides use it, so the content is symmetric and full width. */
const val PANEL_INSET_UNITS = 1f

/** The shared panel chrome: back at the left, the panel's title centred, the menu at the right. */
@Composable
fun PanelTopBar(title: String, onBack: () -> Unit, onMenu: (() -> Unit)? = null) {
    LightTopBar(
        leftButton = LightBarButton.LightIcon(
            icon = LightIcons.BACK,
            onClick = onBack,
            contentDescription = "Back",
            sizeUnits = CONTROL_GLYPH_UNITS,
        ),
        center = LightTopBarCenter.Text(title),
        rightButton = onMenu?.let { menuBarButton(it) },
    )
}

/** The ellipsis in the top bar's right slot: the same control, the same size, on every panel. */
fun menuBarButton(onMenu: () -> Unit): LightBarButton = LightBarButton.LightIcon(
    icon = LightIcons.ELLIPSES,
    onClick = onMenu,
    contentDescription = "Menu",
    sizeUnits = CONTROL_GLYPH_UNITS,
)

/** The same back control where a panel draws its own title row, as the diary's day bar does. */
@Composable
fun BackControl(onBack: () -> Unit, modifier: Modifier = Modifier) {
    LightIcon(
        icon = LightIcons.BACK,
        contentDescription = "Back",
        size = CONTROL_GLYPH_UNITS,
        modifier = modifier.lightClickable(onClick = onBack),
    )
}

/** The same menu glyph where a panel draws its own title row, as the diary's day bar does. */
@Composable
fun MenuControl(onMenu: () -> Unit, modifier: Modifier = Modifier) {
    LightIcon(
        icon = LightIcons.ELLIPSES,
        contentDescription = "Menu",
        size = CONTROL_GLYPH_UNITS,
        modifier = modifier.lightClickable(onClick = onMenu),
    )
}

/**
 * Wall-clock time that advances while composed, so durations derived from stored timestamps keep
 * ticking instead of freezing at the moment the screen first drew.
 */
@Composable
fun rememberNow(intervalMillis: Long = 1_000L): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(intervalMillis) {
        while (true) {
            now = System.currentTimeMillis()
            delay(intervalMillis)
        }
    }
    return now
}

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(LightThemeTokens.colors.contentSecondary),
    )
}

/** Section label: caps, one line, in the secondary ink. */
@Composable
fun Kicker(text: String, modifier: Modifier = Modifier, figures: Boolean = false) {
    RoleText(text = text, role = Role.KICKER, figures = figures, maxLines = 1, modifier = modifier)
}

/** A hairline with two grid units either side: sections breathe, and the panel scrolls. */
@Composable
fun SectionDivider() {
    Spacer(modifier = Modifier.height(2f.gridUnitsAsDp()))
    Hairline()
    Spacer(modifier = Modifier.height(2f.gridUnitsAsDp()))
}

/**
 * A local glyph and caps label on the same line, with an optional trailing action keeping the
 * right edge. The glyph is one unit square, so the row is still the height of the kicker's line
 * box and the glyph sits on the kicker's optical centre.
 */
@Composable
fun SectionHeader(
    glyph: Glyph,
    label: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(glyph)
        Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
        Kicker(label, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** A 2 px rail filled to [fraction]. Null keeps the rail empty rather than implying zero. */
@Composable
fun TrackBar(fraction: Float?, modifier: Modifier = Modifier) {
    val colors = LightThemeTokens.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(colors.contentSecondary.copy(alpha = 0.35f)),
    ) {
        if (fraction != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(colors.content),
            )
        }
    }
}

private const val RAIL_TRACK_ALPHA = 0.22f

/**
 * A measurement rather than a rule: a visible track [heightUnits] tall, filled to [fill], with a
 * tick at [goalTick]. An unknown [fill] keeps the track empty instead of implying a zero. The tick
 * is cut out of the fill in the field colour so it stays visible once the fill passes it.
 */
@Composable
fun Rail(
    heightUnits: Float,
    fill: Float?,
    goalTick: Float?,
    modifier: Modifier = Modifier,
) {
    val colors = LightThemeTokens.colors
    val shownFill = fill?.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightUnits.gridUnitsAsDp()),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.contentSecondary.copy(alpha = RAIL_TRACK_ALPHA)),
        )
        if (shownFill != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(shownFill)
                    .fillMaxHeight()
                    .background(colors.content),
            )
        }
        if (goalTick != null) {
            val tick = goalTick.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth(tick)
                    .fillMaxHeight(),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(
                            if (shownFill != null && shownFill >= tick) {
                                colors.background
                            } else {
                                colors.contentSecondary
                            },
                        ),
                )
            }
        }
    }
}

/** The one shade a macro uses for both a legend marker and its bar segment. */
@Composable
fun MacroShade.contentColor(): Color = lerp(
    LightThemeTokens.colors.content,
    LightThemeTokens.colors.background,
    mix,
)

/**
 * Three energy-share segments in the macro shade ladder, each labelled underneath with its whole
 * percentage of the day's macro energy. The bar itself carries no text: the labels sit below it,
 * centred under their own segment on the same weights. Unknown or zero macros are omitted; a day
 * with no macro energy draws nothing at all.
 */
@Composable
fun MacroEnergyBar(shares: MacroShares, modifier: Modifier = Modifier) {
    val segments = MacroShade.entries.mapNotNull { shade ->
        shares.shareOf(shade)?.takeIf { it > 0.0 }?.let { shade to it }
    }
    if (segments.isEmpty()) return
    val percentages = Macros.percentages(shares)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(1f.gridUnitsAsDp()),
            horizontalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            segments.forEach { (shade, share) ->
                Box(
                    modifier = Modifier
                        .weight(share.toFloat())
                        .fillMaxHeight()
                        .background(shade.contentColor()),
                )
            }
        }
        // Exactly one grid unit: the labels are their own row under the bar, not a caption on it.
        Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            segments.forEach { (shade, share) ->
                Box(
                    modifier = Modifier.weight(share.toFloat()),
                    contentAlignment = Alignment.Center,
                ) {
                    percentages.percentOf(shade)?.let { percent ->
                        RoleText(
                            text = "$percent%",
                            role = Role.BODY,
                            lighten = true,
                            figures = true,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

object Meals {
    const val BREAKFAST = "BREAKFAST"
    const val LUNCH = "LUNCH"
    const val DINNER = "DINNER"
    const val SNACKS = "SNACKS"

    val ALL = listOf(BREAKFAST, LUNCH, DINNER, SNACKS)

    fun label(meal: String): String = meal.lowercase().replaceFirstChar { it.uppercase() }

    /**
     * The meal a quick add should suggest: breakfast 04–10, lunch 10–15, dinner 15–21,
     * snacks for the late and overnight hours.
     */
    fun forHour(hour: Int): String = when (Math.floorMod(hour, 24)) {
        in 4..9 -> BREAKFAST
        in 10..14 -> LUNCH
        in 15..20 -> DINNER
        else -> SNACKS
    }

    fun forClock(clock: Clock = Clock.systemDefaultZone()): String =
        forHour(LocalTime.now(clock).hour)
}
