package dev.loosewire.lightfare.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightScrollBarPosition
import com.thelightphone.sdk.ui.LightScrollView
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeColors
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import dev.loosewire.lightfare.data.Databases
import dev.loosewire.lightfare.data.DiaryRepository
import dev.loosewire.lightfare.data.EntryEntity
import dev.loosewire.lightfare.data.FoodRepository
import dev.loosewire.lightfare.data.RemoteFoodCache
import dev.loosewire.lightfare.data.amounts
import dev.loosewire.lightfare.data.unitSystem
import dev.loosewire.lightfare.domain.DayKey
import dev.loosewire.lightfare.domain.EntryDetail
import dev.loosewire.lightfare.domain.EntryUnit
import dev.loosewire.lightfare.domain.FoodPortion
import dev.loosewire.lightfare.domain.FoodSource
import dev.loosewire.lightfare.domain.NutrientAmounts
import dev.loosewire.lightfare.domain.NutrientStatus
import dev.loosewire.lightfare.domain.ServingEdit
import dev.loosewire.lightfare.domain.Units
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** The logged item's three controls: two footer slots and the top-left back that cancels. */
enum class ItemControl { TRASH, CHECK, BACK }

/** What a press asks the view to do. [BACK] has no write, so cancel can never commit an edit. */
enum class ItemWrite { ARM, DELETE, SAVE }

/** Trash arms on the first press and deletes on the second; the check saves; back cancels. */
fun itemWrite(control: ItemControl, armed: Boolean): ItemWrite? = when (control) {
    ItemControl.TRASH -> if (armed) ItemWrite.DELETE else ItemWrite.ARM
    ItemControl.CHECK -> ItemWrite.SAVE
    ItemControl.BACK -> null
}

data class EntryEditState(
    val entry: EntryEntity? = null,
    val quantity: Double = 1.0,
    val unit: EntryUnit = EntryUnit.Serving,
    /** Grams, ounces, the food's serving, then its USDA portions. */
    val units: List<EntryUnit> = EntryDetail.standardUnits,
    val unitMenuOpen: Boolean = false,
    val grams: Double = 0.0,
    val servingGrams: Double = 100.0,
    /** The whole food's 100 g vector: shipped data, or a custom entry's snapshot scaled up. */
    val per100g: NutrientAmounts = NutrientAmounts(),
    val source: String = EntryDetail.BUNDLED_SOURCE,
    val loaded: Boolean = false,
    val confirmDelete: Boolean = false,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val error: String? = null,
)

private data class EntrySnapshot(
    val entry: EntryEntity?,
    val unitSystem: Units.UnitSystem,
    val per100g: NutrientAmounts,
    val portions: List<FoodPortion>,
)

