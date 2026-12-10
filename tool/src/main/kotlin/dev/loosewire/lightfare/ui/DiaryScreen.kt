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
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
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
import dev.loosewire.lightfare.data.amounts
import dev.loosewire.lightfare.data.unitSystem
import dev.loosewire.lightfare.domain.DayKey
import dev.loosewire.lightfare.domain.DayTotals
import dev.loosewire.lightfare.domain.Units
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DiaryState(
    val date: String,
    val today: String,
    val entries: List<EntryEntity> = emptyList(),
    val skipped: Set<String> = emptySet(),
    val unitSystem: Units.UnitSystem = Units.UnitSystem.METRIC,
    val loaded: Boolean = false,
    val error: String? = null,
)

private data class LoadedDay(
    val today: String,
    val date: String,
    val entries: List<EntryEntity>,
    val skipped: Set<String>,
    val unitSystem: Units.UnitSystem,
)

class DiaryViewModel(
    private val repository: DiaryRepository,
    initialDate: String,
) : LightViewModel<Unit>() {
    private val _state = MutableStateFlow(
        DiaryState(date = initialDate, today = DayKey.today()),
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
        _state.update { it.copy(date = date, loaded = false) }
        refresh()
    }

    fun shift(days: Long) {
        show(DayKey.shift(_state.value.date, days))
    }

    fun showToday() {
        show(_state.value.today)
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
                    LoadedDay(
                        today = today,
                        date = target,
                        entries = repository.entries(target),
                        skipped = repository.skippedMeals(target),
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
    private val depth: Int,
) : LightScreen<Unit, DiaryViewModel>(sealedActivity) {

    private val repository = DiaryRepository(Databases.user(lightContext))

    override val viewModelClass: Class<DiaryViewModel>
        get() = DiaryViewModel::class.java

    override fun createViewModel(): DiaryViewModel = DiaryViewModel(repository, initialDate)

    @Composable
    override fun Content() {
        val state by viewModel.state.collectAsState()

        LightTheme(colors = LightThemeColors.Dark) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                LightTopBar(center = LightTopBarCenter.Text("DIARY"))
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
                                editable = state.date == state.today,
                                skipped = meal in state.skipped,
                                onOpen = {
                                    navigateTo({ MealScreen(it, state.date, meal, depth + 1) })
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

                LightBottomBar(
                    items = listOf(
                        LightBarButton.Text(
                            text = "COPY",
                            onClick = {
                                navigateTo(
                                    { CopyScreen(it, state.today, state.date, depth + 1) },
                                ) { count ->
                                    if (count > 0) viewModel.refresh()
                                }
                            },
                        ),
                    ),
                )

                Footer(
                    panel = Panel.DIARY,
                    onLeft = { goHome(depth) },
                    onAdd = {
                        navigateTo({ AddScreen(it, state.date, null, depth + 1) }) {
                            viewModel.refresh()
                        }
                    },
                    onDiary = {},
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
            Kicker(DayKey.kicker(state.date, state.today), modifier = Modifier.padding(vertical = 0.5f.gridUnitsAsDp()))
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

@Composable
private fun MealSection(
    meal: String,
    entries: List<EntryEntity>,
    unitSystem: Units.UnitSystem,
    editable: Boolean,
    skipped: Boolean,
    onOpen: () -> Unit,
    onSkip: () -> Unit,
) {
    val kcal = entries.sumOf { it.energyKcal ?: 0.0 }
    val totals = DayTotals.sum(entries.map { it.amounts() })
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .lightClickable(onClick = onOpen)
                .padding(vertical = 0.5f.gridUnitsAsDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlyphIcon(glyph = Glyph.BOWL)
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
            LightText(
                text = if (skipped) "  UNSKIP" else "  SKIP",
                variant = LightTextVariant.Detail,
                modifier = Modifier.lightClickable(onClick = onSkip),
            )
            if (editable) {
                LightText(
                    text = "  ADD",
                    variant = LightTextVariant.Detail,
                    modifier = Modifier.lightClickable(onClick = onOpen),
                )
            }
        }

        if (skipped) {
            LightText(
                text = "SKIPPED",
                variant = LightTextVariant.Detail,
                modifier = Modifier.padding(top = 0.3f.gridUnitsAsDp(), bottom = 0.5f.gridUnitsAsDp()),
            )
        } else {
            MacroEnergyBar(
                proteinG = totals.proteinG,
                carbohydrateG = totals.carbohydrateG,
                fatG = totals.fatG,
            )
        }

        if (entries.isEmpty()) {
            if (!skipped) {
                LightText(
                    text = "EMPTY",
                    variant = LightTextVariant.Detail,
                    lighten = true,
                    modifier = Modifier.padding(top = 0.3f.gridUnitsAsDp(), bottom = 0.5f.gridUnitsAsDp()),
                )
            }
        } else {
            Spacer(modifier = Modifier.height(0.25f.gridUnitsAsDp()))
            entries.forEach { entry ->
                EntryRow(entry, unitSystem)
            }
            if (skipped) {
                Spacer(modifier = Modifier.height(0.25f.gridUnitsAsDp()))
            }
        }
    }
    Hairline()
}

@Composable
private fun EntryRow(entry: EntryEntity, unitSystem: Units.UnitSystem) {
    val shown = Units.displayQuantity(
        quantity = entry.quantity,
        unitLabel = entry.unit,
        system = unitSystem,
        servingGrams = entry.servingGrams,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 0.4f.gridUnitsAsDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            LightText(entry.name, variant = LightTextVariant.Detail, maxLines = 2)
            LightText(
                text = "${Format.quantity(shown.amount)} ${shown.label.uppercase()}",
                variant = LightTextVariant.Detail,
                lighten = true,
            )
        }
        LightText(
            text = entry.energyKcal?.let { "${Format.integer(it)} KCAL" } ?: "UNKNOWN",
            variant = LightTextVariant.Detail,
            align = TextAlign.End,
        )
    }
}
