package dev.loosewire.lightfare.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIconConfiguration
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * The one stroke every locally drawn glyph uses: one dp, square caps, mitred joins, no fills.
 *
 * A single weight is what lets a flame sit beside a chevron without either looking imported.
 * [LightIcons] remains the family for bar controls (settings, add, back, search, alarm); its
 * drawables are filled and sized to a button, so they are never mixed into a text row.
 */
private val GlyphStrokeWidth = 1.dp

/**
 * The one glyph box the footer's bar controls use. Quick-add rows match it, so an icon beside a
 * label is the same optical size as the control below it.
 */
const val CONTROL_GLYPH_UNITS = 1.5f

/** The SDK's optical line weight: 1.9 units of ink in its 30.4-unit viewport. */
private const val SdkStrokeFraction = 1.9f / 30.4f

/** Local one-weight glyphs for the shapes the SDK set either lacks or draws filled. */
enum class Glyph {
    FLAME,
    LEAF,
    DROP,
    STAR,
    WEEK,
    BREAKFAST,
    LUNCH,
    DINNER,
    SNACKS,
    BARCODE,
    WEIGHT,
    HOUSE,
    CHECK_CIRCLE,
    CHEVRON_DOWN,
    CHEVRON_UP,
}

/** The meal mark for a stored meal name; an unknown meal falls back to snacks. */
fun mealGlyph(meal: String): Glyph = when (meal) {
    Meals.BREAKFAST -> Glyph.BREAKFAST
    Meals.LUNCH -> Glyph.LUNCH
    Meals.DINNER -> Glyph.DINNER
    else -> Glyph.SNACKS
}

/**
 * One glyph on one grid-unit box, drawn in the common stroke.
 *
 * Decorative by default: a glyph placed beside a label is cleared from the accessibility tree.
 * Pass [contentDescription] only when the glyph is the sole label of its control.
 */
@Composable
fun GlyphIcon(
    glyph: Glyph,
    modifier: Modifier = Modifier,
    sizeUnits: Float = 1f,
    color: Color = LightThemeTokens.colors.content,
    contentDescription: String? = null,
) {
    val semantics = if (contentDescription == null) {
        Modifier.clearAndSetSemantics { }
    } else {
        Modifier.semantics { this.contentDescription = contentDescription }
    }
    Canvas(modifier = modifier.size(sizeUnits.gridUnitsAsDp()).then(semantics)) {
        drawGlyph(glyph, color, glyphStroke())
    }
}

/**
 * The same glyph as a bar control: a bottom-bar item cannot take a composable, so the one-weight
 * drawing is wrapped in a painter at [CONTROL_GLYPH_UNITS]. The footer's home and save controls
 * are drawn here because the SDK set has no house, and its accept mark is a filled triangle.
 */
@Composable
fun glyphBarButton(
    glyph: Glyph,
    description: String,
    onClick: () -> Unit,
): LightBarButton.Icon {
    val color = LightThemeTokens.colors.content
    return LightBarButton.Icon(
        painter = remember(glyph, color) { GlyphPainter(glyph, color) },
        onClick = onClick,
        contentDescription = description,
        sizeUnits = CONTROL_GLYPH_UNITS,
    )
}

/**
 * An SDK drawable as a bar control, drawn at [scale] inside the same box. The SDK's `ADD`
 * drawable carries 2.3% more viewport padding at the bottom than its siblings, so a square box
 * alone leaves it visibly shorter; this lifts its ink onto the others' height.
 */
@Composable
fun scaledIconBarButton(
    icon: LightIconConfiguration,
    description: String,
    onClick: () -> Unit,
    scale: Float,
): LightBarButton.Icon {
    val color = LightThemeTokens.colors.content
    val base = painterResource(icon.drawableResource)
    return LightBarButton.Icon(
        painter = remember(base, color, scale) { ScaledPainter(base, color, scale) },
        onClick = onClick,
        contentDescription = description,
        sizeUnits = CONTROL_GLYPH_UNITS,
    )
}

private class ScaledPainter(
    private val base: Painter,
    private val color: Color,
    private val scale: Float,
) : Painter() {
    override val intrinsicSize: Size get() = base.intrinsicSize

    override fun DrawScope.onDraw() {
        val center = Offset(size.width / 2f, size.height / 2f)
        withTransform({ scale(scale, scale, pivot = center) }) {
            with(base) { draw(size, colorFilter = ColorFilter.tint(color)) }
        }
    }
}

private class GlyphPainter(
    private val glyph: Glyph,
    private val color: Color,
) : Painter() {
    override val intrinsicSize: Size = Size.Unspecified

    override fun DrawScope.onDraw() {
        drawGlyph(glyph, color, glyphStroke())
    }
}

private fun DrawScope.glyphStroke(): Stroke = Stroke(
    width = GlyphStrokeWidth.toPx(),
    cap = StrokeCap.Square,
    join = StrokeJoin.Miter,
)

