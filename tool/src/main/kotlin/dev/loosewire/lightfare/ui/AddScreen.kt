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
import dev.loosewire.lightfare.domain.EntryDetail
import dev.loosewire.lightfare.domain.EntryUnit
import dev.loosewire.lightfare.domain.FoodPortion
import dev.loosewire.lightfare.domain.FoodRoute
import dev.loosewire.lightfare.domain.FoodSource
import dev.loosewire.lightfare.domain.foodChrome
import dev.loosewire.lightfare.domain.QuantityDraft
import dev.loosewire.lightfare.domain.RemoteFailure
import dev.loosewire.lightfare.domain.SearchChrome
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
    /** The amount, unit, offered units, canonical grams and notice, all in one draft. */
    val draft: QuantityDraft = QuantityDraft(),
    val linkingBarcode: String? = null,
    val knownBarcode: String? = null,
    val remoteConfigured: Boolean = false,
    val remoteNotice: String? = null,
    val savedId: Long? = null,
    /** The viewed day's weigh-in, when one exists; the quick-add row reads it in the unit in force. */
    val dayWeightKg: Double? = null,
    val unitSystem: Units.UnitSystem = Units.UnitSystem.METRIC,
    /** The library opens with the search field focused; consuming it stops a second focus. */
    val focusOnOpen: Boolean = false,
    /** The day a copy would read from, and how many entries that day has for this meal. */
    val previousDate: String? = null,
    val previousItems: Int = 0,
)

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
        // The library has no weigh-in row; quick add still opens with the viewed day's value.
        if (!library) refreshWeight()
        refreshCopy()
    }

    fun consumeFocusOnOpen() {
        _state.update { it.copy(focusOnOpen = false) }
    }

    /** The quick-add WEIGHT row: the viewed day's logged value, never a zero for a missing day. */
    fun refreshWeight() {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val settings = diary.settings()
                    diary.weightKg(date) to settings.unitSystem()
                }
            }
            loaded.onSuccess { (kilograms, system) ->
                _state.update { it.copy(dayWeightKg = kilograms, unitSystem = system) }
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
                        remoteNotice = (error.message ?: "SEARCH FAILED").uppercase(Locale.US),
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
        _state.update { it.copy(searching = true, remoteNotice = null) }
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
                    it.copy(
                        searching = false,
                        remoteNotice = (error.message ?: "COULD NOT LOAD THE FOOD").uppercase(Locale.US),
                    )
                }
            }
        }
    }

    private fun applySelection(choice: FoodChoice) {
        viewModelScope.launch {
            // Portions live with the food, so they are read once here, not on every recomposition.
            // A bundled food's named servings join its USDA measures so none disappears from the
            // unit picker now that the separate SERVING row is gone.
            val portions = withContext(Dispatchers.IO) {
                runCatching {
                    val stored = if (choice.foodId != null) {
                        foods.portions(choice.foodId)
                    } else {
                        emptyList()
                    }
                    (stored + choice.servings.map { FoodPortion(label = it.label, grams = it.grams) })
                        .distinctBy { it.label to it.grams }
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
                    draft = QuantityDraft.of(
                        grams = serving.grams,
                        unit = unit,
                        units = units,
                        servingGrams = serving.grams,
                    ),
                    remoteNotice = null,
                )
            }
        }
    }

    fun stepQuantity(delta: Double) {
        _state.update { it.copy(draft = it.draft.changeQuantity(delta)) }
    }

    fun typeQuantity(value: Double) {
        _state.update { it.copy(draft = it.draft.setQuantity(value)) }
    }

    fun chooseUnit(unit: EntryUnit) {
        _state.update { it.copy(draft = it.draft.chooseUnit(unit)) }
    }

    fun reportError(message: String) {
        _state.update { it.copy(draft = it.draft.refuse(message)) }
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
                        )
                    }
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        remoteNotice = (error.message ?: "COULD NOT READ THE BARCODE").uppercase(Locale.US),
                    )
                }
            }
        }
    }

    fun save() {
        val current = _state.value
        val choice = current.selected ?: return
        val meal = current.meal ?: return
        val draft = current.draft
        val serving = choice.servings.firstOrNull()
            ?: FoodServing(choice.servingLabel, choice.servingGrams)
        val chosen = choice.copy(
            servingGrams = draft.servingGrams,
            servingLabel = serving.label,
        )
        val code = current.linkingBarcode
        // Storage stays canonical grams: a chosen household portion logs as its gram weight.
        val portion = draft.unit is EntryUnit.Portion
        val storedUnit = when {
            portion || draft.unit == EntryUnit.Gram -> Units.ServingUnit.GRAM
            draft.unit == EntryUnit.Ounce -> Units.ServingUnit.OUNCE
            else -> Units.ServingUnit.SERVING
        }
        val storedQuantity = if (portion) draft.grams else draft.quantity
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
                        gramsOverride = draft.grams,
                    )
                }
            }
            result.onSuccess { id -> _state.update { it.copy(savedId = id) } }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            draft = it.draft.refuse(error.message ?: "COULD NOT SAVE THE ENTRY"),
                        )
                    }
                }
        }
    }

    /** Drop the preview; called when the add flow is left without saving. */
    fun discardDraft() {
        _state.update { it.copy(selected = null, draft = QuantityDraft()) }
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
        val today = DayKey.today()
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
        val chrome = foodChrome(FoodRoute.ADD)

        LightTheme(colors = LightThemeColors.Dark) {
            PanelScaffold(
                onAdd = if (carriesQuickAdd(panel)) { { quickAdd(history) } } else null,
                actions = {
                    // The bar carries this step's action only; leaving the flow is the top bar's job.
                    if (selected != null && targetMeal != null) {
                        FoodFooterBar(
                            footer = chrome.footer,
                            confirmingDelete = false,
                            addLabel = if (state.linkingBarcode != null) "LINK & ADD" else "SAVE",
                            onAdd = viewModel::save,
                            onArmDelete = {},
                            onDelete = {},
                            onSave = {},
                        )
                    }
                },
            ) {
                PanelTopBar(
                    title = if (library) "LIBRARY" else AddChrome.title(date, today, targetMeal),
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
                        date = date,
                        today = today,
                        modifier = Modifier.weight(1f),
                        onMeal = viewModel::selectMeal,
                        onWeight = {},
                        reservesQuickAdd = carriesQuickAdd(panel),
                        showWeight = false,
                    )

                    !library && targetMeal == null -> MealPickerPanel(
                        state = state,
                        date = date,
                        today = today,
                        modifier = Modifier.weight(1f),
                        onMeal = viewModel::selectMeal,
                        onWeight = {
                            navigateTo(
                                { WeightEntryScreen(it, date, history.push(Panel.WEIGHT)) },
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

                    else -> FoodPanel(
                        content = FoodContent(
                            name = selected.name,
                            meal = targetMeal,
                            date = date,
                            category = selected.category.takeIf { it.isNotBlank() },
                            per100g = selected.per100g,
                            source = selected.source,
                            servingGrams = state.draft.servingGrams,
                            barcodeNote = state.knownBarcode?.let { "BARCODE $it · LINKED" }
                                ?: state.linkingBarcode?.let {
                                    "BARCODE $it · LINK TO THIS FOOD ON SAVE"
                                },
                        ),
                        draft = state.draft,
                        chrome = chrome,
                        modifier = Modifier.weight(1f),
                        reservesQuickAdd = carriesQuickAdd(panel),
                        onStep = viewModel::stepQuantity,
                        onEditAmount = {
                            editAmount(
                                title = "AMOUNT",
                                current = viewModel.state.value.draft.quantity,
                                onAccepted = viewModel::typeQuantity,
                                onRefused = viewModel::reportError,
                            )
                        },
                        onChooseUnit = {
                            val units = state.draft.units
                            pick(
                                "UNIT",
                                ChoiceSet(units, units.map(Choices::entryLabel), units.indexOf(state.draft.unit)),
                            ) { viewModel.chooseUnit(it) }
                        },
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
    date: String,
    today: String,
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
                    dayKg = state.dayWeightKg,
                    system = state.unitSystem,
                    date = date,
                    today = today,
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
    dayKg: Double?,
    system: Units.UnitSystem,
    date: String,
    today: String,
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
                text = AddChrome.weightTrailing(dayKg, system, date, today),
                role = Role.BODY,
                lighten = dayKg == null,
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

