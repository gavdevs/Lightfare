package dev.loosewire.lightfare.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant

/**
 * The app's whole type system: six roles, each one an SDK variant the phone already ships.
 *
 * Six is the number of jobs the screen actually has — a headline figure, a name, a choice, a
 * labelled value, a section label, an annotation. A seventh role would be a size nobody agreed
 * on; the old twelve variants invited exactly that drift.
 *
 * The SDK is the only source of type. It scales each variant to the phone's real height, so no
 * file here names a size, a font or tracking.
 */
enum class Role(val variant: LightTextVariant) {
    /** The one big number on a screen: kcal left, the water total, the weight, the elapsed fast. */
    HERO(LightTextVariant.Subtitle),

    /** A food's name, a panel's or a step's title. */
    TITLE(LightTextVariant.Heading),

    /** A picker option, a quick-add row, a meal name, a setting's value or the amount. */
    ITEM(LightTextVariant.Copy),

    /** A row's label with its value, every table cell, a copy row. */
    BODY(LightTextVariant.Fine),

    /** A section label: caps in the secondary ink, the only grey caps in a panel. */
    KICKER(LightTextVariant.Detail),

    /** An equivalent, a source credit, a unit hint or a database caveat. */
    CAPTION(LightTextVariant.Superfine),
}

/**
 * White at this alpha reads as `contentSecondary` (#BBB) on the black field. The menu's marked and
 * switched-off row dims its mark to the same ink as its word.
 */
const val SECONDARY_INK_ALPHA = 0xBB / 255f

/**
 * The only way a screen draws type. A call site names what the text is; the variant comes from
 * [Role].
 *
 * Two rules are structural rather than remembered: a [Role.KICKER] is always in the secondary ink,
 * so a section label cannot forget to be grey, and a [Role.HERO] always uses tabular figures,
 * because a hero is a number. [figures] switches on tabular digits for every other role: measured
 * values line up down a column and a ticking figure never shifts its neighbours.
 */
@Composable
fun RoleText(
    text: String,
    role: Role,
    modifier: Modifier = Modifier,
    align: TextAlign? = null,
    lighten: Boolean = false,
    underline: Boolean = false,
    strikethrough: Boolean = false,
    figures: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    lineHeight: TextUnit = TextUnit.Unspecified,
    color: Color? = null,
) {
    LightText(
        text = text,
        variant = role.variant,
        modifier = modifier,
        align = align,
        lighten = lighten || role == Role.KICKER,
        underline = underline,
        strikethrough = strikethrough,
        monospace = figures || role == Role.HERO,
        maxLines = maxLines,
        overflow = overflow,
        lineHeight = lineHeight,
        color = color,
    )
}
