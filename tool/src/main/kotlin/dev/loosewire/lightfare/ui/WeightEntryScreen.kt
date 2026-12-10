package dev.loosewire.lightfare.ui

import android.view.KeyEvent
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
import dev.loosewire.lightfare.domain.WeightEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class WeightEntryState(
    val loaded: Boolean = false,
    val system: Units.UnitSystem = Units.UnitSystem.METRIC,
    /** The value in the unit in force; kilograms are written only when the day is saved. */
    val displayed: Double = 75.0,
    val saved: Boolean = false,
    val error: String? = null,
) {
    fun unitLabel(): String = if (system == Units.UnitSystem.METRIC) "kg" else "lb"
}

/**
 * Today's weigh-in. The hardware wheel steps a tenth of the unit in force; tapping the value
 * opens the same typed editor the amount fields use. Saving replaces today's row in the weight
 * log and never writes a diary entry, so the day's calories and macros cannot move.
 */
class WeightEntryViewModel(
    private val diary: DiaryRepository,
    private val date: String,
) : LightViewModel<Unit>() {
    private val _state = MutableStateFlow(WeightEntryState())
    val state: StateFlow<WeightEntryState> = _state.asStateFlow()

    /** Sensor notches banked until a full detent; the Pixart sensor emits two per detent. */
    private var wheelNotches = 0

    init {
        refresh()
    }

    override fun onScreenShow(screen: SimpleLightScreen<Unit>) {
        if (!_state.value.loaded) refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val settings = diary.settings()
                    val system = settings.unitSystem()
                    val kilograms = diary.weightKg(date) ?: settings.weightKg
                    system to Units.displayWeight(kilograms, system)
                }
            }
            loaded.onSuccess { (system, displayed) ->
                _state.value = WeightEntryState(
                    loaded = true,
                    system = system,
                    displayed = WeightEntry.round(displayed),
                )
            }.onFailure { error ->
                _state.update {
                    it.copy(loaded = true, error = error.message ?: "Could not read today's weight")
                }
            }
        }
    }

    fun wheelNotch(direction: Int) {
        wheelNotches += direction
        while (wheelNotches >= WHEEL_NOTCHES_PER_STEP) {
            wheelNotches -= WHEEL_NOTCHES_PER_STEP
            step(1)
        }
        while (wheelNotches <= -WHEEL_NOTCHES_PER_STEP) {
            wheelNotches += WHEEL_NOTCHES_PER_STEP
            step(-1)
        }
    }

    fun step(direction: Int) {
        _state.update {
            it.copy(
                displayed = WeightEntry.step(it.displayed, direction, it.system),
                error = null,
            )
        }
    }

    /** A typed value is accepted only inside the range; the refusal names the range. */
    fun setTyped(text: String) {
        when (val parsed = WeightEntry.parse(text, _state.value.system)) {
            is WeightEntry.Parsed.Accepted -> _state.update {
                it.copy(displayed = parsed.displayed, error = null)
            }

            is WeightEntry.Parsed.Rejected -> reportError(parsed.message)
        }
    }

    fun save() {
        val current = _state.value
        if (!current.loaded) return
        if (!WeightEntry.withinRange(current.displayed, current.system)) {
            return reportError(WeightEntry.rangeMessage(current.system))
        }
        val kilograms = WeightEntry.kilograms(current.displayed, current.system)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { diary.logWeight(date, kilograms) }
            }
            result.onSuccess { _state.update { it.copy(saved = true, error = null) } }
                .onFailure { error ->
                    reportError(error.message ?: "Could not save the weight")
                }
        }
    }

    fun reportError(message: String) {
        _state.update { it.copy(error = message) }
    }
}

