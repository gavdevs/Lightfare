package dev.loosewire.lightfare.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightThemeTokens

/** Every panel the user can stand on; the footer derives its exit label from this. */
enum class Panel { HOME, DIARY, MEAL, ADD, SETTINGS, FAST, COPY, ENTRY_EDIT }

fun Panel.leftFooterLabel(): String = if (this == Panel.HOME) "FAST" else "HOME"

/**
 * Pops every panel above home. [depth] is the number of panels stacked above home, carried
 * through constructors because the SDK only exposes one-step [SimpleLightScreen.goBack].
 */
fun SimpleLightScreen<*>.goHome(depth: Int) {
    repeat(depth.coerceAtLeast(0)) { goBack() }
}

/** Persistent three-slot footer: exit on the left, circled plus in the centre, diary on the right. */
@Composable
fun Footer(
    panel: Panel,
    onLeft: () -> Unit,
    onAdd: () -> Unit,
    onDiary: () -> Unit,
) {
    val plus = rememberCirclePlusPainter()
    LightBottomBar(
        items = listOf(
            LightBarButton.Text(text = panel.leftFooterLabel(), onClick = onLeft),
            LightBarButton.Icon(
                painter = plus,
                onClick = onAdd,
                contentDescription = "Add food",
                sizeUnits = 3f,
            ),
            LightBarButton.Text(text = "DIARY", onClick = onDiary),
        ),
    )
}

@Composable
private fun rememberCirclePlusPainter(): Painter {
    val colors = LightThemeTokens.colors
    return remember(colors) { CirclePlusPainter(colors.content, colors.background) }
}

/** Filled circle with a plus cut out in the panel background. */
private class CirclePlusPainter(
    private val fill: Color,
    private val cut: Color,
) : Painter() {
    override val intrinsicSize: Size get() = Size.Unspecified

    override fun DrawScope.onDraw() {
        val diameter = size.minDimension
        val radius = diameter / 2f
        drawCircle(color = fill, radius = radius, center = center)
        val arm = diameter / 6f
        val stroke = diameter / 14f
        drawLine(
            color = cut,
            start = Offset(center.x - arm, center.y),
            end = Offset(center.x + arm, center.y),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = cut,
            start = Offset(center.x, center.y - arm),
            end = Offset(center.x, center.y + arm),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}
