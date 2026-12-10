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
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightScrollBarPosition
import com.thelightphone.sdk.ui.LightScrollView
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextField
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
import dev.loosewire.lightfare.data.FoodChoice
import dev.loosewire.lightfare.data.FoodRepository
import dev.loosewire.lightfare.data.defaultEntryUnit
import dev.loosewire.lightfare.domain.ServingEdit
import dev.loosewire.lightfare.domain.Units
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AddState(
    val meal: String? = null,
    val suggestedMeal: String = Meals.forClock(),
    val query: String = "",
    val results: List<FoodChoice> = emptyList(),
    val searching: Boolean = false,
    val selected: FoodChoice? = null,
    val quantity: Double = 1.0,
    val unit: Units.ServingUnit = Units.ServingUnit.SERVING,
    val grams: Double = 0.0,
    val linkingBarcode: String? = null,
    val knownBarcode: String? = null,
    val savedId: Long? = null,
    val error: String? = null,
) {
    val kcal: Double?
        get() = selected?.per100g?.forGrams(grams)?.energyKcal
}

class AddViewModel(
    private val diary: DiaryRepository,
    private val foods: FoodRepository,
    private val date: String,
    initialMeal: String?,
) : LightViewModel<Long>() {
    private val _state = MutableStateFlow(AddState(meal = initialMeal))
    val state: StateFlow<AddState> = _state.asStateFlow()
    private var searchGeneration = 0
    private var defaultUnit = Units.ServingUnit.SERVING

    init {
        viewModelScope.launch {
            defaultUnit = withContext(Dispatchers.IO) { diary.settings().defaultEntryUnit() }
        }
    }

    fun selectMeal(meal: String) {
        _state.update { it.copy(meal = meal) }
    }

    fun search(text: String) {
        val request = ++searchGeneration
        val query = text.trim()
        _state.update {
            it.copy(
                query = query,
                searching = query.isNotEmpty(),
                selected = null,
                knownBarcode = null,
                error = null,
            )
        }
        if (query.isEmpty()) {
            _state.update { it.copy(results = emptyList(), searching = false) }
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { foods.search(query) } }
            // Only the newest query may publish results.
            if (request != searchGeneration) return@launch
            result.onSuccess { choices ->
                val linkable = if (_state.value.linkingBarcode != null) {
                    choices.filter { it.foodId != null }
                } else {
                    choices
                }
                _state.update { it.copy(results = linkable, searching = false) }
            }.onFailure { error ->
                _state.update {
                    it.copy(searching = false, error = error.message ?: "Search failed")
                }
            }
        }
    }

    fun select(choice: FoodChoice) {
        val unit = defaultUnit
        _state.update {
            it.copy(
                selected = choice,
                quantity = ServingEdit.displayQuantity(choice.servingGrams, unit, choice.servingGrams),
                unit = unit,
                grams = choice.servingGrams,
            )
        }
    }

    fun clearSelection() {
        _state.update { it.copy(selected = null, knownBarcode = null) }
    }

    fun changeQuantity(delta: Double) {
        _state.update { current ->
            val quantity = ServingEdit.stepperQuantity(current.quantity, delta)
            current.copy(
                quantity = quantity,
                grams = ServingEdit.gramsFor(quantity, current.unit, current.selected?.servingGrams ?: 0.0),
            )
        }
    }

    /** Switching the display unit keeps [AddState.grams] exactly as it was. */
    fun cycleUnit() {
        _state.update { current ->
            val choice = current.selected ?: return@update current
            val next = current.unit.next()
            current.copy(
                unit = next,
                quantity = ServingEdit.displayQuantity(
                    current.grams,
                    next,
                    choice.servingGrams,
                ),
            )
        }
    }

    fun onBarcode(raw: String) {
        val code = raw.trim()
        if (code.isEmpty()) return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val link = diary.barcode(code)
                    link to link?.let { foods.byId(it.foodId) }
                }
            }
            result.onSuccess { (_, choice) ->
                if (choice != null) {
                    _state.update {
                        it.copy(
                            selected = choice,
                            quantity = 1.0,
                            unit = Units.ServingUnit.SERVING,
                            grams = choice.servingGrams,
                            linkingBarcode = null,
                            knownBarcode = code,
                            query = "",
                            results = emptyList(),
                            error = null,
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            selected = null,
                            linkingBarcode = code,
                            knownBarcode = null,
                            query = "",
                            results = emptyList(),
                            error = null,
                        )
                    }
                }
            }.onFailure { error ->
                _state.update { it.copy(error = error.message ?: "Could not read the barcode") }
            }
        }
    }

    fun save() {
        val current = _state.value
        val choice = current.selected ?: return
        val meal = current.meal ?: return
        val code = current.linkingBarcode
        if (code != null && choice.foodId == null) {
            _state.update { it.copy(error = "Custom foods cannot be linked to a barcode") }
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    if (code != null && choice.foodId != null) {
                        diary.linkBarcode(code, choice.foodId, choice.name)
                    }
                    diary.log(
                        choice = choice,
                        date = date,
                        meal = meal,
                        quantity = current.quantity,
                        unit = current.unit,
                        gramsOverride = current.grams,
                    )
                }
            }
            result.onSuccess { id -> _state.update { it.copy(savedId = id) } }
                .onFailure { error ->
                    _state.update { it.copy(error = error.message ?: "Could not save the entry") }
                }
        }
    }
}

