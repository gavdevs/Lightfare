package dev.loosewire.lightfare.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightTextField
import com.thelightphone.sdk.ui.LightTextFieldUnderlineStyle
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeColors
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import dev.loosewire.lightfare.BuildConfig
import dev.loosewire.lightfare.data.Databases
import dev.loosewire.lightfare.data.DiaryRepository
import dev.loosewire.lightfare.data.FoodChoice
import dev.loosewire.lightfare.data.FoodRepository
import dev.loosewire.lightfare.data.FoodServing
import dev.loosewire.lightfare.data.RemoteFoodCache
import dev.loosewire.lightfare.data.defaultEntryUnit
import dev.loosewire.lightfare.data.unitSystem
import dev.loosewire.lightfare.data.remote.FatSecretClient
import dev.loosewire.lightfare.data.remote.FatSecretConfig
import dev.loosewire.lightfare.data.remote.FoodSearch
import dev.loosewire.lightfare.data.remote.RemoteFoodSearch
import dev.loosewire.lightfare.data.remote.RemoteResult
import dev.loosewire.lightfare.domain.Choices
import dev.loosewire.lightfare.domain.ChoiceSet
import dev.loosewire.lightfare.domain.DayKey
import dev.loosewire.lightfare.domain.DayLedger
import dev.loosewire.lightfare.domain.EntryDetail
import dev.loosewire.lightfare.domain.EntryUnit
import dev.loosewire.lightfare.domain.FoodPortion
import dev.loosewire.lightfare.domain.FoodSource
import dev.loosewire.lightfare.domain.NutrientAmounts
import dev.loosewire.lightfare.domain.RemoteFailure
import dev.loosewire.lightfare.domain.SearchChrome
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

data class AddState(
    val meal: String? = null,
    val suggestedMeal: String = Meals.forClock(),
    val query: String = "",
    val results: List<FoodChoice> = emptyList(),
    val searching: Boolean = false,
    val selected: FoodChoice? = null,
    val quantity: Double = 1.0,
    val unit: EntryUnit = EntryUnit.Serving,
    /** Grams, ounces, the food's serving, then every household portion the food has. */
    val units: List<EntryUnit> = EntryDetail.standardUnits,
    val portions: List<FoodPortion> = emptyList(),
    val grams: Double = 0.0,
    val servingIndex: Int = 0,
    val linkingBarcode: String? = null,
    val knownBarcode: String? = null,
    val remoteConfigured: Boolean = false,
    val remoteNotice: String? = null,
    val savedId: Long? = null,
    val error: String? = null,
    /** Today's weigh-in, when one exists; the quick-add row reads it in the unit in force. */
    val todayWeightKg: Double? = null,
    val unitSystem: Units.UnitSystem = Units.UnitSystem.METRIC,
    /** The library opens with the search field focused; consuming it stops a second focus. */
    val focusOnOpen: Boolean = false,
    /** The day a copy would read from, and how many entries that day has for this meal. */
    val previousDate: String? = null,
    val previousItems: Int = 0,
) {
    /** The amount under consideration; it is a draft and never part of the day's totals. */
    val pending: NutrientAmounts?
        get() = selected?.per100g?.forGrams(grams)

    val kcal: Double?
        get() = pending?.let { DayLedger(pending = it).preview.energyKcal }

    /** The chosen named serving, or the food's single default when the provider sent none. */
    fun servingOf(choice: FoodChoice): FoodServing =
        choice.servings.getOrNull(servingIndex)
            ?: FoodServing(choice.servingLabel, choice.servingGrams)
}

