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
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SealedLightContext
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightBarButton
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
import dev.loosewire.lightfare.domain.DailyTargets
import dev.loosewire.lightfare.domain.DayKey
import dev.loosewire.lightfare.domain.DayTotals
import dev.loosewire.lightfare.domain.Fasting
import dev.loosewire.lightfare.domain.NutrientAmounts
import dev.loosewire.lightfare.domain.Nutrients
import dev.loosewire.lightfare.domain.Units
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class HomeState(
    val loaded: Boolean = false,
    val today: String = DayKey.today(),
    val totals: NutrientAmounts = NutrientAmounts(),
    val targets: DailyTargets? = null,
    val waterMl: Double = 0.0,
    val waterGoalMl: Double = 2500.0,
    val unitSystem: Units.UnitSystem = Units.UnitSystem.METRIC,
    val activeFastStart: Long? = null,
    val fastPresetHours: Int = 16,
    val error: String? = null,
)

class HomeViewModel(private val repository: DiaryRepository) : LightViewModel<Unit>() {
    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state.asStateFlow()
    private var generation = 0

    init {
        refresh()
    }

    override fun onScreenShow(screen: SimpleLightScreen<Unit>) {
        refresh()
    }

    fun refresh() {
        val request = ++generation
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { runCatching { load() } }
            if (request != generation) return@launch
            loaded.onSuccess { _state.value = it }
                .onFailure { error ->
                    _state.value = _state.value.copy(loaded = true, error = error.message ?: "Could not read the diary")
                }
        }
    }

    fun addWater() {
        val current = _state.value
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    repository.addWater(
                        current.today,
                        Units.waterGlassMillilitres(current.unitSystem),
                    )
                }
            }
            refresh()
        }
    }

    fun toggleFast() {
        val current = _state.value
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    if (current.activeFastStart != null) {
                        repository.stopFast()
                    } else {
                        repository.startFast(current.fastPresetHours)
                    }
                }
            }
            refresh()
        }
    }

    private suspend fun load(): HomeState {
        val settings = repository.settings()
        val today = repository.today()
        val active = repository.activeFastEntity()
        return HomeState(
            loaded = true,
            today = today,
            totals = repository.totals(today),
            targets = repository.targets(),
            waterMl = repository.waterMillilitres(today),
            waterGoalMl = settings.waterGoalMl,
            unitSystem = settings.unitSystem(),
            activeFastStart = active?.takeIf { it.endMillis == null }?.startMillis,
            fastPresetHours = active?.presetHours ?: settings.fastingPresetHours,
        )
    }
}

@InitialScreen
class HomeScreen(sealedActivity: SealedLightActivity) :
    LightScreen<Unit, HomeViewModel>(sealedActivity) {

    private val repository = DiaryRepository(Databases.user(lightContext))

    override val viewModelClass: Class<HomeViewModel>
        get() = HomeViewModel::class.java

    override fun createViewModel(): HomeViewModel = HomeViewModel(repository)

    @Composable
    override fun Content() {
        val state by viewModel.state.collectAsState()

        LightTheme(colors = LightThemeColors.Dark) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                LightTopBar(
                    center = LightTopBarCenter.Text("LIGHTFARE"),
                    rightButton = LightBarButton.Text(
                        text = "SETTINGS",
                        onClick = {
                            navigateTo({ SettingsScreen(it) }) {
                                viewModel.refresh()
                            }
                        },
                    ),
                )

                if (!state.loaded) {
                    LoadingPane(modifier = Modifier.weight(1f))
                } else {
                    HomePanel(
                        state = state,
                        onWater = viewModel::addWater,
                        onFast = viewModel::toggleFast,
                        modifier = Modifier.weight(1f),
                    )
                }

                LightBottomBar(
                    items = listOf(
                        LightBarButton.Text(
                            text = "FAST",
                            onClick = {
                                navigateTo({ FastScreen(it) }) {
                                    viewModel.refresh()
                                }
                            },
                        ),
                        LightBarButton.Text(
                            text = "DIARY",
                            onClick = {
                                navigateTo({ DiaryScreen(it) })
                            },
                        ),
                    ),
                )
            }
        }
    }

    @Composable
    private fun LoadingPane(modifier: Modifier = Modifier) {
        Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            LightText("READING THE DIARY", variant = LightTextVariant.Detail, lighten = true)
        }
    }
}