class AddScreen(
    sealedActivity: SealedLightActivity,
    private val date: String,
    private val meal: String?,
    private val depth: Int,
) : LightScreen<Long, AddViewModel>(sealedActivity) {

    private val diary = DiaryRepository(Databases.user(lightContext))
    private val foods = FoodRepository(
        Databases.foods(lightContext).foodDao(),
        Databases.user(lightContext).customFoodDao(),
    )

    override val viewModelClass: Class<AddViewModel>
        get() = AddViewModel::class.java

    override fun createViewModel(): AddViewModel = AddViewModel(diary, foods, date, meal)

    @Composable
    override fun Content() {
        val state by viewModel.state.collectAsState()
        val targetMeal = state.meal

        LightTheme(colors = LightThemeColors.Dark) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                LightTopBar(
                    center = LightTopBarCenter.Text(
                        targetMeal?.let { "ADD · ${Meals.label(it).uppercase()}" } ?: "ADD TO",
                    ),
                )

                val selected = state.selected
                when {
                    targetMeal == null -> MealPickerPanel(
                        state = state,
                        modifier = Modifier.weight(1f),
                        onMeal = viewModel::selectMeal,
                    )

                    selected == null -> SearchPanel(
                        state = state,
                        modifier = Modifier.weight(1f),
                        onSearch = viewModel::search,
                        onSelect = viewModel::select,
                        editText = { title, text, onResult ->
                            editText(title = title, text = text, singleLine = true, submitLabel = "SEARCH", onResult = onResult)
                        },
                    )

                    else -> ServingPanel(
                        state = state,
                        choice = selected,
                        modifier = Modifier.weight(1f),
                        onQuantity = viewModel::changeQuantity,
                        onCycleUnit = viewModel::cycleUnit,
                    )
                }

                when {
                    targetMeal == null -> LightBottomBar(
                        items = listOf(
                            LightBarButton.Text(text = "CANCEL", onClick = { goBack() }),
                        ),
                    )

                    selected == null -> LightBottomBar(
                        items = listOf(
                            LightBarButton.Text(text = "CANCEL", onClick = { goBack() }),
                            LightBarButton.Text(
                                text = "BARCODE",
                                onClick = {
                                    navigateTo({ BarcodeScreen(it) }) { code ->
                                        viewModel.onBarcode(code)
                                    }
                                },
                            ),
                        ),
                    )

                    else -> LightBottomBar(
                        items = listOf(
                            LightBarButton.Text(text = "CANCEL", onClick = { goBack() }),
                            LightBarButton.Text(text = "BACK", onClick = viewModel::clearSelection),
                            LightBarButton.Text(
                                text = if (state.linkingBarcode != null) "LINK & ADD" else "SAVE",
                                onClick = viewModel::save,
                            ),
                        ),
                    )
                }

                Footer(
                    panel = Panel.ADD,
                    onLeft = { goHome(depth) },
                    onAdd = {
                        navigateTo({ AddScreen(it, date, null, depth + 1) })
                    },
                    onDiary = {
                        navigateTo({ DiaryScreen(it, date, depth + 1) })
                    },
                )
            }

            LaunchedEffect(state.savedId) {
                state.savedId?.let { goBack(it) }
            }
        }
    }
}

