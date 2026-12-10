package dev.loosewire.lightfare.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightBottomBarItem
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightThemeTokens

/** Every panel the user can stand on. Home is the root and is never stacked above another. */
enum class Panel { HOME, DIARY, ADD, SETTINGS, FAST, COPY, ENTRY_EDIT, WATER }

/**
 * The panels opened above home, oldest first. A panel passes the stack it stands on to the panel
 * it opens, so every screen holds the history a single back step unwinds: home → diary → food
 * detail reads as `[DIARY, ENTRY_EDIT]` on the detail. Backing out hands control to the screen
 * that pushed this one, which already holds the shorter stack.
 */
data class PanelHistory(val panels: List<Panel> = emptyList()) {
    val atRoot: Boolean get() = panels.isEmpty()

    fun push(panel: Panel): PanelHistory = PanelHistory(panels + panel)

    /** `Home` only where there is no previous panel; every opened panel exits with `Back`. */
    fun exitDescription(): String = if (atRoot) "Home" else "Back"

    companion object {
        val ROOT = PanelHistory()
    }
}

/**
 * Persistent three-slot footer: exit glyph on the left, circled plus in the centre, diary right.
 * The left slot is the only back control; [onBack] is null at the root, where the slot is a
 * non-interactive `Home` marker because there is no panel behind it.
 */
@Composable
fun Footer(
    history: PanelHistory,
    onBack: (() -> Unit)?,
    onAdd: (() -> Unit)?,
    onDiary: () -> Unit,
) {
    val home = rememberHomePainter()
    val plus = rememberCirclePlusPainter()
    LightBottomBar(
        items = listOf<LightBottomBarItem?>(
            if (history.atRoot) {
                LightBarButton.Icon(
                    painter = home,
                    onClick = onBack,
                    contentDescription = history.exitDescription(),
                    sizeUnits = 2f,
                )
            } else {
                LightBarButton.LightIcon(
                    icon = LightIcons.BACK,
                    onClick = onBack,
                    contentDescription = history.exitDescription(),
                )
            },
            onAdd?.let { add ->
                LightBarButton.Icon(
                    painter = plus,
                    onClick = add,
                    contentDescription = "Add food",
                    // Same 2-unit box as the outlined glyphs beside it; the ring keeps the centre
                    // action legible without a filled disc pulling the whole bar.
                    sizeUnits = 2f,
                )
            },
            LightBarButton.LightIcon(
                icon = LightIcons.LIST,
                onClick = onDiary,
                contentDescription = "Diary",
            ),
        ),
    )
}

@Composable
private fun rememberCirclePlusPainter(): Painter {
    val colors = LightThemeTokens.colors
    return remember(colors) { CirclePlusPainter(colors.content, colors.background) }
}

@Composable
private fun rememberHomePainter(): Painter {
    val colors = LightThemeTokens.colors
    return remember(colors) { HomePainter(colors.content) }
}

/** Ring with a plus inside — outlined like its neighbours instead of a filled disc. */
private class CirclePlusPainter(
    private val ink: Color,
    private val field: Color,
) : Painter() {
    override val intrinsicSize: Size get() = Size.Unspecified

    override fun DrawScope.onDraw() {
        val diameter = size.minDimension
        val stroke = diameter / 14f
        val radius = (diameter - stroke) / 2f
        drawCircle(
            color = ink,
            radius = radius,
            center = center,
            style = Stroke(width = stroke),
        )
        val arm = diameter / 5f
        drawLine(
            color = ink,
            start = Offset(center.x - arm, center.y),
            end = Offset(center.x + arm, center.y),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = ink,
            start = Offset(center.x, center.y - arm),
            end = Offset(center.x, center.y + arm),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** House in the same one-unit stroke as the local glyphs; [LightIcons] carries no home shape. */
private class HomePainter(private val ink: Color) : Painter() {
    override val intrinsicSize: Size get() = Size.Unspecified

    override fun DrawScope.onDraw() {
        val w = size.width
        val h = size.height
        val stroke = Stroke(
            width = 1.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val roof = Path().apply {
            moveTo(w * 0.12f, h * 0.48f)
            lineTo(w * 0.5f, h * 0.16f)
            lineTo(w * 0.88f, h * 0.48f)
        }
        drawPath(roof, ink, style = stroke)
        val walls = Path().apply {
            moveTo(w * 0.22f, h * 0.42f)
            lineTo(w * 0.22f, h * 0.84f)
            lineTo(w * 0.78f, h * 0.84f)
            lineTo(w * 0.78f, h * 0.42f)
        }
        drawPath(walls, ink, style = stroke)
        val door = Path().apply {
            moveTo(w * 0.41f, h * 0.84f)
            lineTo(w * 0.41f, h * 0.63f)
            lineTo(w * 0.59f, h * 0.63f)
            lineTo(w * 0.59f, h * 0.84f)
        }
        drawPath(door, ink, style = stroke)
    }
}
