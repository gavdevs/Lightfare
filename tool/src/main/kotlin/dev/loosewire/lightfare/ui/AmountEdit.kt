package dev.loosewire.lightfare.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import dev.loosewire.lightfare.domain.AmountBand as BandGeometry
import dev.loosewire.lightfare.domain.AmountEdit
import dev.loosewire.lightfare.domain.AmountResult
import dev.loosewire.lightfare.domain.Mark

/**
 * The one place an amount is typed: both screens share this parse and these notices. The editor
 * opens with the current amount filled in and `SET` commits it.
 */
fun SimpleLightScreen<*>.editAmount(
    title: String,
    current: Double,
    onAccepted: (Double) -> Unit,
    onRefused: (String) -> Unit,
) {
    editText(
        title = title,
        text = Format.quantity(current),
        singleLine = true,
        submitLabel = "SET",
    ) { result ->
        if (result !is LightTextEditResult.Submitted) return@editText
        when (val parsed = AmountEdit.parse(result.text)) {
            is AmountResult.Accepted -> onAccepted(parsed.value)
            is AmountResult.Refused -> onRefused(parsed.notice)
        }
    }
}

/** One length and one stroke, shared by both marks: the drawing has no second set of dimensions. */
private data class Bar(val length: Dp, val stroke: Dp)

/**
 * The amount control: a minus box, the typing band, a plus box. The marks are drawn from one
 * [Bar] so the plus is the minus bar twice, never a bigger glyph; the band fills the row's height
 * so a tap above, below or beside the number opens the editor.
 */
@Composable
fun AmountBand(
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bar = Bar(
        length = BandGeometry.BAR_UNITS.gridUnitsAsDp(),
        stroke = BandGeometry.STROKE_DP.dp,
    )
    val color = LightThemeTokens.colors.content
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AmountMark(Mark.MINUS, "Less", color, bar, onMinus)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .lightClickable(onClick = onEdit),
            contentAlignment = Alignment.Center,
        ) {
            // The number has no clickable of its own: pressing it presses the band.
            LightText(text = value, variant = LightTextVariant.Fine, align = TextAlign.Center)
        }
        AmountMark(Mark.PLUS, "More", color, bar, onPlus)
    }
}

@Composable
private fun AmountMark(
    mark: Mark,
    description: String,
    color: Color,
    bar: Bar,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(BandGeometry.MARK_UNITS.gridUnitsAsDp())
            .lightClickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().clearAndSetSemantics { }) {
            val half = bar.length.toPx() / 2f
            val stroke = bar.stroke.toPx()
            val center = Offset(size.width / 2f, size.height / 2f)
            drawLine(
                color = color,
                start = Offset(center.x - half, center.y),
                end = Offset(center.x + half, center.y),
                strokeWidth = stroke,
                cap = StrokeCap.Square,
            )
            if (BandGeometry.barsFor(mark) == 2) {
                drawLine(
                    color = color,
                    start = Offset(center.x, center.y - half),
                    end = Offset(center.x, center.y + half),
                    strokeWidth = stroke,
                    cap = StrokeCap.Square,
                )
            }
        }
    }
}
