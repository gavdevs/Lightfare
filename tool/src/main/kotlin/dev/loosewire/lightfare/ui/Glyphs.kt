package dev.loosewire.lightfare.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp

/**
 * A one-unit disclosure chevron for a row that opens in place: pointing down while the row is
 * closed, up while it is open. [LightIcons] has arrows but no chevron, so this is local.
 *
 * It is the only locally drawn glyph in the tool. Section anchors carry no art at all and the
 * footer uses SDK icons: a hand-drawn flame beside an SDK alarm reads as two icon families sharing
 * one panel, which is exactly how a mixed stroke weight looks on a 3.92" screen.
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
