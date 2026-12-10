package dev.loosewire.lightfare.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.ui.LightIcon
import com.thelightphone.sdk.ui.LightIconConfiguration
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp
import dev.loosewire.lightfare.domain.Macros
import dev.loosewire.lightfare.domain.Water
import kotlinx.coroutines.delay
import java.time.Clock
import java.time.LocalTime

/** The only panel inset. Both sides use it, so the content is symmetric and full width. */
const val PANEL_INSET_UNITS = 1f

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

@Composable
fun Kicker(text: String, modifier: Modifier = Modifier) {
    LightText(
        text = text,
        variant = LightTextVariant.Detail,
        lighten = true,
        modifier = modifier,
    )
}

@Composable
fun ActionWord(text: String, variant: LightTextVariant = LightTextVariant.Button) {
    LightText(text = text, variant = variant)
}

/** One-unit section separator: breathing room above and below a hairline. */
@Composable
fun SectionDivider() {
    Spacer(modifier = Modifier.height(0.6f.gridUnitsAsDp()))
    Hairline()
    Spacer(modifier = Modifier.height(0.6f.gridUnitsAsDp()))
}

/** Glyph and caps label on the same optical box; optional trailing action keeps the right edge. */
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

@Composable
fun SectionHeader(
    icon: LightIconConfiguration,
    label: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LightIcon(icon = icon, size = 1f)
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

/** Three energy-share segments with hairline gaps. Unknown macros are omitted, not zeroed. */
@Composable
fun MacroEnergyBar(
    proteinG: Double?,
    carbohydrateG: Double?,
    fatG: Double?,
    modifier: Modifier = Modifier,
) {
    val shares = Macros.energyShares(proteinG, carbohydrateG, fatG)
    val content = LightThemeTokens.colors.content
    val segments = listOfNotNull(
        shares.protein?.takeIf { it > 0.0 }?.let { it to content },
        shares.carbohydrate?.takeIf { it > 0.0 }?.let { it to content.copy(alpha = 0.55f) },
        shares.fat?.takeIf { it > 0.0 }?.let { it to content.copy(alpha = 0.28f) },
    )

    Box(modifier = modifier.fillMaxWidth()) {
        if (segments.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(LightThemeTokens.colors.contentSecondary.copy(alpha = 0.25f)),
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                horizontalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                segments.forEach { (share, color) ->
                    Box(
                        modifier = Modifier
                            .weight(share.toFloat())
                            .fillMaxHeight()
                            .background(color),
                    )
                }
            }
        }
    }
}

@Composable
fun WaterBlocks(
    waterMl: Double,
    goalMl: Double,
    modifier: Modifier = Modifier,
) {
    val blocks = Water.blocks(waterMl, goalMl)
    val content = LightThemeTokens.colors.content
    val secondary = LightThemeTokens.colors.contentSecondary
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        blocks.forEach { block ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1f.gridUnitsAsDp())
                    .background(secondary.copy(alpha = 0.35f)),
                contentAlignment = Alignment.BottomCenter,
            ) {
                if (!block.isEmpty) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(block.fill)
                            .background(if (block.isPartial) secondary else content),
                    )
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