@Composable
private fun MealPickerPanel(
    state: AddState,
    modifier: Modifier,
    onMeal: (String) -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
    ) {
        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))
        Kicker("ADD TO")
        Spacer(modifier = Modifier.height(0.25f.gridUnitsAsDp()))
        Meals.ALL.forEach { meal ->
            val suggested = meal == state.suggestedMeal
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .lightClickable(onClick = { onMeal(meal) })
                    .padding(vertical = 0.75f.gridUnitsAsDp()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LightText(
                    text = if (suggested) "> ${Meals.label(meal).uppercase()}" else Meals.label(meal).uppercase(),
                    variant = if (suggested) LightTextVariant.Fine else LightTextVariant.Detail,
                    modifier = Modifier.weight(1f),
                )
                if (suggested) {
                    LightText(
                        text = "SUGGESTED",
                        variant = LightTextVariant.Detail,
                        lighten = true,
                    )
                }
            }
            Hairline()
        }
        LightText(
            text = "PRESELECTED FROM THE CLOCK",
            variant = LightTextVariant.Detail,
            lighten = true,
            modifier = Modifier.padding(top = 0.75f.gridUnitsAsDp()),
        )
    }
}

@Composable
private fun SearchPanel(
    state: AddState,
    modifier: Modifier,
    onSearch: (String) -> Unit,
    onSelect: (FoodChoice) -> Unit,
    editText: (String, String, (LightTextEditResult) -> Unit) -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
    ) {
        state.linkingBarcode?.let { code ->
            LightText(
                text = "CODE $code NOT LINKED · SEARCH A FOOD TO LINK",
                variant = LightTextVariant.Detail,
                modifier = Modifier.padding(vertical = 0.5f.gridUnitsAsDp()),
            )
        }
        LightTextField(
            label = "SEARCH",
            value = state.query,
            placeholder = "type a food name",
            onClick = {
                editText("Search", state.query) { result ->
                    if (result is LightTextEditResult.Submitted) onSearch(result.text)
                }
            },
        )

        state.error?.let { error ->
            LightText(
                text = error.uppercase(),
                variant = LightTextVariant.Detail,
                lighten = true,
                modifier = Modifier.padding(top = 0.5f.gridUnitsAsDp()),
            )
        }

        when {
            state.searching -> Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                LightText("SEARCHING", variant = LightTextVariant.Detail, lighten = true)
            }

            state.query.isEmpty() -> Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                LightText(
                    text = if (state.linkingBarcode != null) {
                        "SEARCH FOR THE FOOD THIS CODE BELONGS TO"
                    } else {
                        "SEARCH THE BUNDLED FOOD DATABASE"
                    },
                    variant = LightTextVariant.Detail,
                    lighten = true,
                    align = TextAlign.Center,
                )
            }

            state.results.isEmpty() -> Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                LightText("NO MATCHES", variant = LightTextVariant.Detail, lighten = true)
            }

            else -> LightScrollView(
                scrollBarPosition = LightScrollBarPosition.None,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                state.results.forEach { choice ->
                    SearchRow(choice = choice, onClick = { onSelect(choice) })
                    Hairline()
                }
            }
        }
    }
}

