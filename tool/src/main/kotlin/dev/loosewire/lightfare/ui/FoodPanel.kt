package dev.loosewire.lightfare.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import dev.loosewire.lightfare.domain.Choices
import dev.loosewire.lightfare.domain.EntryDetail
import dev.loosewire.lightfare.domain.EntryUnit
import dev.loosewire.lightfare.domain.Equivalent
import dev.loosewire.lightfare.domain.FoodChrome
import dev.loosewire.lightfare.domain.FoodFooter
import dev.loosewire.lightfare.domain.FoodSource
import dev.loosewire.lightfare.domain.NutrientAmounts
import dev.loosewire.lightfare.domain.NutrientStatus
import dev.loosewire.lightfare.domain.QuantityDraft
import dev.loosewire.lightfare.domain.equivalents
import dev.loosewire.lightfare.domain.foodKicker
import java.util.Locale

/** Everything the panel needs that is not the amount draft. Built by each route's view model. */
data class FoodContent(
    val name: String,
    val meal: String?,
    val date: String,
    val category: String?,
    val per100g: NutrientAmounts,
    val source: String,
    val servingGrams: Double,
    /** Add-only data: the barcode being linked. A logged entry passes null. */
    val barcodeNote: String? = null,
    val confirmingDelete: Boolean = false,
)

/**
 * The one food screen. Adding from search and opening a logged entry both draw this composable,
 * in this order, at this geometry; only [FoodChrome] may differ between the two uses.
 */
@Composable
fun FoodPanel(
    content: FoodContent,
    draft: QuantityDraft,
    chrome: FoodChrome,
    modifier: Modifier = Modifier,
    reservesQuickAdd: Boolean = false,
    onStep: (Double) -> Unit,
    onEditAmount: () -> Unit,
    onChooseUnit: () -> Unit,
) {
    val amounts = content.per100g.forGrams(draft.grams)
    val alternatives = equivalents(draft.grams, draft.servingGrams, draft.unit)

    FareScroll(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
    ) {
        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))
        RoleText(content.name, role = Role.TITLE, maxLines = 3)
        Kicker(
            foodKicker(
                kicker = chrome.kicker,
                meal = content.meal,
                date = content.date,
                category = content.category,
                energyPer100g = content.per100g.energyKcal,
                amount = amountText(draft.quantity, draft.unit),
            ),
            figures = true,
        )
        content.barcodeNote?.let { note ->
            RoleText(
                text = note,
                role = Role.CAPTION,
                lighten = true,
                figures = true,
                modifier = Modifier.padding(top = 0.25f.gridUnitsAsDp()),
            )
        }
        if (content.confirmingDelete) {
            RoleText(
                text = "CONFIRM DELETE · PRESS TRASH AGAIN",
                role = Role.BODY,
                modifier = Modifier.padding(top = 0.5f.gridUnitsAsDp()),
            )
        }
        Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))
        Hairline()

        Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))
        RoleText(
            text = "${amounts.energyKcal?.let { Format.integer(it) } ?: "UNKNOWN"} KCAL",
            role = Role.HERO,
            figures = true,
        )
        RoleText(
            text = listOf(
                macro("P", amounts.proteinG),
                macro("C", amounts.carbohydrateG),
                macro("F", amounts.fatG),
            ).joinToString(" · "),
            role = Role.BODY,
            lighten = true,
            figures = true,
        )

        Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))
        Hairline()
        Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))

        RoleText(text = "AMOUNT", role = Role.KICKER)
        AmountBand(
            value = amountText(draft.quantity, draft.unit),
            onMinus = { onStep(-draft.unit.step) },
            onPlus = { onStep(draft.unit.step) },
            onEdit = onEditAmount,
            modifier = Modifier.padding(vertical = 0.5f.gridUnitsAsDp()),
        )

        if (alternatives.isNotEmpty()) {
            RoleText(
                text = "= ${alternatives.joinToString(" · ") { it.text() }}",
                role = Role.CAPTION,
                figures = true,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 0.75f.gridUnitsAsDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoleText(
                text = "UNIT",
                role = Role.BODY,
                lighten = true,
                modifier = Modifier.weight(1f),
            )
            RoleText(
                text = Choices.entryLabel(draft.unit) + " ▾",
                role = Role.BODY,
                modifier = Modifier.lightClickable(onClick = onChooseUnit),
            )
        }

        Hairline()
        Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))

        Kicker("NUTRITION · PER 100 G", figures = true)
        Spacer(modifier = Modifier.height(0.25f.gridUnitsAsDp()))
        EntryDetail.table(content.per100g).forEachIndexed { index, status ->
            if (index > 0) Spacer(modifier = Modifier.height(0.15f.gridUnitsAsDp()))
            NutrientRow(status)
        }

        Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))
        Hairline()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 0.75f.gridUnitsAsDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Kicker("SOURCE", modifier = Modifier.weight(1f))
            RoleText(content.source, role = Role.BODY)
        }
        if (content.source == FoodSource.FAT_SECRET) {
            RoleText(
                text = FoodSource.FAT_SECRET_CREDIT,
                role = Role.CAPTION,
                lighten = true,
                modifier = Modifier.padding(top = 0.25f.gridUnitsAsDp()),
            )
        }
        if (content.servingGrams > 0.0) {
            RoleText(
                text = "1 SVC = ${Format.grams(content.servingGrams)} G",
                role = Role.CAPTION,
                figures = true,
            )
        }

        draft.notice?.let { notice ->
            RoleText(
                text = notice.uppercase(Locale.US),
                role = Role.BODY,
                lighten = true,
                modifier = Modifier.padding(top = 0.75f.gridUnitsAsDp()),
            )
        }
        Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
        if (reservesQuickAdd) {
            Spacer(modifier = Modifier.height(QUICK_ADD_RESERVE_UNITS.gridUnitsAsDp()))
        }
    }
}