class EntryEditViewModel(
    private val repository: DiaryRepository,
    private val foods: FoodRepository,
    private val remote: RemoteFoodCache?,
    private val entryId: Long,
) : LightViewModel<Unit>() {
    private val _state = MutableStateFlow(EntryEditState())
    val state: StateFlow<EntryEditState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val stored = repository.entry(entryId)
                    val unitSystem = repository.settings().unitSystem()
                    val food = stored?.foodId?.let { foods.byId(it) }
                    val remoteFood = stored?.remoteFoodId?.let { remote?.food(it) }
                    val per100g = remoteFood?.per100g
                        ?: food?.per100g
                        ?: stored?.let { EntryDetail.per100g(it.amounts(), it.grams) }
                        ?: NutrientAmounts()
                    val portions = when {
                        stored == null -> emptyList()
                        stored.foodId != null -> foods.portions(stored.foodId)
                        remoteFood != null -> remoteFood.servings.map {
                            FoodPortion(label = it.label, grams = it.grams)
                        }
                        else -> emptyList()
                    }
                    EntrySnapshot(stored, unitSystem, per100g, portions)
                }
            }
            result.onSuccess { snapshot ->
                val stored = snapshot.entry
                if (stored == null) {
                    _state.update { it.copy(loaded = true, error = "Entry not found") }
                } else {
                    val servingGrams = stored.servingGrams.takeIf { serving -> serving > 0.0 } ?: 100.0
                    val units = EntryDetail.unitChoices(servingGrams, snapshot.portions)
                    val storedUnit = Units.ServingUnit.entries
                        .firstOrNull { it.label == stored.unit }
                        ?: Units.ServingUnit.GRAM
                    val preferred = when (
                        Units.preferredServingUnit(storedUnit, snapshot.unitSystem)
                    ) {
                        Units.ServingUnit.OUNCE -> EntryUnit.Ounce
                        Units.ServingUnit.SERVING -> EntryUnit.Serving
                        else -> EntryUnit.Gram
                    }
                    val unit = preferred.takeIf { it in units } ?: units.first()
                    _state.update {
                        it.copy(
                            entry = stored,
                            quantity = ServingEdit.round2(unit.countFor(stored.grams, servingGrams)),
                            unit = unit,
                            units = units,
                            unitMenuOpen = false,
                            grams = stored.grams,
                            servingGrams = servingGrams,
                            per100g = snapshot.per100g,
                            source = EntryDetail.source(stored.foodId, stored.remoteFoodId),
                            loaded = true,
                            error = null,
                        )
                    }
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(loaded = true, error = error.message ?: "Could not read the entry")
                }
            }
        }
    }

    fun changeQuantity(delta: Double) {
        _state.update { current ->
            val quantity = ServingEdit.stepperQuantity(current.quantity, delta)
            current.copy(
                quantity = quantity,
                grams = ServingEdit.round2(current.unit.gramsFor(quantity, current.servingGrams)),
                error = null,
            )
        }
    }

    fun toggleUnitMenu() {
        _state.update { it.copy(unitMenuOpen = !it.unitMenuOpen) }
    }

    /**
     * Grams, ounces and servings keep the canonical grams and re-express the count. A USDA portion
     * starts at one measure, so its gram weight is the portion's own weight.
     */
    fun chooseUnit(unit: EntryUnit) {
        _state.update { current ->
            if (unit is EntryUnit.Portion) {
                current.copy(
                    unit = unit,
                    quantity = 1.0,
                    grams = ServingEdit.round2(unit.gramsFor(1.0, current.servingGrams)),
                    unitMenuOpen = false,
                    error = null,
                )
            } else {
                current.copy(
                    unit = unit,
                    quantity = ServingEdit.round2(unit.countFor(current.grams, current.servingGrams)),
                    unitMenuOpen = false,
                    error = null,
                )
            }
        }
    }

    fun save() {
        val current = _state.value
        val entry = current.entry ?: return
        // The footer is the only save control now, so this is the one gate before a write:
        // a unit that is no longer offered, or an amount the field could not have produced,
        // is refused here and the panel keeps the reason.
        when {
            current.unit !in current.units -> {
                _state.update { it.copy(error = "CHOOSE A UNIT") }
                return
            }

            !current.quantity.isFinite() || current.quantity <= 0.0 ||
                !current.grams.isFinite() || current.grams <= 0.0 -> {
                _state.update { it.copy(error = "ENTER AN AMOUNT ABOVE ZERO") }
                return
            }
        }
        // Storage stays grams: a chosen USDA portion saves as its gram weight, never as a count.
        val portion = current.unit is EntryUnit.Portion
        val unit = when {
            portion || current.unit == EntryUnit.Gram -> Units.ServingUnit.GRAM
            current.unit == EntryUnit.Ounce -> Units.ServingUnit.OUNCE
            else -> Units.ServingUnit.SERVING
        }
        val quantity = if (portion) current.grams else current.quantity
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    repository.updateEntry(
                        id = entry.id,
                        quantity = quantity,
                        unit = unit,
                        grams = current.grams,
                    )
                }
            }
            result.onSuccess { _state.update { it.copy(saved = true) } }
                .onFailure { error ->
                    _state.update { it.copy(error = error.message ?: "Could not save the entry") }
                }
        }
    }

    fun requestDelete() {
        _state.update { it.copy(confirmDelete = true) }
    }

    fun delete() {
        val entry = _state.value.entry ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { repository.deleteEntry(entry.id) }
            }
            result.onSuccess { _state.update { it.copy(deleted = true) } }
                .onFailure { error ->
                    _state.update {
                        it.copy(confirmDelete = false, error = error.message ?: "Could not delete the entry")
                    }
                }
        }
    }
}