@Composable
private fun HomePanel(
    state: HomeState,
    onWater: () -> Unit,
    onFast: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val targets = state.targets
    val goalKcal = targets?.kcal ?: 0.0
    val remaining = DayTotals.remainingKcal(goalKcal, state.totals)

    LightScrollView(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 1f.gridUnitsAsDp()),
    ) {
        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))
        Kicker("TODAY · ${DayKey.shortLabel(state.today)}")

        LightText(
            text = Format.integer(remaining),
            variant = LightTextVariant.Subtitle,
            modifier = Modifier.padding(top = 0.25f.gridUnitsAsDp()),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            LightText("LEFT", variant = LightTextVariant.Detail, lighten = true)
            LightText(
                text = " · ${Format.integer(state.totals.energyKcal ?: 0.0)} IN · GOAL ${Format.integer(goalKcal)}",
                variant = LightTextVariant.Detail,
                lighten = true,
            )
        }

        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))
        Hairline()
        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))

        Row(modifier = Modifier.fillMaxWidth()) {
            MacroBlock(
                label = "PROTEIN",
                amount = state.totals.proteinG,
                target = targets?.proteinG,
                modifier = Modifier.weight(1f),
            )
            MacroBlock(
                label = "CARBS",
                amount = state.totals.carbohydrateG,
                target = targets?.carbohydrateG,
                modifier = Modifier.weight(1f),
            )
            MacroBlock(
                label = "FAT",
                amount = state.totals.fatG,
                target = targets?.fatG,
                modifier = Modifier.weight(1f),
            )
        }

        val ceiling = targets?.netCarbCeilingG
        if (ceiling != null) {
            val under = DayTotals.underNetCarbCeiling(state.totals.netCarbsG, ceiling)
            val comparison = when (under) {
                true -> "UNDER"
                false -> "OVER"
                null -> "UNKNOWN"
            }
            LightText(
                text = "NET CARBS ${Format.grams(state.totals.netCarbsG)} G · $comparison ${Format.grams(ceiling)} G",
                variant = LightTextVariant.Detail,
                lighten = true,
                modifier = Modifier.padding(top = 0.25f.gridUnitsAsDp()),
            )
        }

        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))
        Hairline()
        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))

        val micros = Nutrients.rankedMicros(state.totals)
        Kicker("MICROS · ${Nutrients.trackedMicroCount(state.totals)} OF ${Nutrients.microDefinitions.size} TRACKED")
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(9f.gridUnitsAsDp()),
        ) {
            LightScrollView(modifier = Modifier.fillMaxSize()) {
                micros.forEach { status ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 0.25f.gridUnitsAsDp()),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LightText(
                            text = status.definition.label,
                            variant = LightTextVariant.Detail,
                            modifier = Modifier.weight(1f),
                        )
                        LightText(
                            text = Format.microValue(status),
                            variant = LightTextVariant.Detail,
                            align = TextAlign.End,
                            lighten = false,
                            modifier = Modifier.weight(1f),
                        )
                        LightText(
                            text = Format.percent(status),
                            variant = LightTextVariant.Detail,
                            align = TextAlign.End,
                            lighten = true,
                            modifier = Modifier.weight(0.5f),
                        )
                    }
                    Hairline()
                }
            }
        }

        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))
        Hairline()
        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))

        val waterText = Units.formatVolume(state.waterMl, state.unitSystem)
        val waterGoal = Units.formatVolume(state.waterGoalMl, state.unitSystem)
        val glass = Units.formatWaterQuickAdd(
            Units.waterGlassMillilitres(state.unitSystem),
            state.unitSystem,
        )
        LightText(
            text = "WATER $waterText / $waterGoal · ADD $glass",
            variant = LightTextVariant.Copy,
            modifier = Modifier
                .fillMaxWidth()
                .lightClickable(onClick = onWater)
                .padding(vertical = 0.5f.gridUnitsAsDp()),
        )

        HomeFastLine(
            start = state.activeFastStart,
            presetHours = state.fastPresetHours,
            onFast = onFast,
        )

        state.error?.let {
            LightText(
                text = it.uppercase(Locale.US),
                variant = LightTextVariant.Detail,
                lighten = true,
                modifier = Modifier.padding(top = 0.5f.gridUnitsAsDp()),
            )
        }
    }
}

/** Only the fast line ticks, so the rest of Home does not recompose every second. */
@Composable
private fun HomeFastLine(start: Long?, presetHours: Int, onFast: () -> Unit) {
    val text = if (start == null) {
        "FAST · TAP TO START"
    } else {
        val now = rememberNow()
        val elapsed = Fasting.formatElapsed(Fasting.elapsedMillis(start, null, now))
        val end = Fasting.targetEndMillis(start, presetHours)
        val eatsAt = end?.let { " · EATS AT ${Format.clockTime(it)}" } ?: ""
        "FAST $elapsed$eatsAt"
    }
    LightText(
        text = text.uppercase(Locale.US),
        variant = LightTextVariant.Copy,
        modifier = Modifier
            .fillMaxWidth()
            .lightClickable(onClick = onFast)
            .padding(vertical = 0.5f.gridUnitsAsDp()),
    )
}

@Composable
private fun MacroBlock(
    label: String,
    amount: Double?,
    target: Double?,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        LightText(label, variant = LightTextVariant.Detail, lighten = true, maxLines = 1)
        LightText(
            text = "${Format.grams(amount)} / ${Format.grams(target)} G",
            variant = LightTextVariant.Fine,
            maxLines = 1,
        )
    }
}
