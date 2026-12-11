package dev.loosewire.lightfare.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import dev.loosewire.lightfare.domain.AmountEdit
import dev.loosewire.lightfare.domain.AmountResult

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

/**
 * A `−`/`+` control whose touch target is at least two grid units each way. The row around it
 * keeps its geometry; only the glyph and its hit area grow.
 */
@Composable
fun StepGlyph(symbol: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .lightClickable(onClick = onClick)
            .heightIn(min = 2f.gridUnitsAsDp())
            .widthIn(min = 2f.gridUnitsAsDp()),
        contentAlignment = Alignment.Center,
    ) {
        LightText(text = symbol, variant = LightTextVariant.Subtitle)
    }
}
