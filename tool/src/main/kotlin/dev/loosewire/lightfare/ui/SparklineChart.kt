package dev.loosewire.lightfare.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp
import dev.loosewire.lightfare.domain.SparkPoint
import dev.loosewire.lightfare.domain.Sparkline

/**
 * Seven-day kcal polyline. Days with no entries break the line instead of dropping to zero;
 * today's point is filled. The dashed rule is the calorie goal.
 */
@Composable
fun SparklineChart(
    points: List<SparkPoint>,
    goalKcal: Double,
    today: String,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return
    val ceiling = Sparkline.ceiling(points, goalKcal)
    val content = LightThemeTokens.colors.content
    val secondary = LightThemeTokens.colors.contentSecondary
    val lineWidth = 1.dp
    val goalDash = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(5f.gridUnitsAsDp()),
    ) {
        val padX = 2.dp.toPx()
        val padY = 2.dp.toPx()
        val plotWidth = (size.width - padX * 2f).coerceAtLeast(1f)
        val plotHeight = (size.height - padY * 2f).coerceAtLeast(1f)
        val denominator = (points.size - 1).coerceAtLeast(1)

        fun xAt(index: Int): Float = padX + plotWidth * index / denominator
        fun yAt(fraction: Float): Float = padY + plotHeight * (1f - fraction)

        Sparkline.goalFraction(ceiling, goalKcal)?.let { goal ->
            val y = yAt(goal)
            drawLine(
                color = secondary.copy(alpha = 0.5f),
                start = Offset(padX, y),
                end = Offset(padX + plotWidth, y),
                strokeWidth = lineWidth.toPx(),
                pathEffect = goalDash,
            )
        }

        var previous: Offset? = null
        points.forEachIndexed { index, point ->
            val fraction = Sparkline.fraction(point, ceiling)
            if (fraction == null) {
                previous = null
                return@forEachIndexed
            }
            val current = Offset(xAt(index), yAt(fraction))
            previous?.let { start ->
                drawLine(
                    color = content,
                    start = start,
                    end = current,
                    strokeWidth = lineWidth.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            drawCircle(
                color = content,
                radius = if (point.date == today) 2.dp.toPx() else 1.dp.toPx(),
                center = current,
            )
            previous = current
        }
    }
}
