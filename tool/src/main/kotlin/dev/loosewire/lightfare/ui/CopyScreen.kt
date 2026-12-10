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
import dev.loosewire.lightfare.data.CopyDay
import dev.loosewire.lightfare.data.Databases
import dev.loosewire.lightfare.data.DiaryRepository
import dev.loosewire.lightfare.data.EntryEntity
import dev.loosewire.lightfare.domain.DayKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CopyScope(val meal: String?) {
    val label: String
        get() = meal?.let { Meals.label(it).uppercase() } ?: "WHOLE DAY"
}

data class CopyState(
    val targetDate: String,
    val days: List<CopyDay> = emptyList(),
    val sourceDate: String? = null,
    val sourceEntries: List<EntryEntity> = emptyList(),
    val pending: CopyScope? = null,
    val loaded: Boolean = false,
    val copied: Int? = null,
    val error: String? = null,
)

class CopyViewModel(
    private val repository: DiaryRepository,
    private val targetDate: String,
    private val initialSource: String?,
    private val initialMeal: String? = null,
) : LightViewModel<Int>() {
    private val _state = MutableStateFlow(CopyState(targetDate = targetDate))
    val state: StateFlow<CopyState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val days = repository.copyableDays(targetDate)
                    val source = initialSource?.takeIf { date -> days.any { it.date == date } }
                        ?: days.firstOrNull()?.date
                    Triple(days, source, source?.let { repository.entries(it) } ?: emptyList())
                }
            }
            result.onSuccess { (days, source, entries) ->
                // A copy started from a meal row arrives with that meal already chosen.
                val pending = initialMeal
                    ?.takeIf { meal -> entries.any { it.meal == meal } }
                    ?.let(::CopyScope)
                _state.update {
                    it.copy(
                        days = days,
                        sourceDate = source,
                        sourceEntries = entries,
                        pending = pending,
                        loaded = true,
                        error = null,
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(loaded = true, error = error.message ?: "Could not read previous days")
                }
            }
        }
    }

    fun selectDay(date: String) {
        if (date == _state.value.sourceDate) return
        viewModelScope.launch {
            val entries = withContext(Dispatchers.IO) {
                runCatching { repository.entries(date) }
            }
            entries.onSuccess { loaded ->
                _state.update {
                    it.copy(sourceDate = date, sourceEntries = loaded, pending = null, error = null)
                }
            }.onFailure { error ->
                _state.update { it.copy(error = error.message ?: "Could not read the day") }
            }
        }
    }

    fun choose(meal: String?) {
        val state = _state.value
        val source = state.sourceDate ?: return
        val count = state.sourceEntries.count { meal == null || it.meal == meal }
        if (count == 0) return
        _state.update { it.copy(pending = CopyScope(meal)) }
    }

    fun cancel() {
        _state.update { it.copy(pending = null) }
    }

    fun confirm() {
        val state = _state.value
        val source = state.sourceDate ?: return
        val scope = state.pending ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { repository.copyEntries(source, targetDate, scope.meal) }
            }
            result.onSuccess { count ->
                _state.update { it.copy(copied = count, pending = null) }
            }.onFailure { error ->
                _state.update { it.copy(error = error.message ?: "Could not copy the entries") }
            }
        }
    }
}

