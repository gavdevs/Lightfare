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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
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
import dev.loosewire.lightfare.data.unitSystem
import dev.loosewire.lightfare.domain.DayKey
import dev.loosewire.lightfare.domain.Units
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DiaryState(
    val history: PanelHistory,
    val date: String,
    val today: String,
    val entries: List<EntryEntity> = emptyList(),
    val skipped: Set<String> = emptySet(),
    val openMeals: Set<String> = emptySet(),
    val chooserMeal: String? = null,
    val previousDate: String? = null,
    val previousMealItems: Map<String, Int> = emptyMap(),
    val unitSystem: Units.UnitSystem = Units.UnitSystem.METRIC,
    val loaded: Boolean = false,
    val error: String? = null,
)

private data class LoadedDay(
    val today: String,
    val date: String,
    val entries: List<EntryEntity>,
    val skipped: Set<String>,
    val previousDate: String,
    val previousMealItems: Map<String, Int>,
    val unitSystem: Units.UnitSystem,
)

class DiaryViewModel(
    private val repository: DiaryRepository,
    initialDate: String,
    history: PanelHistory,
) : LightViewModel<Unit>() {
    private val _state = MutableStateFlow(
        DiaryState(history = history, date = initialDate, today = DayKey.today()),
    )
    val state: StateFlow<DiaryState> = _state.asStateFlow()
    private var generation = 0

    init {
        refresh()
    }

    override fun onScreenShow(screen: SimpleLightScreen<Unit>) {
        refresh()
    }

    fun show(date: String) {
        if (date > _state.value.today) return
        _state.update {
            it.copy(
                date = date,
                loaded = false,
                // Open meals and the chooser belong to the day they were opened on; carrying
                // them to another date would expand a meal the user never chose there.
                openMeals = if (it.date == date) it.openMeals else emptySet(),
                chooserMeal = null,
            )
        }
        refresh()
    }

    fun shift(days: Long) {
        show(DayKey.shift(_state.value.date, days))
    }

    fun showToday() {
        show(_state.value.today)
    }

    /** Routes a row hit: a toggle flips the accordion, the plus opens that row's chooser. */
    fun rowHit(hit: MealRowHit) {
        val response = DiaryAccordion.hit(_state.value.openMeals, hit)
        _state.update {
            it.copy(openMeals = response.openMeals, chooserMeal = response.actionMeal)
        }
    }

    fun closeChooser() {
        _state.update { it.copy(chooserMeal = null) }
    }

    /** Skipping is a label on the meal; entries and day totals are never touched. */
    fun toggleSkip(meal: String) {
        val current = _state.value
        val date = current.date
        val skipping = meal !in current.skipped
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    if (skipping) repository.skipMeal(date, meal) else repository.unskipMeal(date, meal)
                }
            }
            refresh()
        }
    }

    fun refresh() {
        val request = ++generation
        val requested = _state.value.date
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val today = repository.today()
                    val target = if (requested > today) today else requested
                    val previousDate = DayKey.shift(target, -1)
                    LoadedDay(
                        today = today,
                        date = target,
                        entries = repository.entries(target),
                        skipped = repository.skippedMeals(target),
                        previousDate = previousDate,
                        // The chooser only exists on the day that accepts new food.
                        previousMealItems = if (target == today) {
                            repository.entries(previousDate).groupingBy { it.meal }.eachCount()
                        } else {
                            emptyMap()
                        },
                        unitSystem = repository.settings().unitSystem(),
                    )
                }
            }
            // A newer day selection owns the panel; an older read must not overwrite it.
            if (request != generation) return@launch
            result.onSuccess { loaded ->
                _state.update {
                    it.copy(
                        date = loaded.date,
                        today = loaded.today,
                        entries = loaded.entries,
                        skipped = loaded.skipped,
                        previousDate = loaded.previousDate,
                        previousMealItems = loaded.previousMealItems,
                        unitSystem = loaded.unitSystem,
                        loaded = true,
                        error = null,
                    )
                }
            }.onFailure { error ->
                _state.update { it.copy(loaded = true, error = error.message ?: "Could not read the day") }
            }
        }
    }
}