class EntryEditScreen(
    sealedActivity: SealedLightActivity,
    private val entryId: Long,
) : LightScreen<Unit, EntryEditViewModel>(sealedActivity) {

    private val database = Databases.user(lightContext)
    private val repository = DiaryRepository(database)
    private val foods = FoodRepository(
        Databases.foods(lightContext).foodDao(),
        database.customFoodDao(),
    )
    private val remote = RemoteFoodCache(database.remoteFoodDao(), database.remoteBarcodeDao())

    override val viewModelClass: Class<EntryEditViewModel>
        get() = EntryEditViewModel::class.java

    override fun createViewModel(): EntryEditViewModel =
        EntryEditViewModel(repository, foods, remote, entryId)

    @Composable
    override fun Content() {
        val state by viewModel.state.collectAsState()

        LightTheme(colors = LightThemeColors.Dark) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                PanelTopBar(title = "FOOD", onBack = { goBack() })

                val entry = state.entry
                when {
                    !state.loaded -> Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        LightText("READING THE FOOD", variant = LightTextVariant.Detail, lighten = true)
                    }

                    entry == null -> Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        LightText(
                            text = (state.error ?: "ENTRY NOT FOUND").uppercase(Locale.US),
                            variant = LightTextVariant.Detail,
                            lighten = true,
                        )
                    }

                    else -> DetailPanel(
                        state = state,
                        entry = entry,
                        modifier = Modifier.weight(1f),
                        onQuantity = viewModel::changeQuantity,
                        onToggleUnit = viewModel::toggleUnitMenu,
                        onChooseUnit = viewModel::chooseUnit,
                    )
                }

                Footer(
                    panel = Panel.ENTRY_EDIT,
                    onTrash = {
                        when (itemWrite(ItemControl.TRASH, state.confirmDelete)) {
                            ItemWrite.DELETE -> viewModel.delete()
                            ItemWrite.ARM -> viewModel.requestDelete()
                            ItemWrite.SAVE, null -> Unit
                        }
                    },
                    onCheck = viewModel::save,
                    confirmingDelete = state.confirmDelete,
                )
            }

            LaunchedEffect(state.saved, state.deleted) {
                if (state.saved || state.deleted) goBack()
            }
        }
    }
}

