package dev.loosewire.lightfare.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightBarButton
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
import dev.loosewire.lightfare.data.FastAlerts
import dev.loosewire.lightfare.data.LightFastAlertSink
import dev.loosewire.lightfare.domain.DayKey
import dev.loosewire.lightfare.domain.FastHistory
import dev.loosewire.lightfare.domain.FastHistoryStats
import dev.loosewire.lightfare.domain.FastSpan
import dev.loosewire.lightfare.domain.Fasting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToLong

private const val ROW_GAP_UNITS = 0.6f
private const val HEADER_GAP_UNITS = 0.4f
private const val ROW_MIN_HEIGHT_UNITS = 1.5f

/** The window control is a full-width row, two units tall so the whole strip is a target. */
private const val WINDOW_ROW_HEIGHT_UNITS = 2f
private const val ACTION_HEIGHT_UNITS = 2.5f
private val PRESET_HOURS = listOf(12, 14, 16, 18, 20)

data class FastScreenState(
    val loaded: Boolean = false,
    val activeStart: Long? = null,
    val windowHours: Int = 16,
    val alarmOn: Boolean = false,
    val history: List<FastSpan> = emptyList(),
    val windowEditorOpen: Boolean = false,
    val error: String? = null,
) {
    val active: Boolean get() = activeStart != null

    val stats: FastHistoryStats
        get() = FastHistory.stats(
            fasts = history,
            today = DayKey.today(),
            targetHours = windowHours,
        )

    val week get() = FastHistory.week(
        today = DayKey.today(),
        targetHours = windowHours,
        fasts = history,
    )
}

class FastScreenViewModel(private val repository: DiaryRepository) : LightViewModel<Unit>() {
    private val _state = MutableStateFlow(FastScreenState())
    val state: StateFlow<FastScreenState> = _state.asStateFlow()

    init {
        refresh()
    }

    override fun onScreenShow(screen: SimpleLightScreen<Unit>) {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    Triple(
                        repository.activeFastEntity(),
                        repository.settings(),
                        repository.recentCompletedFasts(),
                    )
                }
            }
            result.onSuccess { (active, settings, history) ->
                val hours = active?.presetHours ?: settings.fastingPresetHours
                _state.update {
                    it.copy(
                        loaded = true,
                        activeStart = active?.takeIf { fast -> fast.endMillis == null }?.startMillis,
                        windowHours = hours,
                        alarmOn = settings.fastingEnabled,
                        history = history,
                        error = null,
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(loaded = true, error = error.message ?: "Could not read the fast")
                }
            }
        }
    }

    fun toggleWindowEditor() {
        _state.update { it.copy(windowEditorOpen = !it.windowEditorOpen) }
    }

    fun selectWindow(hours: Int) {
        if (hours !in 1..23) return
        _state.update { it.copy(windowHours = hours, windowEditorOpen = false) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { repository.saveFastPreset(hours) }
            }
            result.onFailure { error ->
                _state.update { it.copy(error = error.message ?: "Could not set the window") }
            }.onSuccess { refresh() }
        }
    }

    fun toggleAlarm() {
        val enabled = !_state.value.alarmOn
        _state.update { it.copy(alarmOn = enabled) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { repository.setFastAlarm(enabled) }
            }
            result.onFailure { error ->
                _state.update {
                    it.copy(
                        alarmOn = !enabled,
                        error = error.message ?: "Could not set the alarm",
                    )
                }
            }.onSuccess { refresh() }
        }
    }

    fun start() {
        val hours = _state.value.windowHours
        if (hours !in 1..23) return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    // Persist the chosen window first, then start; the start schedules its alert.
                    repository.saveFastPreset(hours)
                    repository.startFast(hours)
                }
            }
            result.onFailure { error ->
                _state.update { it.copy(error = error.message ?: "Could not start the fast") }
            }.onSuccess { refresh() }
        }
    }

    fun stop() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repository.stopFast() } }
            result.onFailure { error ->
                _state.update { it.copy(error = error.message ?: "Could not stop the fast") }
            }.onSuccess { refresh() }
        }
    }
}