@Composable
private fun SearchRow(choice: FoodChoice, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .lightClickable(onClick = onClick)
            .padding(vertical = 0.6f.gridUnitsAsDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            LightText(choice.name, variant = LightTextVariant.Detail, maxLines = 2)
            LightText(
                text = "${choice.category.uppercase()} · ${Format.grams(choice.servingGrams)} G SERVING",
                variant = LightTextVariant.Detail,
                lighten = true,
                maxLines = 1,
            )
        }
        LightText(
            text = choice.per100g.energyKcal?.let { "${Format.integer(it)} KCAL" } ?: "UNKNOWN",
            variant = LightTextVariant.Detail,
            align = TextAlign.End,
        )
    }
}

@Composable
private fun ServingPanel(
    state: AddState,
    choice: FoodChoice,
    modifier: Modifier,
    onQuantity: (Double) -> Unit,
    onCycleUnit: () -> Unit,
) {
    val amounts = choice.per100g.forGrams(state.grams)
    LightScrollView(
        scrollBarPosition = LightScrollBarPosition.None,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
    ) {
        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))
        LightText(choice.name, variant = LightTextVariant.Heading, maxLines = 3)
        Kicker(
            "${choice.category.uppercase()} · ${choice.per100g.energyKcal?.let { Format.integer(it) } ?: "UNKNOWN"} KCAL / 100 G",
        )
        state.knownBarcode?.let { code ->
            LightText(
                text = "BARCODE $code · LINKED",
                variant = LightTextVariant.Detail,
                lighten = true,
                modifier = Modifier.padding(top = 0.25f.gridUnitsAsDp()),
            )
        }
        state.linkingBarcode?.let { code ->
            LightText(
                text = "BARCODE $code · LINK TO THIS FOOD ON SAVE",
                variant = LightTextVariant.Detail,
                modifier = Modifier.padding(top = 0.25f.gridUnitsAsDp()),
            )
        }
        Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))
        Hairline()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 0.75f.gridUnitsAsDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LightText("AMOUNT", variant = LightTextVariant.Detail, lighten = true, modifier = Modifier.weight(1f))
            LightText(
                text = "-",
                variant = LightTextVariant.Heading,
                modifier = Modifier
                    .lightClickable { onQuantity(-0.25) }
                    .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
            )
            LightText(
                text = Format.quantity(state.quantity),
                variant = LightTextVariant.Fine,
                align = TextAlign.Center,
            )
            LightText(
                text = "+",
                variant = LightTextVariant.Heading,
                modifier = Modifier
                    .lightClickable { onQuantity(0.25) }
                    .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
            )
        }

        Hairline()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 0.75f.gridUnitsAsDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LightText("UNIT", variant = LightTextVariant.Detail, lighten = true, modifier = Modifier.weight(1f))
            LightText(
                text = state.unit.label.uppercase(),
                variant = LightTextVariant.Copy,
                modifier = Modifier.lightClickable(onClick = onCycleUnit),
            )
        }

        Hairline()
        Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))

        LightText(
            text = "${Format.grams(state.grams)} G · ${state.kcal?.let { Format.integer(it) } ?: "UNKNOWN"} KCAL",
            variant = LightTextVariant.Fine,
        )
        LightText(
            text = "P ${Format.grams(amounts.proteinG)} G · C ${Format.grams(amounts.carbohydrateG)} G · F ${Format.grams(amounts.fatG)} G",
            variant = LightTextVariant.Detail,
            lighten = true,
        )
        if (state.unit == Units.ServingUnit.SERVING) {
            LightText(
                text = "1 SERVING = ${Format.grams(choice.servingGrams)} G (${choice.servingLabel})",
                variant = LightTextVariant.Detail,
                lighten = true,
                modifier = Modifier.padding(top = 0.5f.gridUnitsAsDp()),
            )
        }
        state.error?.let {
            LightText(
                text = it.uppercase(),
                variant = LightTextVariant.Detail,
                lighten = true,
                modifier = Modifier.padding(top = 0.5f.gridUnitsAsDp()),
            )
        }
        Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
    }
}
