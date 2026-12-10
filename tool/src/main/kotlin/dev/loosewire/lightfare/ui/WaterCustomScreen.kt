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
import dev.loosewire.lightfare.data.unitSystem
import dev.loosewire.lightfare.domain.DayKey
import dev.loosewire.lightfare.domain.Units
import dev.loosewire.lightfare.domain.Water
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

data class WaterCustomState(
    val loaded: Boolean = false,
    val today: String = DayKey.today(),
    val totalMl: Double = 0.0,
    val containerMl: Double = Water.DEFAULT_CONTAINER_ML,
    val amountMl: Double = Water.DEFAULT_CONTAINER_ML,
    val unitSystem: Units.UnitSystem = Units.UnitSystem.METRIC,
    val error: String? = null,
)

/**
 * The custom amount lives beside the wheel: pick the vessel the total is measured in, then log
 * that many once. Selecting a vessel changes only the step; the amount is what is written.
 */
class WaterCustomViewModel(
    private val diary: DiaryRepository,
    private val date: String,
) : LightViewModel<Unit>() {
    private val _state = MutableStateFlow(WaterCustomState(today = date))
    val state: StateFlow<WaterCustomState> = _state.asStateFlow()

    init {
        refresh()
    }

    override fun onScreenShow(screen: SimpleLightScreen<Unit>) {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val settings = diary.settings()
                    WaterCustomState(
                        loaded = true,
                        today = date,
                        totalMl = diary.waterMillilitres(date),
                        containerMl = settings.waterContainerMl,
                        amountMl = settings.waterContainerMl,
                        unitSystem = settings.unitSystem(),
                    )
                }
            }
            loaded.onSuccess { _state.value = it }
                .onFailure { error ->
                    _state.update {
                        it.copy(loaded = true, error = error.message ?: "Could not read today's water")
                    }
                }
        }
    }

    /** Choosing a vessel changes the step and starts the amount at exactly one of it. */
    fun selectContainer(millilitres: Double) {
        if (millilitres !in 1.0..2000.0) return fail("CONTAINER MUST BE 1-2000 ML")
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    diary.saveSettings(diary.settings().copy(waterContainerMl = millilitres))
                }
            }
            result.onSuccess {
                _state.update {
                    it.copy(containerMl = millilitres, amountMl = millilitres, error = null)
                }
            }.onFailure { error -> fail(error.message ?: "Could not save the container") }
        }
    }

    fun setAmountMl(millilitres: Double) {
        if (millilitres !in 1.0..5000.0) return fail("AMOUNT MUST BE 1-5000 ML")
        _state.update { it.copy(amountMl = millilitres, error = null) }
    }

    fun log(onDone: () -> Unit) {
        val current = _state.value
        if (!current.loaded) return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    diary.setWaterTotal(current.today, current.totalMl + current.amountMl)
                }
            }
            result.onSuccess { onDone() }
                .onFailure { error -> fail(error.message ?: "Could not log the water") }
        }
    }

    fun reportError(message: String) {
        _state.update { it.copy(error = message) }
    }

    private fun fail(message: String) = reportError(message)
}