class DiaryScreen(
    sealedActivity: SealedLightActivity,
    private val initialDate: String = DayKey.today(),
    private val history: PanelHistory,
) : LightScreen<Unit, DiaryViewModel>(sealedActivity) {

    private val repository = DiaryRepository(Databases.user(lightContext))

    override val viewModelClass: Class<DiaryViewModel>
        get() = DiaryViewModel::class.java

    override fun createViewModel(): DiaryViewModel =
        DiaryViewModel(repository, initialDate, history)

    @Composable
    override fun Content() {
        val state by viewModel.state.collectAsState()

        LightTheme(colors = LightThemeColors.Dark) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                DayNav(
                    state = state,
                    onPrevious = { viewModel.shift(-1) },
                    onNext = { viewModel.shift(1) },
                    onToday = viewModel::showToday,
                )
                Hairline()

                if (!state.loaded) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        LightText("READING THE DAY", variant = LightTextVariant.Detail, lighten = true)
                    }
                } else {
                    LightScrollView(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
                        scrollBarPosition = LightScrollBarPosition.None,
                    ) {
                        Meals.ALL.forEach { meal ->
                            MealSection(
                                meal = meal,
                                entries = state.entries.filter { it.meal == meal },
                                unitSystem = state.unitSystem,
                                open = meal in state.openMeals,
                                editable = DiaryAccordion.addAllowed(state.date, state.today),
                                skipped = meal in state.skipped,
                                chooserOpen = state.chooserMeal == meal,
                                previousDate = state.previousDate,
                                previousItems = state.previousMealItems[meal] ?: 0,
                                onToggle = { viewModel.rowHit(MealRowHit.Toggle(meal)) },
                                onAction = { viewModel.rowHit(MealRowHit.Action(meal)) },
                                onChooserAdd = {
                                    viewModel.closeChooser()
                                    navigateTo(
                                        {
                                            AddScreen(
                                                it,
                                                state.date,
                                                meal,
                                                state.history.push(Panel.ADD),
                                            )
                                        },
                                    ) {
                                        viewModel.refresh()
                                    }
                                },
                                onChooserCopy = {
                                    viewModel.closeChooser()
                                    navigateTo(
                                        {
                                            CopyScreen(
                                                it,
                                                state.date,
                                                state.previousDate,
                                                state.history.push(Panel.COPY),
                                                meal,
                                            )
                                        },
                                    ) { count ->
                                        if (count > 0) viewModel.refresh()
                                    }
                                },
                                onChooserCancel = viewModel::closeChooser,
                                onEntry = { entryId ->
                                    navigateTo(
                                        {
                                            EntryEditScreen(
                                                it,
                                                entryId,
                                                state.history.push(Panel.ENTRY_EDIT),
                                            )
                                        },
                                    )
                                },
                                onSkip = { viewModel.toggleSkip(meal) },
                            )
                        }
                        state.error?.let {
                            LightText(
                                text = it.uppercase(),
                                variant = LightTextVariant.Detail,
                                lighten = true,
                                modifier = Modifier.padding(top = 1f.gridUnitsAsDp()),
                            )
                        }
                        Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
                    }
                }

                Footer(
                    panel = Panel.DIARY,
                    history = state.history,
                    // Back pops exactly one panel: the food detail returns to this diary.
                    onBack = { goBack() },
                    onAdd = if (DiaryAccordion.addAllowed(state.date, state.today)) {
                        {
                            navigateTo(
                                { AddScreen(it, state.date, null, state.history.push(Panel.ADD)) },
                            ) {
                                viewModel.refresh()
                            }
                        }
                    } else {
                        null
                    },
                    onFast = {
                        navigateTo(
                            { FastScreen(it, state.history.push(Panel.FAST)) },
                        ) { viewModel.refresh() }
                    },
                )
            }
        }
    }
}

@Composable
private fun DayNav(
    state: DiaryState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LightText(
            text = "‹",
            variant = LightTextVariant.Heading,
            modifier = Modifier
                .lightClickable(onClick = onPrevious)
                .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .lightClickable(onClick = onToday),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Kicker(
                DiaryAccordion.kicker(
                    dayKicker = DayKey.kicker(state.date, state.today),
                    showingToday = state.date == state.today,
                    currentMeal = Meals.forClock(),
                ),
                modifier = Modifier.padding(vertical = 0.5f.gridUnitsAsDp()),
            )
        }
        LightText(
            text = "›",
            variant = LightTextVariant.Heading,
            modifier = Modifier
                .lightClickable(onClick = onNext)
                .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
        )
    }
}

/**
 * A collapsed meal row and, when open, its entries inline. The left area toggles; the trailing
 * plus is its own target, so adding food never opens or closes the accordion.
 */
