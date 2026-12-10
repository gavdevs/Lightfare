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
import com.thelightphone.sdk.ui.LightBottomBarItem
import com.thelightphone.sdk.ui.LightIconConfiguration
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightThemeTokens

/** Every panel the user can stand on; the footer derives its exit glyph from this. */
enum class Panel { HOME, DIARY, ADD, SETTINGS, FAST, COPY, ENTRY_EDIT, WATER }

/** Back lives in exactly one place: the footer's left slot, on every panel above home. */
fun Panel.leftFooterIcon(): LightIconConfiguration =
    if (this == Panel.HOME) LightIcons.ALARM else LightIcons.BACK

fun Panel.leftFooterDescription(): String = if (this == Panel.HOME) "Fasting" else "Back"

/**
 * Pops every panel above home. [depth] is the number of panels stacked above home, carried
 * through constructors because the SDK only exposes one-step [SimpleLightScreen.goBack].
 */
fun SimpleLightScreen<*>.goHome(depth: Int) {
    repeat(depth.coerceAtLeast(0)) { goBack() }
}

/** Persistent three-slot footer: exit glyph on the left, circled plus in the centre, diary right. */
@Composable
fun Footer(
    panel: Panel,
    onLeft: () -> Unit,
    onAdd: (() -> Unit)?,
    onDiary: () -> Unit,
) {
    val plus = rememberCirclePlusPainter()
    LightBottomBar(
        items = listOf<LightBottomBarItem?>(
            LightBarButton.LightIcon(
                icon = panel.leftFooterIcon(),
                onClick = onLeft,
                contentDescription = panel.leftFooterDescription(),
            ),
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
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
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
