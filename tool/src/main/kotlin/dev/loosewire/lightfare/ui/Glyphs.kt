package dev.loosewire.lightfare.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp

/** Local one-unit-stroke glyphs for the shapes the SDK icon set does not carry. */
enum class Glyph { FLAME, LEAF, DROP, CLOCK, TREND, BOWL }

@Composable
fun GlyphIcon(
    glyph: Glyph,
    modifier: Modifier = Modifier,
    sizeUnits: Float = 1f,
    color: Color = LightThemeTokens.colors.content,
) {
    Canvas(modifier = modifier.size(sizeUnits.gridUnitsAsDp())) {
        val stroke = Stroke(
            width = 1.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        when (glyph) {
            Glyph.FLAME -> drawFlame(color, stroke)
            Glyph.LEAF -> drawLeaf(color, stroke)
            Glyph.DROP -> drawDrop(color, stroke)
            Glyph.CLOCK -> drawClock(color, stroke)
            Glyph.TREND -> drawTrend(color, stroke)
            Glyph.BOWL -> drawBowl(color, stroke)
        }
    }
}

private fun DrawScope.drawDrop(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
        moveTo(w * 0.5f, h * 0.07f)
        cubicTo(w * 0.5f, h * 0.07f, w * 0.18f, h * 0.43f, w * 0.18f, h * 0.65f)
        cubicTo(w * 0.18f, h * 0.83f, w * 0.32f, h * 0.93f, w * 0.5f, h * 0.93f)
        cubicTo(w * 0.68f, h * 0.93f, w * 0.82f, h * 0.83f, w * 0.82f, h * 0.65f)
        cubicTo(w * 0.82f, h * 0.43f, w * 0.5f, h * 0.07f, w * 0.5f, h * 0.07f)
        close()
    }
    drawPath(path, color, style = stroke)
}

private fun DrawScope.drawFlame(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
        moveTo(w * 0.5f, h * 0.06f)
        cubicTo(w * 0.64f, h * 0.24f, w * 0.8f, h * 0.38f, w * 0.8f, h * 0.63f)
        cubicTo(w * 0.8f, h * 0.82f, w * 0.67f, h * 0.94f, w * 0.5f, h * 0.94f)
        cubicTo(w * 0.33f, h * 0.94f, w * 0.2f, h * 0.82f, w * 0.2f, h * 0.63f)
        cubicTo(w * 0.2f, h * 0.45f, w * 0.32f, h * 0.33f, w * 0.39f, h * 0.18f)
        cubicTo(w * 0.42f, h * 0.33f, w * 0.46f, h * 0.43f, w * 0.5f, h * 0.48f)
    }
    drawPath(path, color, style = stroke)
}

private fun DrawScope.drawLeaf(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
        moveTo(w * 0.18f, h * 0.86f)
        cubicTo(w * 0.16f, h * 0.42f, w * 0.42f, h * 0.14f, w * 0.88f, h * 0.12f)
        cubicTo(w * 0.88f, h * 0.56f, w * 0.62f, h * 0.84f, w * 0.18f, h * 0.86f)
        close()
    }
    drawPath(path, color, style = stroke)
    drawLine(
        color = color,
        start = Offset(w * 0.18f, h * 0.86f),
        end = Offset(w * 0.66f, h * 0.38f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawClock(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    val radius = minOf(w, h) * 0.4f
    drawCircle(color, radius = radius, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
    drawLine(
        color = color,
        start = Offset(w * 0.5f, h * 0.5f),
        end = Offset(w * 0.5f, h * 0.24f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = Offset(w * 0.5f, h * 0.5f),
        end = Offset(w * 0.69f, h * 0.58f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawTrend(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    val points = listOf(
        Offset(w * 0.1f, h * 0.78f),
        Offset(w * 0.34f, h * 0.48f),
        Offset(w * 0.56f, h * 0.62f),
        Offset(w * 0.9f, h * 0.18f),
    )
    points.zipWithNext().forEach { (start, end) ->
        drawLine(color, start, end, strokeWidth = stroke.width, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawBowl(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
        moveTo(w * 0.1f, h * 0.45f)
        lineTo(w * 0.9f, h * 0.45f)
        cubicTo(w * 0.9f, h * 0.7f, w * 0.74f, h * 0.86f, w * 0.5f, h * 0.86f)
        cubicTo(w * 0.26f, h * 0.86f, w * 0.1f, h * 0.7f, w * 0.1f, h * 0.45f)
        close()
    }
    drawPath(path, color, style = stroke)
    drawLine(
        color = color,
        start = Offset(w * 0.5f, h * 0.45f),
        end = Offset(w * 0.5f, h * 0.8f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round,
    )
}

/**
 * A one-unit disclosure chevron for a row that opens in place: pointing down while the row is
 * closed, up while it is open. [LightIcons] has arrows but no chevron, so this is local.
 */
@Composable
fun ChevronGlyph(
    pointingUp: Boolean,
    modifier: Modifier = Modifier,
    sizeUnits: Float = 1f,
    color: Color = LightThemeTokens.colors.content,
) {
    Canvas(modifier = modifier.size(sizeUnits.gridUnitsAsDp())) {
        val stroke = Stroke(
            width = 1.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val w = size.width
        val h = size.height
        val arms = if (pointingUp) h * 0.62f else h * 0.38f
        val tip = if (pointingUp) h * 0.3f else h * 0.7f
        val path = Path().apply {
            moveTo(w * 0.2f, arms)
            lineTo(w * 0.5f, tip)
            lineTo(w * 0.8f, arms)
        }
        drawPath(path, color, style = stroke)
    }
}
