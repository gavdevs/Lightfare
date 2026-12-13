package dev.loosewire.lightfare.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeColors
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import dev.loosewire.lightfare.data.Databases
import dev.loosewire.lightfare.data.DiaryRepository
import dev.loosewire.lightfare.data.EntryEntity
import dev.loosewire.lightfare.data.unitSystem
import dev.loosewire.lightfare.domain.DayKey
import dev.loosewire.lightfare.domain.SyncDayAction
import dev.loosewire.lightfare.domain.SyncTrigger
import dev.loosewire.lightfare.domain.Units
import kotlinx.coroutines.CancellationException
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
    val unitSystem: Units.UnitSystem = Units.UnitSystem.METRIC,
    val loaded: Boolean = false,
    val error: String? = null,
    /** On: the day bar may offer `SYNC DAY` for an empty day. */
    val syncOn: Boolean = false,
    /** The date whose pull is in flight, so another day cannot read as busy. */
    val syncingDay: String? = null,
    /** One line under the day bar: a failed pull's words, or an answer with nothing in it. */
    val syncNotice: String? = null,
) {
    val syncing: Boolean get() = syncingDay == date
}

private data class LoadedDay(
    val today: String,
    val date: String,
    val entries: List<EntryEntity>,
    val skipped: Set<String>,
    val unitSystem: Units.UnitSystem,
    val syncOn: Boolean,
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
                // A notice belongs to the day whose pull failed; another day starts clean.
                syncNotice = if (it.date == date) it.syncNotice else null,
                // Open meals belong to the day they were opened on; carrying them to another
                // date would expand a meal the user never chose there.
                openMeals = if (it.date == date) it.openMeals else emptySet(),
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

    /** Only a toggle changes the accordion; the plus navigates from the screen, not here. */
    fun rowHit(hit: MealRowHit) {
        val response = DiaryAccordion.hit(_state.value.openMeals, hit)
        _state.update { it.copy(openMeals = response.openMeals) }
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
                        syncOn = repository.syncEnabled(),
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
                        syncOn = loaded.syncOn,
                        loaded = true,
                        error = null,
                    )
                }
            }.onFailure { error ->
                _state.update { it.copy(loaded = true, error = error.message ?: "Could not read the day") }
            }
        }
    }

    /**
     * The day bar's one action: pull this date, and nothing else. A pull is not a push, so the
     * queue is left to the next foreground attempt; a failure is one line under the day bar.
     */
    fun syncDay() {
        val current = _state.value
        if (current.syncingDay != null) return
        if (!SyncDayAction.shown(current.loaded, current.syncOn, current.entries.size)) return
        val date = current.date
        _state.update { it.copy(syncingDay = date, syncNotice = null) }
        viewModelScope.launch {
            val notice = withContext(Dispatchers.IO) {
                try {
                    val report = repository.syncEngine().run(SyncTrigger.DAY, date)
                    when {
                        !report.ok -> report.status
                        // An answer with nothing in it is still an answer; the day must not look
                        // like the press did nothing.
                        repository.entries(date).isEmpty() -> SyncDayAction.NOTHING
                        else -> null
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    // The engine words every server failure; this is a local one, named plainly.
                    "SYNC FAILED"
                }
            }
            _state.update { it.copy(syncingDay = null, syncNotice = notice) }
            refresh()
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
            PanelScaffold(onAdd = { quickAdd(state.history, state.date) }) {
                DayNav(
                    state = state,
                    onBack = { goBack() },
                    onMenu = { openPanel(Panel.MENU, Panel.DIARY, state.history) },
                    onPrevious = { viewModel.shift(-1) },
                    onNext = { viewModel.shift(1) },
                    onToday = viewModel::showToday,
                    onSyncDay = viewModel::syncDay,
                )
                Hairline()

                if (!state.loaded) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        RoleText("READING THE DAY", role = Role.BODY, lighten = true)
                    }
                } else {
                    FareScroll(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
                    ) {
                        Meals.ALL.forEach { meal ->
                            MealSection(
                                meal = meal,
                                entries = state.entries.filter { it.meal == meal },
                                unitSystem = state.unitSystem,
                                open = meal in state.openMeals,
                                editable = DiaryAccordion.addAllowed(state.date, state.today),
                                skipped = meal in state.skipped,
                                onToggle = { viewModel.rowHit(MealRowHit.Toggle(meal)) },
                                onAction = {
                                    navigateTo(
                                        {
                                            AddScreen(
                                                it,
                                                state.date,
                                                meal,
                                                state.history.push(Panel.ADD),
                                            )
                                        },
                                    ) { viewModel.refresh() }
                                },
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
                            RoleText(
                                text = it.uppercase(),
                                role = Role.BODY,
                                lighten = true,
                                modifier = Modifier.padding(top = 1f.gridUnitsAsDp()),
                            )
                        }
                        Spacer(modifier = Modifier.height(QUICK_ADD_RESERVE_UNITS.gridUnitsAsDp()))
                    }
                }
            }
        }
    }
}

