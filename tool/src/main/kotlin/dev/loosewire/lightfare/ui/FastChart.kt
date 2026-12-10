package dev.loosewire.lightfare.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp
import dev.loosewire.lightfare.domain.FastBucket
import dev.loosewire.lightfare.domain.FastDay
import kotlin.math.max

/** The space between two columns is 3 dp. */
private val BAR_GAP = 3.dp

/**
 * Three grid units tall. That is enough for the bars and the target line, and short enough that the
 * HISTORY heading below the chart clears the footer fold when the page opens.
 */
private const val CHART_HEIGHT_UNITS = 3f

private const val EMPTY_WEEK_LABEL = "NO COMPLETED FASTS YET"

/**
 * Seven days of fast length against the window. A bar that met the window is content white; a bar
 * that fell short is the lighter secondary ink. An absent day draws nothing at all: its column
 * stays empty, with no baseline and no zero-height bar. The dashed hairline is the window itself,
 * scaled above the tallest bar so it never sits on the chart's top edge.
 *
 * A week with no completed fast draws no chart and no target line: a single lightened `Detail` line
 * inside the chart area says so instead.
 */
@Composable
fun FastWeekChart(
    days: List<FastDay>,
    targetHours: Int,
    modifier: Modifier = Modifier,
) {
    if (days.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth()) {
        if (days.any { it.hours != null }) {
            FastWeekBars(days = days, targetHours = targetHours)
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(CHART_HEIGHT_UNITS.gridUnitsAsDp()),
                contentAlignment = Alignment.Center,
            ) {
                LightText(
                    text = EMPTY_WEEK_LABEL,
                    variant = LightTextVariant.Detail,
                    lighten = true,
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = Modifier.height(0.35f.gridUnitsAsDp()))

        Row(modifier = Modifier.fillMaxWidth()) {
            days.forEach { day ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    LightText(
                        text = day.initial,
                        variant = LightTextVariant.Detail,
                        lighten = day.bucket != FastBucket.MET,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Bars plus the dashed target line, scaled to the window or the week's longest fast. */
@Composable
private fun FastWeekBars(days: List<FastDay>, targetHours: Int) {
    val content = LightThemeTokens.colors.content
    val secondary = LightThemeTokens.colors.contentSecondary
    val target = targetHours.coerceAtLeast(1).toDouble()
    val longest = days.mapNotNull { it.hours }.maxOrNull() ?: 0.0
    val ceiling = max(target, longest) * HEADROOM
    val dash = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
    val lineWidth = 1.dp

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(CHART_HEIGHT_UNITS.gridUnitsAsDp()),
    ) {
        val gap = BAR_GAP.toPx()
        val column = size.width / days.size
        val barWidth = (column - gap).coerceAtLeast(1f)

        val targetY = (size.height * (1.0 - target / ceiling)).toFloat()
        drawLine(
            color = content,
            start = Offset(0f, targetY),
            end = Offset(size.width, targetY),
            strokeWidth = lineWidth.toPx(),
            pathEffect = dash,
        )

        days.forEachIndexed { index, day ->
            val hours = day.hours ?: return@forEachIndexed
            val fraction = (hours / ceiling).coerceIn(0.0, 1.0).toFloat()
            val barHeight = (size.height * fraction).coerceAtLeast(1.dp.toPx())
            drawRect(
                color = if (day.bucket == FastBucket.MET) content else secondary,
                topLeft = Offset(
                    x = index * column + gap / 2f,
                    y = size.height - barHeight,
                ),
                size = Size(width = barWidth, height = barHeight),
            )
        }
    }
}

/** Eight per cent of headroom above the taller of the window and the week's longest fast. */
private const val HEADROOM = 1.08