private fun DrawScope.drawGlyph(glyph: Glyph, color: Color, stroke: Stroke) {
    when (glyph) {
        Glyph.FLAME -> drawFlame(color, stroke)
        Glyph.LEAF -> drawLeaf(color, stroke)
        Glyph.DROP -> drawDrop(color, stroke)
        Glyph.STAR -> drawStar(color, stroke)
        Glyph.WEEK -> drawWeek(color, stroke)
        Glyph.BREAKFAST -> drawBreakfast(color, stroke)
        Glyph.LUNCH -> drawLunch(color, stroke)
        Glyph.DINNER -> drawDinner(color, stroke)
        Glyph.SNACKS -> drawSnacks(color, stroke)
        Glyph.BARCODE -> drawBarcode(color)
        Glyph.WEIGHT -> drawWeight(color, stroke)
        Glyph.HOUSE -> drawHouse(color)
        Glyph.CHECK_CIRCLE -> drawCheckCircle(color, stroke)
        Glyph.CHEVRON_DOWN, Glyph.CHEVRON_UP -> drawChevron(
            color = color,
            stroke = stroke,
            pointingUp = glyph == Glyph.CHEVRON_UP,
        )
    }
}

/** A one-unit disclosure chevron: down while a row is closed, up while it is open. */
@Composable
fun ChevronGlyph(
    pointingUp: Boolean,
    modifier: Modifier = Modifier,
    sizeUnits: Float = 1f,
    color: Color = LightThemeTokens.colors.content,
) {
    GlyphIcon(
        glyph = if (pointingUp) Glyph.CHEVRON_UP else Glyph.CHEVRON_DOWN,
        modifier = modifier,
        sizeUnits = sizeUnits,
        color = color,
    )
}

/** A flame with the lower-left lick that keeps it from reading as a drop. */
private fun DrawScope.drawFlame(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
        moveTo(w * 0.354f, h * 0.604f)
        cubicTo(w * 0.412f, h * 0.604f, w * 0.458f, h * 0.558f, w * 0.458f, h * 0.5f)
        cubicTo(w * 0.458f, h * 0.443f, w * 0.437f, h * 0.417f, w * 0.417f, h * 0.375f)
        cubicTo(w * 0.372f, h * 0.285f, w * 0.408f, h * 0.206f, w * 0.5f, h * 0.125f)
        cubicTo(w * 0.521f, h * 0.229f, w * 0.583f, h * 0.308f, w * 0.667f, h * 0.396f)
        cubicTo(w * 0.75f, h * 0.463f, w * 0.792f, h * 0.542f, w * 0.792f, h * 0.625f)
        cubicTo(w * 0.792f, h * 1.014f, w * 0.208f, h * 1.014f, w * 0.208f, h * 0.625f)
        cubicTo(w * 0.208f, h * 0.577f, w * 0.226f, h * 0.529f, w * 0.25f, h * 0.5f)
        cubicTo(w * 0.25f, h * 0.558f, w * 0.297f, h * 0.604f, w * 0.354f, h * 0.604f)
        close()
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
        cap = stroke.cap,
    )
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

/** Five points, outline only: the SDK star is filled and belongs to a button, not a kicker. */
private fun DrawScope.drawStar(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.52f
    val outer = minOf(w, h) * 0.42f
    val inner = outer * 0.45f
    val path = Path()
    repeat(10) { index ->
        val radius = if (index % 2 == 0) outer else inner
        val angle = (-PI / 2 + index * PI / 5).toFloat()
        val x = cx + radius * cos(angle)
        val y = cy + radius * sin(angle)
        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color, style = stroke)
}

/** Seven points, one per day: the week section's own chart, at kicker size. */
private fun DrawScope.drawWeek(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    val heights = floatArrayOf(0.74f, 0.52f, 0.66f, 0.40f, 0.56f, 0.30f, 0.16f)
    val path = Path()
    heights.forEachIndexed { index, fraction ->
        val x = w * (0.08f + 0.84f * index / (heights.size - 1))
        val y = h * fraction
        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, color, style = stroke)
}

/** A rising sun over the horizon: morning. */
private fun DrawScope.drawBreakfast(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
        moveTo(w * 0.16f, h * 0.74f)
        cubicTo(w * 0.16f, h * 0.34f, w * 0.84f, h * 0.34f, w * 0.84f, h * 0.74f)
        moveTo(w * 0.08f, h * 0.74f)
        lineTo(w * 0.92f, h * 0.74f)
    }
    drawPath(path, color, style = stroke)
}

/** A bowl: midday. */
private fun DrawScope.drawLunch(color: Color, stroke: Stroke) {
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
}

/** A plate: evening. */
private fun DrawScope.drawDinner(color: Color, stroke: Stroke) {
    val center = Offset(size.width * 0.5f, size.height * 0.52f)
    val unit = minOf(size.width, size.height)
    drawCircle(color, radius = unit * 0.38f, center = center, style = stroke)
    drawCircle(color, radius = unit * 0.21f, center = center, style = stroke)
}