/**
 * The one food footer. Adding gets a single add action; a logged entry gets trash then save, with
 * the trash arming on the first press and deleting on the second.
 */
@Composable
fun FoodFooterBar(
    footer: FoodFooter,
    confirmingDelete: Boolean,
    addLabel: String,
    onAdd: () -> Unit,
    onArmDelete: () -> Unit,
    onDelete: () -> Unit,
    onSave: () -> Unit,
) {
    when (footer) {
        FoodFooter.ADD -> LightBottomBar(
            items = listOf(LightBarButton.Text(text = addLabel, onClick = onAdd)),
        )

        FoodFooter.SAVE_AND_DELETE -> EntryActions(
            onTrash = {
                when (itemWrite(ItemControl.TRASH, confirmingDelete)) {
                    ItemWrite.DELETE -> onDelete()
                    ItemWrite.ARM -> onArmDelete()
                    ItemWrite.SAVE, null -> Unit
                }
            },
            onCheck = onSave,
            confirmingDelete = confirmingDelete,
        )
    }
}

private fun Equivalent.text(): String = "${Format.quantity(count)} $label"

/** A macro in the current amount; a missing value reads unknown, never zero. */
private fun macro(label: String, value: Double?): String =
    if (value == null) "$label UNKNOWN" else "$label ${Format.grams(value)} G"

/**
 * The current count and unit, keeping the count distinct from a portion's own name. The label
 * comes from [Choices] so both uses of the food screen never drift.
 */
private fun amountText(quantity: Double, unit: EntryUnit): String =
    if (unit is EntryUnit.Portion) {
        if (quantity == 1.0) {
            Choices.entryLabel(unit)
        } else {
            "${Format.quantity(quantity)} × ${Choices.entryLabel(unit)}"
        }
    } else {
        "${Format.quantity(quantity)} ${Choices.entryLabel(unit)}"
    }

@Composable
private fun NutrientRow(status: NutrientStatus) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
    ) {
        RoleText(
            text = status.definition.label.uppercase(Locale.US),
            role = Role.BODY,
            lighten = true,
            maxLines = 1,
            modifier = Modifier.weight(1.2f),
        )
        RoleText(
            text = Format.nutrientValue(status),
            role = Role.BODY,
            figures = true,
            align = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        RoleText(
            text = Format.percent(status),
            role = Role.BODY,
            align = TextAlign.End,
            lighten = true,
            figures = true,
            maxLines = 1,
            modifier = Modifier.width(4f.gridUnitsAsDp()),
        )
    }
}