@Composable
private fun MealSection(
    meal: String,
    entries: List<EntryEntity>,
    unitSystem: Units.UnitSystem,
    open: Boolean,
    editable: Boolean,
    skipped: Boolean,
    chooserOpen: Boolean,
    previousDate: String?,
    previousItems: Int,
    onToggle: () -> Unit,
    onAction: () -> Unit,
    onChooserAdd: () -> Unit,
    onChooserCopy: () -> Unit,
    onChooserCancel: () -> Unit,
    onEntry: (Long) -> Unit,
    onSkip: () -> Unit,
) {
    val kcal = entries.sumOf { it.energyKcal ?: 0.0 }
    Column(modifier = Modifier.fillMaxWidth()) {
        // Two grid units above every meal row; with the rule below, meals stay far apart.
        Spacer(modifier = Modifier.height(2f.gridUnitsAsDp()))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 0.5f.gridUnitsAsDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .lightClickable(onClick = onToggle),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlyphIcon(mealGlyph(meal))
                Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
                LightText(
                    text = Meals.label(meal).uppercase(),
                    variant = LightTextVariant.Fine,
                    modifier = Modifier.weight(1f),
                )
                LightText(
                    text = "${entries.size} · ${Format.integer(kcal)} KCAL",
                    variant = LightTextVariant.Detail,
                    lighten = true,
                )
            }
            if (editable) {
                LightText(
                    text = "+",
                    variant = LightTextVariant.Heading,
                    modifier = Modifier
                        .lightClickable(onClick = onAction)
                        .padding(
                            start = 1f.gridUnitsAsDp(),
                            end = 0.5f.gridUnitsAsDp(),
                            top = 0.25f.gridUnitsAsDp(),
                            bottom = 0.25f.gridUnitsAsDp(),
                        ),
                )
            }
            // The disclosure sits at the very end and toggles like the row itself; the plus
            // above it is a separate target that always opens the add flow.
            Box(
                modifier = Modifier
                    .lightClickable(onClick = onToggle)
                    .padding(
                        start = 0.5f.gridUnitsAsDp(),
                        top = 0.25f.gridUnitsAsDp(),
                        bottom = 0.25f.gridUnitsAsDp(),
                    )
                    .semantics {
                        contentDescription = DiaryAccordion.disclosureLabel(meal, open)
                    },
            ) {
                ChevronGlyph(pointingUp = open)
            }
        }

        if (chooserOpen) {
            Hairline()
            MealChoice(label = "ADD FOOD", onClick = onChooserAdd)
            MealChoice(
                label = "COPY FROM YESTERDAY",
                detail = previousDate?.let { "${DayKey.shortLabel(it)} · $previousItems ITEMS" },
                enabled = DiaryAccordion.copyOffered(previousItems),
                onClick = onChooserCopy,
            )
            MealChoice(label = "CANCEL", onClick = onChooserCancel)
        }

        if (open) {
            Hairline()
            DiaryAccordion.emptyLabel(entries.size, skipped)?.let { label ->
                LightText(
                    text = label,
                    variant = LightTextVariant.Detail,
                    lighten = true,
                    modifier = Modifier.padding(vertical = 0.75f.gridUnitsAsDp()),
                )
            }
            entries.forEach { entry ->
                EntryRow(
                    entry = entry,
                    unitSystem = unitSystem,
                    onClick = { onEntry(entry.id) },
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 0.75f.gridUnitsAsDp()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LightText(
                    text = if (skipped) "UNSKIP" else "SKIP",
                    variant = LightTextVariant.Detail,
                    modifier = Modifier.lightClickable(onClick = onSkip),
                )
            }
        }
        Hairline()
    }
}

/**
 * One row of a meal's chooser. A disabled choice keeps its slot so the row never jumps, but it
 * carries no click target.
 */
@Composable
private fun MealChoice(
    label: String,
    detail: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { base -> if (enabled) base.lightClickable(onClick = onClick) else base }
            .padding(vertical = 0.75f.gridUnitsAsDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LightText(
            text = label,
            variant = LightTextVariant.Detail,
            lighten = !enabled,
            modifier = Modifier.weight(1f),
        )
        detail?.let {
            LightText(
                text = it,
                variant = LightTextVariant.Detail,
                lighten = true,
                align = TextAlign.End,
            )
        }
    }
}

@Composable
private fun EntryRow(
    entry: EntryEntity,
    unitSystem: Units.UnitSystem,
    onClick: () -> Unit,
) {
    val shown = Units.displayQuantity(
        quantity = entry.quantity,
        unitLabel = entry.unit,
        system = unitSystem,
        servingGrams = entry.servingGrams,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .lightClickable(onClick = onClick)
            .padding(vertical = 0.6f.gridUnitsAsDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LightText(
            text = entry.name,
            variant = LightTextVariant.Detail,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
        LightText(
            text = "${Format.quantity(shown.amount)} ${shown.label.uppercase()} · " +
                (entry.energyKcal?.let { "${Format.integer(it)} KCAL" } ?: "UNKNOWN"),
            variant = LightTextVariant.Detail,
            lighten = true,
        )
        Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
        LightText(
            text = "›",
            variant = LightTextVariant.Detail,
            lighten = true,
        )
    }
}