@Composable
private fun DetailPanel(
    state: EntryEditState,
    entry: EntryEntity,
    modifier: Modifier,
    onQuantity: (Double) -> Unit,
    onToggleUnit: () -> Unit,
    onChooseUnit: (EntryUnit) -> Unit,
) {
    val ratio = if (entry.grams > 0.0) state.grams / entry.grams else 1.0
    val amounts = entry.amounts().scaledBy(ratio)
    val step = EntryDetail.stepFor(state.unit)
    val equivalents = EntryDetail.standardUnits
        .filter { it != state.unit }
        .map { unit ->
            val quantity = ServingEdit.round2(unit.countFor(state.grams, state.servingGrams))
            "${Format.quantity(quantity)} ${unit.label}"
        }

    LightScrollView(
        scrollBarPosition = LightScrollBarPosition.None,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
    ) {
        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))
        LightText(entry.name, variant = LightTextVariant.Heading, maxLines = 3)
        Kicker(
            "${Meals.label(entry.meal).uppercase(Locale.US)} · ${DayKey.shortLabel(entry.date)} · " +
                amountText(state.quantity, state.unit),
        )
        if (state.confirmDelete) {
            LightText(
                text = "CONFIRM DELETE · PRESS TRASH AGAIN",
                variant = LightTextVariant.Copy,
                modifier = Modifier.padding(top = 0.5f.gridUnitsAsDp()),
            )
        }
        Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))
        Hairline()

        Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))
        LightText(
            text = "${amounts.energyKcal?.let { Format.integer(it) } ?: "UNKNOWN"} KCAL",
            variant = LightTextVariant.Subheading,
        )
        LightText(
            text = listOf(
                macro("P", amounts.proteinG),
                macro("C", amounts.carbohydrateG),
                macro("F", amounts.fatG),
            ).joinToString(" · "),
            variant = LightTextVariant.Detail,
            lighten = true,
        )

        Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))
        Hairline()
        Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))

        LightText(
            text = "AMOUNT",
            variant = LightTextVariant.Detail,
            lighten = true,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 0.5f.gridUnitsAsDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LightText(
                text = "-",
                variant = LightTextVariant.Heading,
                modifier = Modifier
                    .lightClickable { onQuantity(-step) }
                    .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
            )
            LightText(
                text = amountText(state.quantity, state.unit),
                variant = LightTextVariant.Fine,
                align = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            LightText(
                text = "+",
                variant = LightTextVariant.Heading,
                modifier = Modifier
                    .lightClickable { onQuantity(step) }
                    .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
            )
        }

        if (equivalents.isNotEmpty()) {
            Kicker("= ${equivalents.joinToString(" · ")}")
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 0.75f.gridUnitsAsDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LightText(
                text = "UNIT",
                variant = LightTextVariant.Detail,
                lighten = true,
                modifier = Modifier.weight(1f),
            )
            LightText(
                text = optionLabel(state.unit) + (if (state.unitMenuOpen) " ▴" else " ▾"),
                variant = LightTextVariant.Copy,
                modifier = Modifier.lightClickable(onClick = onToggleUnit),
            )
        }

        if (state.unitMenuOpen) {
            state.units.forEach { option ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .lightClickable { onChooseUnit(option) }
                        .padding(vertical = 0.5f.gridUnitsAsDp()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LightText(
                        text = optionLabel(option),
                        variant = if (option == state.unit) LightTextVariant.Copy else LightTextVariant.Detail,
                        lighten = option != state.unit,
                    )
                }
            }
        }

        Hairline()
        Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))

        Kicker("NUTRITION · PER 100 G")
        Spacer(modifier = Modifier.height(0.25f.gridUnitsAsDp()))
        EntryDetail.table(state.per100g).forEachIndexed { index, status ->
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
            LightText(state.source, variant = LightTextVariant.Detail)
        }
        if (entry.remoteFoodId != null) {
            LightText(
                text = FoodSource.FAT_SECRET_CREDIT,
                variant = LightTextVariant.Detail,
                lighten = true,
                modifier = Modifier.padding(top = 0.25f.gridUnitsAsDp()),
            )
        }
        if (state.servingGrams > 0.0) {
            Kicker("1 SVC = ${Format.grams(state.servingGrams)} G")
        }

        state.error?.let {
            LightText(
                text = it.uppercase(Locale.US),
                variant = LightTextVariant.Detail,
                lighten = true,
                modifier = Modifier.padding(top = 0.75f.gridUnitsAsDp()),
            )
        }
        Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
    }
}

/** A macro in the entry's own portion; a missing value reads unknown, never zero. */
private fun macro(label: String, value: Double?): String =
    if (value == null) "$label UNKNOWN" else "$label ${Format.grams(value)} G"

/**
 * A dropdown entry: fixed units read `GRAMS`, a USDA portion reads `1 PORK CHOP - 85 G`. The
 * label is upper-cased with an explicit locale so it never depends on the device language.
 */
private fun optionLabel(unit: EntryUnit): String = when (unit) {
    is EntryUnit.Portion ->
        "${unit.portion.label.uppercase(Locale.US)} - ${Format.grams(unit.portion.grams)} G"
    else -> unit.label
}

/** The current count and unit, keeping the count distinct from a portion's own name. */
private fun amountText(quantity: Double, unit: EntryUnit): String =
    if (unit is EntryUnit.Portion) {
        if (quantity == 1.0) {
            optionLabel(unit)
        } else {
            "${Format.quantity(quantity)} × ${optionLabel(unit)}"
        }
    } else {
        "${Format.quantity(quantity)} ${optionLabel(unit)}"
    }

@Composable
private fun NutrientRow(status: NutrientStatus) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
    ) {
        LightText(
            text = status.definition.label.uppercase(Locale.US),
            variant = LightTextVariant.Detail,
            lighten = true,
            maxLines = 1,
            modifier = Modifier.weight(1.2f),
        )
        LightText(
            text = Format.nutrientValue(status),
            variant = LightTextVariant.Copy,
            align = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        LightText(
            text = Format.percent(status),
            variant = LightTextVariant.Detail,
            align = TextAlign.End,
            lighten = true,
            maxLines = 1,
            modifier = Modifier.width(2.5f.gridUnitsAsDp()),
        )
    }
}