/** An apple with its stem and leaf: between meals. */
private fun DrawScope.drawSnacks(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    val unit = minOf(w, h)
    drawCircle(
        color = color,
        radius = unit * 0.3f,
        center = Offset(w * 0.5f, h * 0.6f),
        style = stroke,
    )
    drawLine(
        color = color,
        start = Offset(w * 0.5f, h * 0.3f),
        end = Offset(w * 0.56f, h * 0.14f),
        strokeWidth = stroke.width,
        cap = stroke.cap,
    )
    val leaf = Path().apply {
        moveTo(w * 0.56f, h * 0.18f)
        cubicTo(w * 0.68f, h * 0.06f, w * 0.82f, h * 0.1f, w * 0.82f, h * 0.2f)
        cubicTo(w * 0.7f, h * 0.26f, w * 0.62f, h * 0.24f, w * 0.56f, h * 0.18f)
    }
    drawPath(leaf, color, style = stroke)
}

/** A product code: bars of alternating width on a plain field. */
private fun DrawScope.drawBarcode(color: Color) {
    val w = size.width
    val h = size.height
    val bars = listOf(
        0.08f to 0.035f,
        0.19f to 0.02f,
        0.28f to 0.05f,
        0.41f to 0.02f,
        0.50f to 0.035f,
        0.61f to 0.02f,
        0.70f to 0.05f,
        0.83f to 0.02f,
        0.91f to 0.035f,
    )
    bars.forEach { (left, width) ->
        drawRect(
            color = color,
            topLeft = Offset(w * left, h * 0.14f),
            size = Size(w * width, h * 0.72f),
        )
    }
}

/** A bathroom scale: the body, its dial and the needle. */
private fun DrawScope.drawWeight(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    val body = Path().apply {
        moveTo(w * 0.14f, h * 0.18f)
        lineTo(w * 0.86f, h * 0.18f)
        lineTo(w * 0.86f, h * 0.82f)
        lineTo(w * 0.14f, h * 0.82f)
        close()
    }
    drawPath(body, color, style = stroke)
    drawArc(
        color = color,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(w * 0.32f, h * 0.34f),
        size = Size(w * 0.36f, h * 0.36f),
        style = stroke,
    )
    drawLine(
        color = color,
        start = Offset(w * 0.5f, h * 0.52f),
        end = Offset(w * 0.61f, h * 0.4f),
        strokeWidth = stroke.width,
        cap = stroke.cap,
    )
}

/**
 * A house for the footer's home door, drawn to the SDK's weight: the SDK ships no house, and a
 * one-dp hairline beside four filled drawables reads as a different family. The line is
 * [SdkStrokeFraction] of the box (1.9 units in the SDK's 30.4-unit viewport), and the path is
 * laid out so its ink fills the square: the apex's mitre reaches the top edge and the walls the
 * side edges.
 */
private fun DrawScope.drawHouse(color: Color) {
    val box = minOf(size.width, size.height)
    val left = (size.width - box) / 2f
    val top = (size.height - box) / 2f
    val stroke = box * SdkStrokeFraction
    val half = stroke / 2f
    val apexHalfAngle = (49f * PI / 180f).toFloat()
    // The mitre at the apex reaches beyond the centre line by half the stroke over sin(θ/2).
    val apex = top + half / sin(apexHalfAngle)
    val eave = apex + (box / 2f - half) / tan(apexHalfAngle)
    val floor = top + box - half
    val wall = left + half
    val rightWall = left + box - half
    val house = Path().apply {
        moveTo(left + box / 2f, apex)
        lineTo(rightWall, eave)
        lineTo(rightWall, floor)
        lineTo(wall, floor)
        lineTo(wall, eave)
        close()
    }
    drawPath(
        house,
        color,
        style = Stroke(width = stroke, cap = StrokeCap.Square, join = StrokeJoin.Miter),
    )
    val doorHalf = box * 0.11f
    val door = Path().apply {
        moveTo(left + box / 2f - doorHalf, floor)
        lineTo(left + box / 2f - doorHalf, top + box * 0.62f)
        lineTo(left + box / 2f + doorHalf, top + box * 0.62f)
        lineTo(left + box / 2f + doorHalf, floor)
    }
    drawPath(
        door,
        color,
        style = Stroke(width = stroke, cap = StrokeCap.Square, join = StrokeJoin.Miter),
    )
}

/** A check inside a ring: the logged item's save, at the same one-dp weight as the family. */
private fun DrawScope.drawCheckCircle(color: Color, stroke: Stroke) {
    val unit = minOf(size.width, size.height)
    drawCircle(
        color = color,
        radius = unit * 0.44f,
        center = Offset(size.width * 0.5f, size.height * 0.5f),
        style = stroke,
    )
    val check = Path().apply {
        moveTo(size.width * 0.3f, size.height * 0.51f)
        lineTo(size.width * 0.45f, size.height * 0.66f)
        lineTo(size.width * 0.71f, size.height * 0.36f)
    }
    drawPath(check, color, style = stroke)
}

private fun DrawScope.drawChevron(color: Color, stroke: Stroke, pointingUp: Boolean) {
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