@Composable
private fun DayNav(
    state: DiaryState,
    onBack: () -> Unit,
    onMenu: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onSyncDay: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        // Three zones: back anchored at the left, the day-and-arrows group centred on the content
        // width, and the menu at the right. The chevrons belong to the day text, not the row edges.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                // The SDK top bar's height, so back and the menu sit in the same slots as every
                // other panel instead of floating a few dp above them.
                .height(3f.gridUnitsAsDp())
                .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
        ) {
            BackControl(
                onBack = onBack,
                modifier = Modifier.align(Alignment.CenterStart),
            )
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Drawn only for an empty day with sync on, and gone — not disabled — once the day
                // holds a row. It is its own target beside the menu, so the date keeps its press
                // and the bar keeps its height and its centred label.
                if (SyncDayAction.shown(state.loaded, state.syncOn, state.entries.size)) {
                    RoleText(
                        text = SyncDayAction.label(state.syncing),
                        role = Role.ITEM,
                        modifier = Modifier
                            .semantics {
                                contentDescription = if (state.syncing) {
                                    "Syncing this day"
                                } else {
                                    "Sync this day from the server"
                                }
                            }
                            .lightClickable(enabled = !state.syncing, onClick = onSyncDay)
                            .padding(
                                start = 0.5f.gridUnitsAsDp(),
                                end = 0.5f.gridUnitsAsDp(),
                                top = 0.5f.gridUnitsAsDp(),
                                bottom = 0.5f.gridUnitsAsDp(),
                            ),
                    )
                    Spacer(modifier = Modifier.width(1f.gridUnitsAsDp()))
                }
                MenuControl(onMenu = onMenu)
            }
            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoleText(
                    text = "‹",
                    role = Role.ITEM,
                    modifier = Modifier
                        .lightClickable(onClick = onPrevious)
                        .padding(horizontal = 0.5f.gridUnitsAsDp()),
                )
                Kicker(
                    DiaryAccordion.kicker(
                        dayKicker = DayKey.kicker(state.date, state.today),
                        showingToday = state.date == state.today,
                        currentMeal = Meals.forClock(),
                    ),
                    figures = true,
                    modifier = Modifier
                        .lightClickable(onClick = onToday)
                        .padding(horizontal = 0.5f.gridUnitsAsDp(), vertical = 0.5f.gridUnitsAsDp()),
                )
                RoleText(
                    text = "›",
                    role = Role.ITEM,
                    modifier = Modifier
                        .lightClickable(onClick = onNext)
                        .padding(horizontal = 0.5f.gridUnitsAsDp()),
                )
            }
        }
        // One line, in the bar's own zone but under it: no dialog and no empty screen. It names a
        // failed pull in the same words the sync row uses — or an answer that held no rows — and
        // it is never the day label's row.
        state.syncNotice?.let { notice ->
            RoleText(
                text = notice,
                role = Role.BODY,
                lighten = true,
                figures = true,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(
                    horizontal = PANEL_INSET_UNITS.gridUnitsAsDp(),
                    vertical = 0.25f.gridUnitsAsDp(),
                ),
            )
        }
    }
}

/**
 * A collapsed meal row and, when open, its entries inline. The leading chevron, glyph, label and
 * count form one toggle target; the plus is a separate trailing target, set one grid unit apart so
 * neither can be hit by a tap aimed at the other.
 */
@Composable
private fun MealSection(
    meal: String,
    entries: List<EntryEntity>,
    unitSystem: Units.UnitSystem,
    open: Boolean,
    editable: Boolean,
    skipped: Boolean,
    onToggle: () -> Unit,
    onAction: () -> Unit,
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
                Box(
                    modifier = Modifier.semantics {
                        contentDescription = DiaryAccordion.disclosureLabel(meal, open)
                    },
                ) {
                    ChevronGlyph(pointingUp = open)
                }
                Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
                GlyphIcon(mealGlyph(meal))
                Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
                RoleText(
                    text = Meals.label(meal).uppercase(),
                    role = Role.ITEM,
                    modifier = Modifier.weight(1f),
                )
                RoleText(
                    text = "${entries.size} · ${Format.integer(kcal)} KCAL",
                    role = Role.BODY,
                    lighten = true,
                    figures = true,
                )
            }
            if (editable) {
                // The separator belongs to neither target; the plus opens the add screen only.
                Spacer(modifier = Modifier.width(1f.gridUnitsAsDp()))
                RoleText(
                    text = "+",
                    role = Role.ITEM,
                    modifier = Modifier
                        .semantics {
                            contentDescription = "Add food to ${Meals.label(meal)}"
                        }
                        .lightClickable(onClick = onAction)
                        .padding(
                            start = 0.5f.gridUnitsAsDp(),
                            end = 0.5f.gridUnitsAsDp(),
                            top = 0.25f.gridUnitsAsDp(),
                            bottom = 0.25f.gridUnitsAsDp(),
                        ),
                )
            }
        }

        if (open) {
            Hairline()
            DiaryAccordion.emptyLabel(entries.size, skipped)?.let { label ->
                RoleText(
                    text = label,
                    role = Role.BODY,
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
                RoleText(
                    text = if (skipped) "UNSKIP" else "SKIP",
                    role = Role.ITEM,
                    modifier = Modifier.lightClickable(onClick = onSkip),
                )
            }
        }
        Hairline()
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
        RoleText(
            text = entry.name,
            role = Role.BODY,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
        RoleText(
            text = "${Format.quantity(shown.amount)} ${shown.label.uppercase()} · " +
                (entry.energyKcal?.let { "${Format.integer(it)} KCAL" } ?: "UNKNOWN"),
            role = Role.BODY,
            lighten = true,
            figures = true,
        )
        Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
        RoleText(
            text = "›",
            role = Role.ITEM,
            lighten = true,
        )
    }
}