class CopyScreen(
    sealedActivity: SealedLightActivity,
    private val targetDate: String,
    private val initialSource: String?,
    private val history: PanelHistory,
    private val initialMeal: String? = null,
) : LightScreen<Int, CopyViewModel>(sealedActivity) {

    private val repository = DiaryRepository(Databases.user(lightContext))

    override val viewModelClass: Class<CopyViewModel>
        get() = CopyViewModel::class.java

    override fun createViewModel(): CopyViewModel =
        CopyViewModel(repository, targetDate, initialSource, initialMeal)

    @Composable
    override fun Content() {
        val state by viewModel.state.collectAsState()
        val source = state.sourceDate
        val pending = state.pending

        LightTheme(colors = LightThemeColors.Dark) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                LightTopBar(center = LightTopBarCenter.Text("COPY TO TODAY"))

                if (!state.loaded) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        LightText("READING PREVIOUS DAYS", variant = LightTextVariant.Detail, lighten = true)
                    }
                } else {
                    LightScrollView(
                        scrollBarPosition = LightScrollBarPosition.None,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
                    ) {
                        if (state.days.isEmpty()) {
                            LightText(
                                text = "NO PREVIOUS DAYS WITH ENTRIES",
                                variant = LightTextVariant.Detail,
                                lighten = true,
                                modifier = Modifier.padding(vertical = 1f.gridUnitsAsDp()),
                            )
                        } else {
                            Kicker("COPY FROM")
                            state.days.forEach { day ->
                                DayRow(
                                    day = day,
                                    selected = day.date == source,
                                    onClick = { viewModel.selectDay(day.date) },
                                )
                                Hairline()
                            }

                            if (source != null) {
                                Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))
                                Kicker("WHAT TO COPY FROM ${DayKey.shortLabel(source)}")
                                val wholeDay = state.sourceEntries.size
                                CopyOption(
                                    label = "WHOLE DAY",
                                    items = wholeDay,
                                    onClick = { viewModel.choose(null) },
                                )
                                Meals.ALL.forEach { meal ->
                                    CopyOption(
                                        label = Meals.label(meal).uppercase(),
                                        items = state.sourceEntries.count { it.meal == meal },
                                        onClick = { viewModel.choose(meal) },
                                    )
                                }
                            }
                        }

                        pending?.let { scope ->
                            val count = state.sourceEntries.count {
                                scope.meal == null || it.meal == scope.meal
                            }
                            LightText(
                                text = "COPY $count ITEMS FROM ${DayKey.shortLabel(source.orEmpty())} " +
                                    "${scope.label} TO TODAY?",
                                variant = LightTextVariant.Copy,
                                modifier = Modifier.padding(top = 0.75f.gridUnitsAsDp()),
                            )
                        }

                        state.error?.let {
                            LightText(
                                text = it.uppercase(),
                                variant = LightTextVariant.Detail,
                                lighten = true,
                                modifier = Modifier.padding(top = 0.75f.gridUnitsAsDp()),
                            )
                        }
                        Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
                    }
                }

                if (pending != null) {
                    LightBottomBar(
                        items = listOf(
                            LightBarButton.Text(text = "CANCEL", onClick = viewModel::cancel),
                            LightBarButton.Text(text = "CONFIRM COPY", onClick = viewModel::confirm),
                        ),
                    )
                }

                Footer(
                    panel = Panel.COPY,
                    history = history,
                    onBack = { goBack() },
                    onAdd = {
                        navigateTo({ AddScreen(it, targetDate, null, history.push(Panel.ADD)) })
                    },
                    onDiary = {
                        navigateTo({ DiaryScreen(it, targetDate, history.push(Panel.DIARY)) })
                    },
                )
            }

            LaunchedEffect(state.copied) {
                state.copied?.let { goBack(it) }
            }
        }
    }
}

@Composable
private fun DayRow(day: CopyDay, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .lightClickable(onClick = onClick)
            .padding(vertical = 0.6f.gridUnitsAsDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LightText(
            text = if (selected) "> ${DayKey.shortLabel(day.date)}" else DayKey.shortLabel(day.date),
            variant = if (selected) LightTextVariant.Fine else LightTextVariant.Detail,
            modifier = Modifier.weight(1f),
        )
        LightText(
            text = "${day.items} ITEMS · ${Format.integer(day.kcal)} KCAL",
            variant = LightTextVariant.Detail,
            lighten = true,
            align = TextAlign.End,
        )
    }
}

@Composable
private fun CopyOption(label: String, items: Int, onClick: () -> Unit) {
    val enabled = items > 0
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { base -> if (enabled) base.lightClickable(onClick = onClick) else base }
            .padding(vertical = 0.6f.gridUnitsAsDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LightText(
            text = label,
            variant = LightTextVariant.Copy,
            lighten = !enabled,
            modifier = Modifier.weight(1f),
        )
        LightText(
            text = "$items ITEMS",
            variant = LightTextVariant.Detail,
            lighten = true,
            align = TextAlign.End,
        )
    }
}
