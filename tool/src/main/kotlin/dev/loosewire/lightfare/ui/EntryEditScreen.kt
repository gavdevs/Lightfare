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
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightScrollBarPosition
import com.thelightphone.sdk.ui.LightScrollView
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeColors
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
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

data class EntryEditState(
    val entry: EntryEntity? = null,
    val quantity: Double = 1.0,
    val unit: Units.ServingUnit = Units.ServingUnit.SERVING,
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
                    val per100g = stored?.let { entry ->
                        entry.remoteFoodId?.let { remote?.food(it)?.per100g }
                            ?: entry.foodId?.let { foods.byId(it)?.per100g }
                            ?: EntryDetail.per100g(entry.amounts(), entry.grams)
                    } ?: NutrientAmounts()
                    Triple(stored, unitSystem, per100g)
                }
            }
            result.onSuccess { (stored, unitSystem, per100g) ->
                if (stored == null) {
                    _state.update { it.copy(loaded = true, error = "Entry not found") }
                } else {
                    val storedUnit = Units.ServingUnit.entries
                        .firstOrNull { it.label == stored.unit }
                        ?: Units.ServingUnit.GRAM
                    val unit = Units.preferredServingUnit(storedUnit, unitSystem)
                    val servingGrams = stored.servingGrams.takeIf { serving -> serving > 0.0 } ?: 100.0
                    _state.update {
                        it.copy(
                            entry = stored,
                            quantity = ServingEdit.displayQuantity(stored.grams, unit, servingGrams),
                            unit = unit,
                            grams = stored.grams,
                            servingGrams = servingGrams,
                            per100g = per100g,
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
                grams = ServingEdit.gramsFor(quantity, current.unit, current.servingGrams),
                error = null,
            )
        }
    }

    /** The display unit changes; [EntryEditState.grams] is deliberately untouched. */
    fun cycleUnit(forward: Boolean = true) {
        _state.update { current ->
            val unit = if (forward) EntryDetail.nextUnit(current.unit) else EntryDetail.previousUnit(current.unit)
            current.copy(
                unit = unit,
                quantity = ServingEdit.displayQuantity(current.grams, unit, current.servingGrams),
                error = null,
            )
        }
    }

    fun save() {
        val current = _state.value
        val entry = current.entry ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    repository.updateEntry(
                        id = entry.id,
                        quantity = current.quantity,
                        unit = current.unit,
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

    fun cancelDelete() {
        _state.update { it.copy(confirmDelete = false) }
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
    private val history: PanelHistory,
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
                LightTopBar(center = LightTopBarCenter.Text("FOOD"))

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
                        onUnit = viewModel::cycleUnit,
                    )
                }

                if (entry != null) {
                    if (state.confirmDelete) {
                        LightBottomBar(
                            items = listOf(
                                LightBarButton.Text(text = "CANCEL", onClick = viewModel::cancelDelete),
                                LightBarButton.Text(text = "CONFIRM DELETE", onClick = viewModel::delete),
                            ),
                        )
                    } else {
                        LightBottomBar(
                            items = listOf(
                                LightBarButton.Text(text = "DELETE", onClick = viewModel::requestDelete),
                                LightBarButton.Text(text = "SAVE", onClick = viewModel::save),
                            ),
                        )
                    }
                }

                Footer(
                    history = history,
                    onBack = { goBack() },
                    onAdd = {
                        navigateTo(
                            { AddScreen(it, DayKey.today(), null, history.push(Panel.ADD)) },
                        )
                    },
                    onDiary = {
                        navigateTo({ DiaryScreen(it, DayKey.today(), history.push(Panel.DIARY)) })
                    },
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
    onUnit: (Boolean) -> Unit,
) {
    val ratio = if (entry.grams > 0.0) state.grams / entry.grams else 1.0
    val amounts = entry.amounts().scaledBy(ratio)
    val step = EntryDetail.stepFor(state.unit)
    val equivalents = EntryDetail.units
        .filter { it != state.unit }
        .mapNotNull { unit ->
            if (unit == Units.ServingUnit.SERVING && state.servingGrams <= 0.0) {
                null
            } else {
                val quantity = ServingEdit.displayQuantity(state.grams, unit, state.servingGrams)
                "${Format.quantity(quantity)} ${unit.label.uppercase(Locale.US)}"
            }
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
                "${Format.quantity(state.quantity)} ${state.unit.label.uppercase(Locale.US)}",
        )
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 0.75f.gridUnitsAsDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LightText(
                text = "AMOUNT",
                variant = LightTextVariant.Detail,
                lighten = true,
                modifier = Modifier.weight(1f),
            )
            LightText(
                text = "-",
                variant = LightTextVariant.Heading,
                modifier = Modifier
                    .lightClickable { onQuantity(-step) }
                    .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
            )
            LightText(
                text = "${Format.quantity(state.quantity)} ${state.unit.label.uppercase(Locale.US)}",
                variant = LightTextVariant.Fine,
                align = TextAlign.Center,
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
                text = "‹",
                variant = LightTextVariant.Heading,
                modifier = Modifier
                    .lightClickable { onUnit(false) }
                    .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
            )
            LightText(
                text = state.unit.label.uppercase(Locale.US),
                variant = LightTextVariant.Copy,
            )
            LightText(
                text = "›",
                variant = LightTextVariant.Heading,
                modifier = Modifier
                    .lightClickable { onUnit(true) }
                    .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
            )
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

        if (state.confirmDelete) {
            LightText(
                text = "DELETE THIS ENTRY?",
                variant = LightTextVariant.Copy,
                modifier = Modifier.padding(top = 0.75f.gridUnitsAsDp()),
            )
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