class WeightEntryScreen(
    sealedActivity: SealedLightActivity,
    private val date: String,
    private val history: PanelHistory,
) : LightScreen<Unit, WeightEntryViewModel>(sealedActivity) {

    private val diary = DiaryRepository(Databases.user(lightContext))

    override val viewModelClass: Class<WeightEntryViewModel>
        get() = WeightEntryViewModel::class.java

    override fun createViewModel(): WeightEntryViewModel = WeightEntryViewModel(diary, date)

    @Composable
    override fun Content() {
        val state by viewModel.state.collectAsState()

        LightTheme(colors = LightThemeColors.Dark) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                LightTopBar(center = LightTopBarCenter.Text("WEIGHT"))

                if (!state.loaded) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        LightText(
                            text = "READING TODAY'S WEIGHT",
                            variant = LightTextVariant.Detail,
                            lighten = true,
                        )
                    }
                } else {
                    WeightEntryPanel(
                        state = state,
                        date = date,
                        modifier = Modifier.weight(1f),
                        onStep = viewModel::step,
                        onType = { typeWeight() },
                    )
                }

                LightBottomBar(
                    items = listOf(
                        LightBarButton.Text(text = "CANCEL", onClick = { goBack() }),
                        LightBarButton.Text(text = "SAVE", onClick = viewModel::save),
                    ),
                )

                Footer(
                    panel = Panel.WEIGHT,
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

            // Unit is a real result so the quick-add row refreshes today's value on return.
            LaunchedEffect(state.saved) {
                if (state.saved) goBack(Unit)
            }
        }
    }

    /** One wheel notch; a thumb-felt detent is two notches and moves a tenth of the unit. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val wheel = WheelKeys.of(event) ?: return super.onKeyDown(keyCode, event)
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (wheel) {
                WheelKey.UP -> viewModel.wheelNotch(1)
                WheelKey.DOWN -> viewModel.wheelNotch(-1)
                WheelKey.CLICK -> typeWeight()
            }
        }
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        if (WheelKeys.of(event) != null) true else super.onKeyUp(keyCode, event)

    private fun typeWeight() {
        val state = viewModel.state.value
        editText(
            title = "Weight (${state.unitLabel()})",
            text = Format.quantity(state.displayed),
            singleLine = true,
            submitLabel = "SET",
        ) { result ->
            if (result is LightTextEditResult.Submitted) viewModel.setTyped(result.text)
        }
    }
}

@Composable
private fun WeightEntryPanel(
    state: WeightEntryState,
    date: String,
    modifier: Modifier,
    onStep: (Int) -> Unit,
    onType: () -> Unit,
) {
    val unit = state.unitLabel().uppercase(Locale.US)
    LightScrollView(
        scrollBarPosition = LightScrollBarPosition.None,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
    ) {
        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))
        Kicker("${DayKey.shortLabel(date)} · TODAY")
        LightText(
            text = Units.formatWeight(
                WeightEntry.kilograms(state.displayed, state.system),
                state.system,
            ).uppercase(Locale.US),
            variant = LightTextVariant.Subtitle,
            modifier = Modifier
                .lightClickable(onClick = onType)
                .padding(vertical = 0.35f.gridUnitsAsDp()),
        )
        LightText(
            text = "TAP THE VALUE TO TYPE · THE WHEEL STEPS 0.1 $unit",
            variant = LightTextVariant.Detail,
            lighten = true,
        )

        Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))
        Hairline()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 0.75f.gridUnitsAsDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LightText(
                text = "-",
                variant = LightTextVariant.Heading,
                modifier = Modifier
                    .lightClickable { onStep(-1) }
                    .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
            )
            LightText(
                text = "${Format.quantity(state.displayed)} $unit",
                variant = LightTextVariant.Fine,
                align = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .lightClickable(onClick = onType),
            )
            LightText(
                text = "+",
                variant = LightTextVariant.Heading,
                modifier = Modifier
                    .lightClickable { onStep(1) }
                    .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
            )
        }

        Hairline()
        Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))

        Kicker("ONE WEIGH-IN PER DAY")
        LightText(
            text = "SAVING REPLACES TODAY'S VALUE. NO FOOD IS LOGGED AND THE DAY'S CALORIES DO NOT MOVE.",
            variant = LightTextVariant.Detail,
            lighten = true,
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