class WaterCustomScreen(
    sealedActivity: SealedLightActivity,
    private val date: String,
    private val history: PanelHistory,
) : LightScreen<Unit, WaterCustomViewModel>(sealedActivity) {

    private val diary = DiaryRepository(Databases.user(lightContext))

    override val viewModelClass: Class<WaterCustomViewModel>
        get() = WaterCustomViewModel::class.java

    override fun createViewModel(): WaterCustomViewModel = WaterCustomViewModel(diary, date)

    @Composable
    override fun Content() {
        val state by viewModel.state.collectAsState()

        LightTheme(colors = LightThemeColors.Dark) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                LightTopBar(center = LightTopBarCenter.Text("WATER · CUSTOM"))

                if (!state.loaded) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        LightText("READING WATER", variant = LightTextVariant.Detail, lighten = true)
                    }
                } else {
                    WaterCustomPanel(
                        state = state,
                        modifier = Modifier.weight(1f),
                        onContainer = viewModel::selectContainer,
                        onCustomContainer = {
                            editNumber(
                                "Container (ml)",
                                state.containerMl,
                            ) { millilitres -> viewModel.selectContainer(millilitres) }
                        },
                        onAmount = {
                            editNumber(
                                "Amount (${state.amountUnit()})",
                                Units.displayWaterAmount(state.amountMl, state.unitSystem),
                            ) { value ->
                                viewModel.setAmountMl(
                                    Units.waterAmountMl(value, state.unitSystem),
                                )
                            }
                        },
                    )
                }

                LightBottomBar(
                    items = listOf(
                        LightBarButton.Text(text = "CANCEL", onClick = { goBack() }),
                        LightBarButton.Text(
                            text = "LOG ${Units.formatWaterAmount(state.amountMl, state.unitSystem).uppercase(Locale.US)}",
                            onClick = { viewModel.log { goBack() } },
                        ),
                    ),
                )

                Footer(
                    panel = Panel.WATER,
                    history = history,
                    onBack = { goBack() },
                    onAdd = {
                        navigateTo({ AddScreen(it, date, null, history.push(Panel.ADD)) })
                    },
                    onDiary = {
                        navigateTo({ DiaryScreen(it, date, history.push(Panel.DIARY)) })
                    },
                )
            }
        }
    }

    private fun editNumber(title: String, current: Double, onValue: (Double) -> Unit) {
        editText(
            title = title,
            text = Format.quantity(current),
            singleLine = true,
            submitLabel = "SET",
        ) { result ->
            if (result is LightTextEditResult.Submitted) {
                val value = result.text.trim().toDoubleOrNull()
                if (value == null) viewModel.reportError("ENTER A NUMBER") else onValue(value)
            }
        }
    }
}

@Composable
private fun WaterCustomPanel(
    state: WaterCustomState,
    modifier: Modifier,
    onContainer: (Double) -> Unit,
    onCustomContainer: () -> Unit,
    onAmount: () -> Unit,
) {
    val selectedGlass = abs(state.containerMl - Water.DEFAULT_CONTAINER_ML) <= 0.5
    val selectedBottle = abs(state.containerMl - Water.BOTTLE_ML) <= 0.5

    LightScrollView(
        scrollBarPosition = LightScrollBarPosition.None,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
    ) {
        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))
        Kicker("TODAY")
        LightText(
            text = Units.formatVolume(state.totalMl, state.unitSystem),
            variant = LightTextVariant.Subtitle,
            modifier = Modifier.padding(vertical = 0.35f.gridUnitsAsDp()),
        )

        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))
        Kicker("CONTAINER")
        ChoiceRow(
            label = "GLASS 8 FL OZ",
            value = if (selectedGlass) "IN USE" else "TAP",
            onClick = { onContainer(Water.DEFAULT_CONTAINER_ML) },
        )
        ChoiceRow(
            label = "BOTTLE 16 FL OZ",
            value = if (selectedBottle) "IN USE" else "TAP",
            onClick = { onContainer(Water.BOTTLE_ML) },
        )
        ChoiceRow(
            label = "CUSTOM",
            value = if (!selectedGlass && !selectedBottle) {
                Water.containerLabel(state.containerMl)
            } else {
                "TAP TO ENTER"
            },
            onClick = onCustomContainer,
        )

        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))
        Kicker("AMOUNT")
        ChoiceRow(
            label = "TO LOG",
            value = Units.formatWaterAmount(state.amountMl, state.unitSystem),
            onClick = onAmount,
        )
        LightText(
            text = "LOGGED ONCE, ON TOP OF TODAY'S TOTAL. THE WHEEL KEEPS STEPPING BY THE CONTAINER.",
            variant = LightTextVariant.Detail,
            lighten = true,
            modifier = Modifier.padding(top = 0.45f.gridUnitsAsDp()),
        )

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

@Composable
private fun ChoiceRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .lightClickable(onClick = onClick)
            .padding(vertical = 0.65f.gridUnitsAsDp()),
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
            text = value.uppercase(Locale.US),
            variant = LightTextVariant.Fine,
            align = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
    }
    Hairline()
}

private fun WaterCustomState.amountUnit(): String =
    if (unitSystem == Units.UnitSystem.METRIC) "ml" else "fl oz"