class FastScreen(
    sealedActivity: SealedLightActivity,
    private val history: PanelHistory,
) : LightScreen<Unit, FastScreenViewModel>(sealedActivity) {

    private val repository = DiaryRepository(
        Databases.user(lightContext),
        alerts = FastAlerts(LightFastAlertSink(lightContext.notifications)),
    )

    override val viewModelClass: Class<FastScreenViewModel>
        get() = FastScreenViewModel::class.java

    override fun createViewModel(): FastScreenViewModel = FastScreenViewModel(repository)

    @Composable
    override fun Content() {
        val state by viewModel.state.collectAsState()

        LightTheme(colors = LightThemeColors.Dark) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                LightTopBar(center = LightTopBarCenter.Text("FAST"))

                if (!state.loaded) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        LightText("READING THE FAST", variant = LightTextVariant.Detail, lighten = true)
                    }
                } else {
                    FastPanel(
                        state = state,
                        modifier = Modifier.weight(1f),
                        onStart = viewModel::start,
                        onStop = viewModel::stop,
                        onWindow = viewModel::toggleWindowEditor,
                        onSelectWindow = viewModel::selectWindow,
                        onAlarm = viewModel::toggleAlarm,
                        onCustomWindow = {
                            editText(
                                title = "Custom fast hours",
                                text = state.windowHours.toString(),
                                singleLine = true,
                                submitLabel = "SET",
                            ) { result ->
                                if (result is LightTextEditResult.Submitted) {
                                    result.text.trim().toIntOrNull()?.let(viewModel::selectWindow)
                                }
                            }
                        },
                    )
                }

                Footer(
                    panel = Panel.FAST,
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
        }
    }
}

@Composable
private fun FastPanel(
    state: FastScreenState,
    modifier: Modifier,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onWindow: () -> Unit,
    onSelectWindow: (Int) -> Unit,
    onAlarm: () -> Unit,
    onCustomWindow: () -> Unit,
) {
    LightScrollView(
        scrollBarPosition = LightScrollBarPosition.None,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
    ) {
        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))

        val start = state.activeStart
        Kicker(
            if (start != null) {
                "FASTING · STARTED ${Format.clockTime(start)}"
            } else {
                "FASTING · NOT STARTED"
            },
        )
        Spacer(modifier = Modifier.height(HEADER_GAP_UNITS.gridUnitsAsDp()))

        if (start != null) {
            val now = rememberNow()
            val elapsed = Fasting.elapsedMillis(start, null, now)
            val remaining = Fasting.remainingMillis(start, state.windowHours, now)
            val target = Fasting.targetEndMillis(start, state.windowHours)
            LightText(
                text = Fasting.formatElapsed(elapsed),
                variant = LightTextVariant.Heading,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(ROW_GAP_UNITS.gridUnitsAsDp()))
            LightText(
                text = buildString {
                    append("OF ${state.windowHours}H")
                    remaining?.let { append(" · ${Fasting.formatElapsed(it)} LEFT") }
                    target?.let { append(" · EATS AT ${Format.clockTime(it)}") }
                },
                variant = LightTextVariant.Detail,
                lighten = true,
            )
            Spacer(modifier = Modifier.height(ROW_GAP_UNITS.gridUnitsAsDp()))
        }

        StartEndRow(active = state.active, onClick = if (state.active) onStop else onStart)
        Spacer(modifier = Modifier.height(ROW_GAP_UNITS.gridUnitsAsDp()))
        WindowRow(
            hours = state.windowHours,
            startMillis = state.activeStart,
            expanded = state.windowEditorOpen,
            onClick = onWindow,
        )
        if (state.windowEditorOpen) {
            WindowChoices(
                hours = state.windowHours,
                onSelect = onSelectWindow,
                onCustom = onCustomWindow,
            )
        }
        Spacer(modifier = Modifier.height(ROW_GAP_UNITS.gridUnitsAsDp()))
        AlarmRow(on = state.alarmOn, onClick = onAlarm)

        state.error?.let {
            Spacer(modifier = Modifier.height(ROW_GAP_UNITS.gridUnitsAsDp()))
            LightText(
                text = it.uppercase(),
                variant = LightTextVariant.Detail,
                lighten = true,
            )
        }

        SectionDivider()

        // The chart is the fastest read on the page, so it opens the history: at rest its bars
        // and target line sit fully above the footer, and the streak/average/longest block
        // follows it.
        SectionHeader(glyph = Glyph.WEEK, label = "LAST 7 DAYS")
        Spacer(modifier = Modifier.height(HEADER_GAP_UNITS.gridUnitsAsDp()))
        FastWeekChart(days = state.week, targetHours = state.windowHours)

        SectionDivider()

        Kicker("HISTORY")
        Spacer(modifier = Modifier.height(HEADER_GAP_UNITS.gridUnitsAsDp()))
        StatsRows(stats = state.stats)

        Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
    }
}

