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
import com.thelightphone.sdk.textentry.LightTextEditResult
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
import dev.loosewire.lightfare.data.FastAlerts
import dev.loosewire.lightfare.data.LightFastAlertSink
import dev.loosewire.lightfare.domain.DayKey
import dev.loosewire.lightfare.domain.Fasting
import dev.loosewire.lightfare.domain.FastingPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class FastScreenState(
    val loaded: Boolean = false,
    val activeStart: Long? = null,
    val activePresetHours: Int = 16,
    val selected: FastingPreset = FastingPreset.SIXTEEN_EIGHT,
    val customHours: Int = 16,
    val error: String? = null,
) {
    val selectedHours: Int
        get() = if (selected == FastingPreset.CUSTOM) customHours else selected.hours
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
                    val settings = repository.settings()
                    repository.activeFastEntity() to settings
                }
            }
            result.onSuccess { (active, settings) ->
                val activeHours = active?.presetHours ?: settings.fastingPresetHours
                val selected = if (active != null) {
                    FastingPreset.entries.firstOrNull { it.hours == active.presetHours }
                        ?: FastingPreset.CUSTOM
                } else {
                    FastingPreset.entries.firstOrNull { it.hours == settings.fastingPresetHours }
                        ?: FastingPreset.CUSTOM
                }
                _state.update {
                    it.copy(
                        loaded = true,
                        activeStart = active?.takeIf { fast -> fast.endMillis == null }?.startMillis,
                        activePresetHours = activeHours,
                        selected = selected,
                        customHours = activeHours.takeIf { hours -> hours > 0 } ?: it.customHours,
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

    fun selectPreset(preset: FastingPreset) {
        _state.update { it.copy(selected = preset) }
    }

    fun setCustomHours(hours: Int) {
        if (hours !in 1..23) return
        _state.update { it.copy(selected = FastingPreset.CUSTOM, customHours = hours) }
    }

    fun start() {
        val hours = _state.value.selectedHours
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
    private val depth: Int,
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
                } else if (state.activeStart != null) {
                    ActiveFastPanel(
                        state = state,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    PresetPanel(
                        state = state,
                        modifier = Modifier.weight(1f),
                        onSelect = viewModel::selectPreset,
                        onCustom = {
                            editText(
                                title = "Custom fast hours",
                                text = state.customHours.toString(),
                                singleLine = true,
                                submitLabel = "SET",
                            ) { result ->
                                if (result is LightTextEditResult.Submitted) {
                                    result.text.trim().toIntOrNull()?.let(viewModel::setCustomHours)
                                }
                            }
                        },
                    )
                }

                LightBottomBar(
                    items = if (state.activeStart != null) {
                        listOf(
                            LightBarButton.Text(text = "BACK", onClick = { goBack() }),
                            LightBarButton.Text(text = "STOP FAST", onClick = viewModel::stop),
                        )
                    } else {
                        listOf(
                            LightBarButton.Text(text = "BACK", onClick = { goBack() }),
                            LightBarButton.Text(
                                text = "START ${presetLabel(state)}",
                                onClick = viewModel::start,
                            ),
                        )
                    },
                )

                Footer(
                    panel = Panel.FAST,
                    onLeft = { goHome(depth) },
                    onAdd = {
                        navigateTo({ AddScreen(it, DayKey.today(), null, depth + 1) })
                    },
                    onDiary = {
                        navigateTo({ DiaryScreen(it, DayKey.today(), depth + 1) })
                    },
                )
            }
        }
    }
}

@Composable
private fun ActiveFastPanel(state: FastScreenState, modifier: Modifier) {
    val start = state.activeStart ?: return
    val now = rememberNow()
    val elapsed = Fasting.elapsedMillis(start, null, now)
    val end = Fasting.targetEndMillis(start, state.activePresetHours)
    val remaining = Fasting.remainingMillis(start, state.activePresetHours, now)

    LightScrollView(
        scrollBarPosition = LightScrollBarPosition.None,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
    ) {
        Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
        Kicker("FASTING · STARTED ${Format.clockTime(start)}")
        LightText(
            text = Fasting.formatElapsed(elapsed),
            variant = LightTextVariant.Subtitle,
        )
        LightText(
            text = "OF ${state.activePresetHours}H" +
                (remaining?.let { " · ${Fasting.formatElapsed(it)} LEFT" } ?: ""),
            variant = LightTextVariant.Detail,
            lighten = true,
        )
        end?.let {
            LightText(
                text = "EATS AT ${Format.clockTime(it)}",
                variant = LightTextVariant.Copy,
                modifier = Modifier.padding(top = 0.75f.gridUnitsAsDp()),
            )
        }
        Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
        Hairline()
        LightText(
            text = "ELAPSED IS READ FROM THE START TIMESTAMP, SO IT SURVIVES A RESTART.",
            variant = LightTextVariant.Detail,
            lighten = true,
            modifier = Modifier.padding(top = 0.75f.gridUnitsAsDp()),
        )
        state.error?.let {
            LightText(
                text = it.uppercase(),
                variant = LightTextVariant.Detail,
                lighten = true,
                modifier = Modifier.padding(top = 0.75f.gridUnitsAsDp()),
            )
        }
    }
}

@Composable
private fun PresetPanel(
    state: FastScreenState,
    modifier: Modifier,
    onSelect: (FastingPreset) -> Unit,
    onCustom: () -> Unit,
) {
    LightScrollView(
        scrollBarPosition = LightScrollBarPosition.None,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
    ) {
        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))
        Kicker("CHOOSE A WINDOW")
        FastingPreset.entries.forEach { preset ->
            if (preset == FastingPreset.CUSTOM) {
                PresetRow(
                    label = "CUSTOM · ${state.customHours}H",
                    selected = state.selected == preset,
                    onClick = onCustom,
                )
            } else {
                PresetRow(
                    label = "${preset.label} · ${preset.hours}H",
                    selected = state.selected == preset,
                    onClick = { onSelect(preset) },
                )
            }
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

@Composable
private fun PresetRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .lightClickable(onClick = onClick)
            .padding(vertical = 0.75f.gridUnitsAsDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LightText(
            text = if (selected) "> $label" else label,
            variant = if (selected) LightTextVariant.Fine else LightTextVariant.Detail,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            LightText(
                text = "SELECTED",
                variant = LightTextVariant.Detail,
                lighten = true,
                align = TextAlign.End,
            )
        }
    }
    Hairline()
}

private fun presetLabel(state: FastScreenState): String =
    if (state.selected == FastingPreset.CUSTOM) "${state.customHours}H" else state.selected.label