class AddViewModel(
    private val diary: DiaryRepository,
    private val foods: FoodRepository,
    private val remote: RemoteFoodSearch?,
    private val date: String,
    initialMeal: String?,
    private val library: Boolean = false,
) : LightViewModel<Long>() {
    private val _state = MutableStateFlow(
        AddState(
            meal = initialMeal,
            remoteConfigured = remote?.configured == true,
            focusOnOpen = library,
        ),
    )
    val state: StateFlow<AddState> = _state.asStateFlow()
    private var searchGeneration = 0
    private var defaultUnit = Units.ServingUnit.SERVING

    init {
        viewModelScope.launch {
            defaultUnit = withContext(Dispatchers.IO) { diary.settings().defaultEntryUnit() }
        }
        // The library has no weigh-in row; quick add still opens with today's value.
        if (!library) refreshWeight()
        refreshCopy()
    }

    fun consumeFocusOnOpen() {
        _state.update { it.copy(focusOnOpen = false) }
    }

    /** The quick-add WEIGHT row: today's logged value, never a stored zero for a missing day. */
    fun refreshWeight() {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val settings = diary.settings()
                    diary.weightKg(DayKey.today()) to settings.unitSystem()
                }
            }
            loaded.onSuccess { (kilograms, system) ->
                _state.update { it.copy(todayWeightKg = kilograms, unitSystem = system) }
            }
        }
    }

    fun selectMeal(meal: String) {
        _state.update { it.copy(meal = meal) }
        refreshCopy()
    }

    /** The copy row's only input: the previous day and how many entries this meal has there. */
    fun refreshCopy() {
        val meal = _state.value.meal
        val previous = DayKey.shift(date, -1)
        viewModelScope.launch {
            val items = withContext(Dispatchers.IO) {
                runCatching { if (meal == null) 0 else diary.entries(previous, meal).size }
                    .getOrDefault(0)
            }
            _state.update { current ->
                // A meal chosen while the read ran owns the row now; do not publish a stale count.
                if (current.meal != meal) current
                else current.copy(previousDate = previous, previousItems = items)
            }
        }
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
                remoteNotice = null,
                error = null,
            )
        }
        if (query.isEmpty()) {
            _state.update {
                it.copy(results = emptyList(), searching = false, remoteNotice = null)
            }
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    remote?.search(query) ?: FoodSearch(foods.search(query))
                }
            }
            // Only the newest query may publish results.
            if (request != searchGeneration) return@launch
            result.onSuccess { found ->
                val linkable = if (_state.value.linkingBarcode != null) {
                    found.results.filter { it.foodId != null || it.remoteId != null }
                } else {
                    found.results
                }
                _state.update {
                    it.copy(
                        results = linkable,
                        searching = false,
                        remoteNotice = found.failure?.let(FoodSource::notice),
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        searching = false,
                        remoteNotice = null,
                        error = error.message ?: "Search failed",
                    )
                }
            }
        }
    }

    fun select(choice: FoodChoice) {
        if (choice.remoteId == null) {
            applySelection(choice)
            return
        }
        _state.update { it.copy(searching = true, error = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { remote?.resolve(choice) } }
            result.onSuccess { resolved ->
                when (resolved) {
                    is RemoteResult.Ok -> {
                        _state.update { it.copy(searching = false) }
                        applySelection(resolved.value)
                    }

                    is RemoteResult.Failed -> _state.update {
                        it.copy(
                            searching = false,
                            remoteNotice = FoodSource.notice(resolved.failure)
                                ?: "FAT SECRET DID NOT RETURN THIS FOOD",
                        )
                    }

                    null -> _state.update { it.copy(searching = false) }
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(searching = false, error = error.message ?: "Could not load the food")
                }
            }
        }
    }

    private fun applySelection(choice: FoodChoice) {
        viewModelScope.launch {
            // Portions live with the food, so they are read once here, not on every recomposition.
            val portions = withContext(Dispatchers.IO) {
                runCatching {
                    if (choice.foodId != null) {
                        foods.portions(choice.foodId)
                    } else {
                        choice.servings.map { FoodPortion(label = it.label, grams = it.grams) }
                    }
                }.getOrDefault(emptyList())
            }
            val serving = choice.servings.firstOrNull()
                ?: FoodServing(choice.servingLabel, choice.servingGrams)
            val units = EntryDetail.unitChoices(serving.grams, portions)
            val preferred = when (defaultUnit) {
                Units.ServingUnit.GRAM -> EntryUnit.Gram
                Units.ServingUnit.SERVING -> EntryUnit.Serving
                else -> EntryUnit.Gram
            }
            val unit = preferred.takeIf { it in units } ?: units.first()
            _state.update {
                it.copy(
                    selected = choice,
                    servingIndex = 0,
                    units = units,
                    portions = portions,
                    unit = unit,
                    grams = serving.grams,
                    quantity = ServingEdit.round2(unit.countFor(serving.grams, serving.grams)),
                    remoteNotice = null,
                    error = null,
                )
            }
        }
    }

    fun changeQuantity(delta: Double) {
        _state.update { current ->
            val choice = current.selected
            val servingGrams = choice?.let { current.servingOf(it).grams } ?: 0.0
            val quantity = ServingEdit.stepperQuantity(current.quantity, delta)
            current.copy(
                quantity = quantity,
                grams = ServingEdit.round2(current.unit.gramsFor(quantity, servingGrams)),
                error = null,
            )
        }
    }

    /** A typed amount replaces the count in the current unit and re-derives the canonical grams. */
    fun setQuantity(value: Double) {
        _state.update { current ->
            val choice = current.selected ?: return@update current
            val servingGrams = current.servingOf(choice).grams
            current.copy(
                quantity = ServingEdit.round2(value),
                grams = ServingEdit.round2(current.unit.gramsFor(value, servingGrams)),
                error = null,
            )
        }
    }

    fun reportError(message: String) {
        _state.update { it.copy(error = message) }
    }

    /**
     * Grams, ounces and servings keep the canonical grams and re-express the count. A household
     * portion starts at one measure and its own gram weight.
     */
    fun chooseUnit(unit: EntryUnit) {
        _state.update { current ->
            val choice = current.selected ?: return@update current
            val servingGrams = current.servingOf(choice).grams
            if (unit is EntryUnit.Portion) {
                current.copy(
                    unit = unit,
                    quantity = 1.0,
                    grams = ServingEdit.round2(unit.gramsFor(1.0, servingGrams)),
                    error = null,
                )
            } else {
                current.copy(
                    unit = unit,
                    quantity = ServingEdit.round2(unit.countFor(current.grams, servingGrams)),
                    error = null,
                )
            }
        }
    }

    /** Picking another named serving keeps the displayed servings count, not the gram value. */
    fun chooseServing(index: Int) {
        _state.update { current ->
            val choice = current.selected ?: return@update current
            val serving = choice.servings.getOrNull(index) ?: return@update current
            val grams = if (current.unit == EntryUnit.Serving) {
                ServingEdit.round2(current.quantity * serving.grams)
            } else {
                current.grams
            }
            current.copy(
                servingIndex = index,
                grams = grams,
                quantity = ServingEdit.round2(current.unit.countFor(grams, serving.grams)),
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
                    if (link != null) {
                        BarcodeLookup(foods.byId(link.foodId), null)
                    } else if (remote != null) {
                        when (val found = remote.barcode(code)) {
                            is RemoteResult.Ok -> BarcodeLookup(found.value, null)
                            is RemoteResult.Failed -> BarcodeLookup(null, found.failure)
                        }
                    } else {
                        BarcodeLookup(null, null)
                    }
                }
            }
            result.onSuccess { (choice, failure) ->
                if (choice != null) {
                    applySelection(choice)
                    _state.update {
                        it.copy(
                            knownBarcode = code,
                            linkingBarcode = null,
                            query = "",
                            results = emptyList(),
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
                            remoteNotice = failure?.let(FoodSource::notice),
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
        val serving = current.servingOf(choice)
        val chosen = choice.copy(
            servingGrams = serving.grams,
            servingLabel = serving.label,
        )
        val code = current.linkingBarcode
        // Storage stays canonical grams: a chosen household portion logs as its gram weight.
        val portion = current.unit is EntryUnit.Portion
        val storedUnit = when {
            portion || current.unit == EntryUnit.Gram -> Units.ServingUnit.GRAM
            current.unit == EntryUnit.Ounce -> Units.ServingUnit.OUNCE
            else -> Units.ServingUnit.SERVING
        }
        val storedQuantity = if (portion) current.grams else current.quantity
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    when {
                        code == null -> Unit
                        choice.remoteId != null -> remote?.rememberBarcode(code, choice)
                        choice.foodId != null -> diary.linkBarcode(code, choice.foodId, choice.name)
                        else -> error("Custom foods cannot be linked to a barcode")
                    }
                    diary.log(
                        choice = chosen,
                        date = date,
                        meal = meal,
                        quantity = storedQuantity,
                        unit = storedUnit,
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

    /** Drop the preview; called when the add flow is left without saving. */
    fun discardDraft() {
        _state.update { it.copy(selected = null, grams = 0.0) }
    }

    /** Leaving or cancelling the add flow discards the draft; nothing was ever committed. */
    override fun onCleared() {
        discardDraft()
        super.onCleared()
    }

    private data class BarcodeLookup(val choice: FoodChoice?, val failure: RemoteFailure?)
}

class AddScreen(
    sealedActivity: SealedLightActivity,
    private val date: String,
    private val meal: String?,
    private val history: PanelHistory,
    /** The library variant: search first, then the meal, then the amount. */
    private val library: Boolean = false,
) : LightScreen<Long, AddViewModel>(sealedActivity) {

    private val database = Databases.user(lightContext)
    private val diary = DiaryRepository(database)
    private val foods = FoodRepository(
        Databases.foods(lightContext).foodDao(),
        database.customFoodDao(),
    )
    private val remoteSearch: RemoteFoodSearch? = FatSecretConfig(
        clientId = BuildConfig.FATSECRET_CLIENT_ID,
        clientSecret = BuildConfig.FATSECRET_CLIENT_SECRET,
        proxyUrl = BuildConfig.LIGHTFARE_API_URL,
        direct = BuildConfig.FATSECRET_DIRECT,
    ).takeIf { it.configured }?.let { config ->
        RemoteFoodSearch(
            bundled = foods,
            cache = RemoteFoodCache(database.remoteFoodDao(), database.remoteBarcodeDao()),
            client = FatSecretClient(config),
            // One source of truth: the stored setting, read at the moment of the call.
            enabled = { diary.settings().fatSecretEnabled },
        )
    }

    override val viewModelClass: Class<AddViewModel>
        get() = AddViewModel::class.java

    override fun createViewModel(): AddViewModel =
        AddViewModel(diary, foods, remoteSearch, date, meal, library)

    /** Opens the shared picker and routes the chosen index back to the owning set's value. */
    private fun <T> pick(title: String, set: ChoiceSet<T>, apply: (T) -> Unit) {
        navigateTo({ PickerScreen(it, title, set.labels, set.selectedIndex) }) { index ->
            set.values.getOrNull(index)?.let(apply)
        }
    }

    @Composable
    override fun Content() {
        val state by viewModel.state.collectAsState()
        val targetMeal = state.meal
        val searchEditor: (String, String, (LightTextEditResult) -> Unit) -> Unit =
            { _, text, onResult ->
                editText(
                    title = "Search",
                    text = text,
                    singleLine = true,
                    submitLabel = "SEARCH",
                    onResult = onResult,
                )
            }
        val openBarcode = {
            navigateTo({ BarcodeScreen(it) }) { code -> viewModel.onBarcode(code) }
        }
        // Copying lives on the add screen, under the search field; it needs a meal to copy into.
        val copyFrom = state.previousDate
            ?.takeIf { targetMeal != null && DiaryAccordion.copyOffered(state.previousItems) }
        val copyLabel = copyFrom?.let {
            "${DayKey.shortLabel(it)} · ${state.previousItems} ITEMS"
        }
        val openCopy: (() -> Unit)? = copyFrom?.let { fromDate ->
            {
                navigateTo(
                    { CopyScreen(it, date, fromDate, history.push(Panel.COPY), targetMeal) },
                ) { viewModel.refreshCopy() }
            }
        }

        val selected = state.selected
        val panel = if (library) Panel.LIBRARY else Panel.ADD

        LightTheme(colors = LightThemeColors.Dark) {
            PanelScaffold(
                onAdd = if (carriesQuickAdd(panel)) { { quickAdd(history) } } else null,
                actions = {
                    // The bar carries this step's action only; leaving the flow is the top bar's job.
                    if (selected != null && targetMeal != null) {
                        LightBottomBar(
                            items = listOf(
                                LightBarButton.Text(
                                    text = if (state.linkingBarcode != null) "LINK & ADD" else "SAVE",
                                    onClick = viewModel::save,
                                ),
                            ),
                        )
                    }
                },
            ) {
                PanelTopBar(
                    title = when {
                        library -> "LIBRARY"
                        targetMeal != null -> "ADD · ${Meals.label(targetMeal).uppercase()}"
                        else -> "ADD TO"
                    },
                    onBack = {
                        viewModel.discardDraft()
                        goBack()
                    },
                    onMenu = { openPanel(Panel.MENU, panel, history) },
                )

                when {
                    // The library starts on the search surface, with the meal still to choose.
                    library && selected == null -> SearchPanel(
                        state = state,
                        modifier = Modifier.weight(1f),
                        onSearch = viewModel::search,
                        onSelect = viewModel::select,
                        editText = searchEditor,
                        onBarcode = openBarcode,
                        reservesQuickAdd = carriesQuickAdd(panel),
                    )

                    // A chosen food asks for its meal before the amount.
                    library && targetMeal == null -> MealPickerPanel(
                        state = state,
                        modifier = Modifier.weight(1f),
                        onMeal = viewModel::selectMeal,
                        onWeight = {},
                        reservesQuickAdd = carriesQuickAdd(panel),
                        showWeight = false,
                    )

                    !library && targetMeal == null -> MealPickerPanel(
                        state = state,
                        modifier = Modifier.weight(1f),
                        onMeal = viewModel::selectMeal,
                        onWeight = {
                            navigateTo(
                                { WeightEntryScreen(it, DayKey.today(), history.push(Panel.WEIGHT)) },
                            ) { viewModel.refreshWeight() }
                        },
                        reservesQuickAdd = carriesQuickAdd(panel),
                        showHeading = false,
                    )

                    selected == null -> SearchPanel(
                        state = state,
                        modifier = Modifier.weight(1f),
                        onSearch = viewModel::search,
                        onSelect = viewModel::select,
                        editText = searchEditor,
                        onBarcode = openBarcode,
                        copyLabel = copyLabel,
                        onCopy = openCopy,
                        reservesQuickAdd = carriesQuickAdd(panel),
                    )

                    else -> ServingPanel(
                        state = state,
                        choice = selected,
                        modifier = Modifier.weight(1f),
                        onQuantity = viewModel::changeQuantity,
                        onEditAmount = {
                            editAmount(
                                title = "AMOUNT",
                                current = viewModel.state.value.quantity,
                                onAccepted = viewModel::setQuantity,
                                onRefused = viewModel::reportError,
                            )
                        },
                        onChooseUnit = {
                            val set = Choices.entryUnits(
                                state.servingOf(selected).grams,
                                state.portions,
                            )
                            pick(
                                "UNIT",
                                ChoiceSet(set.values, set.labels, set.values.indexOf(state.unit)),
                            ) { viewModel.chooseUnit(it) }
                        },
                        onChooseServing = {
                            val labels = selected.servings.map { it.label.uppercase(Locale.US) }
                            navigateTo(
                                {
                                    PickerScreen(
                                        it,
                                        "SERVING",
                                        labels,
                                        state.servingIndex,
                                    )
                                },
                            ) { index -> viewModel.chooseServing(index) }
                        },
                        reservesQuickAdd = carriesQuickAdd(panel),
                    )
                }
            }

            // The library opens with the search field focused: one edit, then no repeat when
            // the scanner or the meal step returns to this panel.
            LaunchedEffect(Unit) {
                if (library && viewModel.state.value.focusOnOpen) {
                    viewModel.consumeFocusOnOpen()
                    searchEditor("Search", viewModel.state.value.query) { result ->
                        if (result is LightTextEditResult.Submitted) viewModel.search(result.text)
                    }
                }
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
    onWeight: () -> Unit,
    /** The library draws the plus; the plain add flow does not, so it reserves nothing. */
    reservesQuickAdd: Boolean = false,
    /** Quick add carries today's weigh-in; the library's meal step only chooses a meal. */
    showWeight: Boolean = true,
    /**
     * Quick add's top bar already reads `ADD TO`, so the body must not draw the same title again.
     * The library's meal step keeps it: its top bar is `LIBRARY`, so `ADD TO` names the step.
     */
    showHeading: Boolean = true,
) {
    val rows = if (showWeight) QuickAdd.rows else Meals.ALL.map { QuickAddRow.Meal(it) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
    ) {
        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))
        if (showHeading) {
            Kicker("ADD TO")
            Spacer(modifier = Modifier.height(0.25f.gridUnitsAsDp()))
        }
        rows.forEach { row ->
            when (row) {
                is QuickAddRow.Meal -> MealRow(
                    meal = row.meal,
                    suggested = row.meal == state.suggestedMeal,
                    glyph = row.glyph,
                    onClick = { onMeal(row.meal) },
                )

                QuickAddRow.Weight -> WeightRow(
                    glyph = row.glyph,
                    todayKg = state.todayWeightKg,
                    system = state.unitSystem,
                    onClick = onWeight,
                )
            }
            Hairline()
        }
        if (reservesQuickAdd) {
            Spacer(modifier = Modifier.height(QUICK_ADD_RESERVE_UNITS.gridUnitsAsDp()))
        }
    }
}

/**
 * One quick-add row: the glyph in the control box, then the label on the group's single left
 * edge and an optional trailing value. The mark never indents the label differently per row.
 */
@Composable
private fun QuickAddActionRow(
    glyph: Glyph,
    label: String,
    lighten: Boolean = false,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
    /** Quick add grows its own rows; the barcode and every other surface keep today's geometry. */
    minHeightUnits: Float = 2f,
    glyphUnits: Float = CONTROL_GLYPH_UNITS,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .lightClickable(onClick = onClick)
            .heightIn(min = minHeightUnits.gridUnitsAsDp())
            .padding(vertical = 0.75f.gridUnitsAsDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(glyph, sizeUnits = glyphUnits)
        Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
        RoleText(
            text = label,
            role = Role.ITEM,
            lighten = lighten,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

@Composable
private fun MealRow(
    meal: String,
    suggested: Boolean,
    glyph: Glyph,
    onClick: () -> Unit,
) {
    QuickAddActionRow(
        glyph = glyph,
        label = Meals.label(meal).uppercase(Locale.US),
        lighten = !suggested,
        onClick = onClick,
        minHeightUnits = 3f,
        glyphUnits = 2f,
    )
}

@Composable
private fun WeightRow(
    glyph: Glyph,
    todayKg: Double?,
    system: Units.UnitSystem,
    onClick: () -> Unit,
) {
    QuickAddActionRow(
        glyph = glyph,
        label = "WEIGHT",
        onClick = onClick,
        minHeightUnits = 3f,
        glyphUnits = 2f,
        trailing = {
            RoleText(
                text = todayKg
                    ?.let { Units.formatWeight(it, system).uppercase(Locale.US) }
                    ?: "LOG TODAY",
                role = Role.BODY,
                lighten = todayKg == null,
                figures = true,
            )
        },
    )
}

@Composable
private fun SearchPanel(
    state: AddState,
    modifier: Modifier,
    onSearch: (String) -> Unit,
    onSelect: (FoodChoice) -> Unit,
    editText: (String, String, (LightTextEditResult) -> Unit) -> Unit,
    /** The library carries the scanner as a row of its own; quick add uses its action bar. */
    onBarcode: (() -> Unit)? = null,
    /** The copy row is offered only when the previous day has entries for the chosen meal. */
    copyLabel: String? = null,
    onCopy: (() -> Unit)? = null,
    /** The library draws the plus; the plain add flow does not, so it reserves nothing. */
    reservesQuickAdd: Boolean = false,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
    ) {
        state.linkingBarcode?.let { code ->
            RoleText(
                text = "CODE $code NOT LINKED · SEARCH A FOOD TO LINK",
                role = Role.BODY,
                lighten = true,
                figures = true,
                modifier = Modifier.padding(vertical = 0.5f.gridUnitsAsDp()),
            )
        }
        // The field is the panel's whole width: gutter to gutter, with no glyph taking its edge.
        LightTextField(
            label = "SEARCH",
            value = state.query,
            placeholder = "type a food name",
            underlineStyleOverrides = LightTextFieldUnderlineStyle(widthFraction = 1f),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                editText("Search", state.query) { result ->
                    if (result is LightTextEditResult.Submitted) onSearch(result.text)
                }
            },
        )

        // The field owns the full width, so the only rows below it are the copy message and,
        // while the query is empty, the scanner. A typed query starts its results here.
        val copyAction = onCopy.takeIf { copyLabel != null }
        val chrome = SearchChrome.rows(
            query = state.query,
            copyAvailable = copyAction != null,
            scannerAvailable = onBarcode != null,
        )

        if (SearchChrome.COPY_YESTERDAY in chrome && copyLabel != null && copyAction != null) {
            Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
            QuickAddActionRow(
                glyph = Glyph.WEEK,
                label = "COPY FROM YESTERDAY",
                onClick = copyAction,
                trailing = {
                    RoleText(
                        text = copyLabel,
                        role = Role.BODY,
                        lighten = true,
                        figures = true,
                    )
                },
            )
            Hairline()
        }

        if (SearchChrome.BARCODE in chrome) {
            onBarcode?.let { scan ->
                // The scanner sits on its own row, clear of the field's rule.
                Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
                QuickAddActionRow(
                    glyph = Glyph.BARCODE,
                    label = "BARCODE",
                    onClick = scan,
                )
                Hairline()
            }
        }

        state.error?.let { error ->
            RoleText(
                text = error.uppercase(),
                role = Role.BODY,
                lighten = true,
                modifier = Modifier.padding(top = 0.5f.gridUnitsAsDp()),
            )
        }

        state.remoteNotice?.let { notice ->
            RoleText(
                text = notice,
                role = Role.BODY,
                lighten = true,
                modifier = Modifier.padding(top = 0.5f.gridUnitsAsDp()),
            )
        }

        when {
            state.searching -> Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                RoleText("SEARCHING", role = Role.BODY, lighten = true)
            }

            state.query.isEmpty() -> Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                RoleText(
                    text = if (state.linkingBarcode != null) {
                        "SEARCH FOR THE FOOD THIS CODE BELONGS TO"
                    } else if (state.remoteConfigured) {
                        "SEARCH FAT SECRET AND THE BUNDLED DATABASE"
                    } else {
                        "SEARCH THE BUNDLED FOOD DATABASE"
                    },
                    role = Role.BODY,
                    lighten = true,
                    align = TextAlign.Center,
                )
            }

            state.results.isEmpty() -> Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                RoleText("NO MATCHES", role = Role.BODY, lighten = true)
            }

            else -> FareScroll(
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                state.results.forEach { choice ->
                    SearchRow(choice = choice, onClick = { onSelect(choice) })
                    Hairline()
                }
            }
        }

        if (state.results.any { it.remoteId != null }) {
            RoleText(
                text = FoodSource.FAT_SECRET_CREDIT,
                role = Role.CAPTION,
                lighten = true,
                modifier = Modifier.padding(top = 0.5f.gridUnitsAsDp()),
            )
        }
        if (reservesQuickAdd) {
            Spacer(modifier = Modifier.height(QUICK_ADD_RESERVE_UNITS.gridUnitsAsDp()))
        }
    }
}

/**
 * A result row's second line: source, then the brand or browse category, then the serving.
 * A generic Fat Secret or custom food has no brand or category, so that segment is dropped
 * rather than repeating the provider's name.
 */
internal fun rowDetail(choice: FoodChoice): String =
    listOf(choice.source, choice.category.trim(), "${Format.grams(choice.servingGrams)} G")
        .filter { it.isNotEmpty() }
        .joinToString(" · ")
        .uppercase()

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
            RoleText(choice.name, role = Role.ITEM, maxLines = 2)
            RoleText(
                text = rowDetail(choice),
                role = Role.CAPTION,
                lighten = true,
                figures = true,
                maxLines = 1,
            )
        }
        RoleText(
            text = choice.per100g.energyKcal?.let { "${Format.integer(it)} KCAL" } ?: "UNKNOWN",
            role = Role.ITEM,
            figures = true,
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
    onEditAmount: () -> Unit,
    onChooseUnit: () -> Unit,
    onChooseServing: () -> Unit,
    /** The library draws the plus; the plain add flow does not, so it reserves nothing. */
    reservesQuickAdd: Boolean = false,
) {
    val serving = state.servingOf(choice)
    val amounts = choice.per100g.forGrams(state.grams)
    FareScroll(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
    ) {
        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))
        RoleText(choice.name, role = Role.TITLE, maxLines = 3)
        Kicker(
            listOf(
                choice.category,
                choice.per100g.energyKcal
                    ?.let { "${Format.integer(it)} KCAL / 100 G" } ?: "UNKNOWN KCAL / 100 G",
            ).filter { it.isNotBlank() }.joinToString(" · ").uppercase(),
            figures = true,
        )
        state.knownBarcode?.let { code ->
            RoleText(
                text = "BARCODE $code · LINKED",
                role = Role.CAPTION,
                lighten = true,
                figures = true,
                modifier = Modifier.padding(top = 0.25f.gridUnitsAsDp()),
            )
        }
        state.linkingBarcode?.let { code ->
            RoleText(
                text = "BARCODE $code · LINK TO THIS FOOD ON SAVE",
                role = Role.CAPTION,
                figures = true,
                modifier = Modifier.padding(top = 0.25f.gridUnitsAsDp()),
            )
        }
        Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))
        Hairline()

        RoleText(
            text = "AMOUNT",
            role = Role.KICKER,
            modifier = Modifier.padding(top = 0.75f.gridUnitsAsDp()),
        )
        AmountBand(
            value = Format.quantity(state.quantity),
            onMinus = { onQuantity(-state.unit.step) },
            onPlus = { onQuantity(state.unit.step) },
            onEdit = onEditAmount,
            modifier = Modifier.padding(vertical = 0.75f.gridUnitsAsDp()),
        )

        Hairline()

        if (choice.servings.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 0.75f.gridUnitsAsDp()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoleText(
                    text = "SERVING",
                    role = Role.BODY,
                    lighten = true,
                    modifier = Modifier.weight(1f),
                )
                RoleText(
                    text = serving.label.uppercase(Locale.US),
                    role = Role.BODY,
                    figures = true,
                    modifier = Modifier.lightClickable(onClick = onChooseServing),
                )
            }

            Hairline()
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 0.75f.gridUnitsAsDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoleText("UNIT", role = Role.BODY, lighten = true, modifier = Modifier.weight(1f))
            RoleText(
                text = Choices.entryLabel(state.unit),
                role = Role.BODY,
                modifier = Modifier.lightClickable(onClick = onChooseUnit),
            )
        }

        Hairline()
        Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))

        RoleText(
            text = "${Format.grams(state.grams)} G · ${state.kcal?.let { Format.integer(it) } ?: "UNKNOWN"} KCAL",
            role = Role.BODY,
            figures = true,
        )
        RoleText(
            text = "P ${Format.grams(amounts.proteinG)} G · C ${Format.grams(amounts.carbohydrateG)} G · F ${Format.grams(amounts.fatG)} G",
            role = Role.BODY,
            lighten = true,
            figures = true,
        )
        if (state.unit == EntryUnit.Serving) {
            RoleText(
                text = "1 SERVING = ${Format.grams(serving.grams)} G (${serving.label})",
                role = Role.CAPTION,
                lighten = true,
                figures = true,
                modifier = Modifier.padding(top = 0.5f.gridUnitsAsDp()),
            )
        }
        if (choice.remoteId != null) {
            RoleText(
                text = FoodSource.FAT_SECRET_CREDIT,
                role = Role.CAPTION,
                lighten = true,
                modifier = Modifier.padding(top = 0.5f.gridUnitsAsDp()),
            )
        }
        state.error?.let {
            RoleText(
                text = it.uppercase(),
                role = Role.BODY,
                lighten = true,
                modifier = Modifier.padding(top = 0.5f.gridUnitsAsDp()),
            )
        }
        if (reservesQuickAdd) {
            Spacer(modifier = Modifier.height(QUICK_ADD_RESERVE_UNITS.gridUnitsAsDp()))
        }
    }
}