/** The primary action is a full-width bordered row, never a caption under the timer. */
@Composable
private fun StartEndRow(active: Boolean, onClick: () -> Unit) {
    val colors = LightThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ACTION_HEIGHT_UNITS.gridUnitsAsDp())
            .border(1.dp, colors.content)
            .lightClickable(onClick = onClick)
            .padding(horizontal = 1f.gridUnitsAsDp())
            .semantics {
                contentDescription = if (active) "End the fast" else "Start the fast"
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LightText(
            text = if (active) "END FAST" else "START FAST",
            variant = LightTextVariant.Button,
            maxLines = 1,
            align = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * The window is a full-width two-unit row, not an inline chip: the whole strip opens the editor,
 * so a press near the label works as well as one on the value.
 */
@Composable
private fun WindowRow(
    hours: Int,
    startMillis: Long?,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    // The row names the eating time the window implies; while a fast runs, it counts from the
    // fast's start, otherwise from now, so the row still says something before the first fast.
    val now = rememberNow(intervalMillis = 60_000L)
    val eatsAt = Fasting.targetEndMillis(startMillis ?: now, hours)
        ?.let { " · EATS ${Format.clockTime(it)}" }
        .orEmpty()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = WINDOW_ROW_HEIGHT_UNITS.gridUnitsAsDp())
            .lightClickable(onClick = onClick)
            .semantics { contentDescription = "Change the fasting window" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LightText(
            text = "WINDOW",
            variant = LightTextVariant.Detail,
            lighten = true,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        LightText(
            text = Fasting.windowLabel(hours) + eatsAt,
            variant = LightTextVariant.Detail,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
        ChevronGlyph(pointingUp = expanded, sizeUnits = 0.75f)
    }
}

@Composable
private fun WindowChoices(hours: Int, onSelect: (Int) -> Unit, onCustom: () -> Unit) {
    Spacer(modifier = Modifier.height(ROW_GAP_UNITS.gridUnitsAsDp()))
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ROW_GAP_UNITS.gridUnitsAsDp()),
    ) {
        PRESET_HOURS.forEach { preset ->
            WindowChoiceRow(
                label = Fasting.windowLabel(preset),
                selected = preset == hours,
                onClick = { onSelect(preset) },
            )
        }
        WindowChoiceRow(
            label = if (hours in PRESET_HOURS) "CUSTOM" else "CUSTOM · ${hours}H",
            selected = hours !in PRESET_HOURS,
            onClick = onCustom,
        )
    }
}

/** Detail at both ends; the chosen window is the only row in full ink. */
@Composable
private fun WindowChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_MIN_HEIGHT_UNITS.gridUnitsAsDp())
            .lightClickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LightText(
            text = label,
            variant = LightTextVariant.Detail,
            lighten = !selected,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            LightText(
                text = "SELECTED",
                variant = LightTextVariant.Detail,
                lighten = true,
                align = TextAlign.End,
                maxLines = 1,
            )
        }
    }
}

/** On/off in words and in a filled square, so the state survives a glance. */
@Composable
private fun AlarmRow(on: Boolean, onClick: () -> Unit) {
    val colors = LightThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_MIN_HEIGHT_UNITS.gridUnitsAsDp())
            .lightClickable(onClick = onClick)
            .semantics {
                contentDescription = "Window alert"
                stateDescription = if (on) "On" else "Off"
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LightText(
            text = "ALARM",
            variant = LightTextVariant.Detail,
            lighten = true,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        LightText(
            text = if (on) "ON" else "OFF",
            variant = LightTextVariant.Detail,
            lighten = !on,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
        Box(
            modifier = Modifier
                .width(0.6f.gridUnitsAsDp())
                .height(0.6f.gridUnitsAsDp())
                .border(1.dp, colors.contentSecondary)
                .background(if (on) colors.content else colors.background),
        )
    }
}

/** Label above value: both ends of each row are readable at arm's length. */
@Composable
private fun StatsRows(stats: FastHistoryStats) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ROW_GAP_UNITS.gridUnitsAsDp()),
    ) {
        StatRow("STREAK", stats.streakDays?.let { days -> "$days DAY${if (days == 1) "" else "S"}" })
        StatRow("AVG FAST", hoursText(stats.averageHours))
        StatRow("LONGEST", hoursText(stats.longestHours))
    }
}

@Composable
private fun StatRow(label: String, value: String?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LightText(
            text = label,
            variant = LightTextVariant.Detail,
            lighten = true,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        LightText(
            text = value ?: "UNKNOWN",
            variant = LightTextVariant.Paragraph,
            maxLines = 1,
            align = TextAlign.End,
        )
    }
}

/** A missing measurement is unknown, never a formatted zero. */
private fun hoursText(hours: Double?): String? =
    hours?.let { Fasting.formatElapsed((it * 3_600_000.0).roundToLong()) }
