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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SealedLightContext
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcon
import com.thelightphone.sdk.ui.LightIcons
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
import dev.loosewire.lightfare.data.amounts
import dev.loosewire.lightfare.data.unitSystem
import dev.loosewire.lightfare.domain.DailyTargets
import dev.loosewire.lightfare.domain.DayKey
import dev.loosewire.lightfare.domain.DayTotals
import dev.loosewire.lightfare.domain.Fasting
import dev.loosewire.lightfare.domain.HomeSection
import dev.loosewire.lightfare.domain.NutrientAmounts
import dev.loosewire.lightfare.domain.NutrientStatus
import dev.loosewire.lightfare.domain.Nutrients
import dev.loosewire.lightfare.domain.SparkPoint
import dev.loosewire.lightfare.domain.Sparkline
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
    val fastingEnabled: Boolean = false,
    val fastPresetHours: Int = 16,
    val weekKcal: Map<String, Double?> = emptyMap(),
    val hasEntries: Boolean = false,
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
        if (!current.fastingEnabled) return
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
        val dayEntries = repository.entries(today)
        return HomeState(
            loaded = true,
            today = today,
            totals = DayTotals.sum(dayEntries.map { it.amounts() }),
            targets = repository.targets(),
            waterMl = repository.waterMillilitres(today),
            waterGoalMl = settings.waterGoalMl,
            unitSystem = settings.unitSystem(),
            activeFastStart = active?.takeIf { it.endMillis == null }?.startMillis,
            fastingEnabled = settings.fastingEnabled,
            fastPresetHours = active?.presetHours ?: settings.fastingPresetHours,
            weekKcal = repository.kcalByDay(Sparkline.datesEnding(today)),
            hasEntries = dayEntries.isNotEmpty(),
        )
    }
}

@InitialScreen
class HomeScreen(sealedActivity: SealedLightActivity) :
    LightScreen<Unit, HomeViewModel>(sealedActivity) {

    private val repository = DiaryRepository(
        Databases.user(lightContext),
        alerts = FastAlerts(LightFastAlertSink(lightContext.notifications)),
    )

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
                    items = buildList {
                        // No fasting action while fasting is off: settings owns the switch.
                        if (state.fastingEnabled) {
                            add(
                                LightBarButton.Text(
                                    text = "FAST",
                                    onClick = {
                                        navigateTo({ FastScreen(it) }) {
                                            viewModel.refresh()
                                        }
                                    },
                                ),
                            )
                        }
                        add(LightBarButton.Text(text = "DIARY", onClick = { navigateTo({ DiaryScreen(it) }) }))
                    },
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
    val consumed = state.totals.energyKcal ?: if (state.hasEntries) null else 0.0
    val remaining = consumed?.let { goalKcal - it }
    val consumedFraction = if (consumed != null && goalKcal > 0.0) {
        (consumed / goalKcal).coerceIn(0.0, 1.0).toFloat()
    } else {
        null
    }
    val micros = Nutrients.rankedMicros(state.totals)
    val week = Sparkline.week(state.today, state.weekKcal)

    LightScrollView(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
        scrollBarPosition = LightScrollBarPosition.None,
    ) {
        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))

        HomeSection.order(state.fastingEnabled).forEachIndexed { index, section ->
            if (index > 0) SectionDivider()
            when (section) {
                HomeSection.REMAINING -> RemainingSection(
                    today = state.today,
                    remainingKcal = remaining,
                    consumedKcal = consumed,
                    goalKcal = goalKcal,
                    fraction = consumedFraction,
                )

                HomeSection.MACROS -> MacrosSection(state.totals, targets)
                HomeSection.WATER -> WaterSection(
                    waterMl = state.waterMl,
                    goalMl = state.waterGoalMl,
                    unitSystem = state.unitSystem,
                    onWater = onWater,
                )

                HomeSection.FASTING -> FastingSection(
                    start = state.activeFastStart,
                    presetHours = state.fastPresetHours,
                    onFast = onFast,
                )

                HomeSection.MICRONUTRIENTS -> MicronutrientsSection(
                    micros = micros,
                    tracked = Nutrients.trackedMicroCount(state.totals),
                )

                HomeSection.WEEK -> WeekSection(
                    points = week,
                    goalKcal = goalKcal,
                    today = state.today,
                )
            }
        }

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
private fun RemainingSection(
    today: String,
    remainingKcal: Double?,
    consumedKcal: Double?,
    goalKcal: Double,
    fraction: Float?,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(glyph = Glyph.FLAME, label = "TODAY · ${DayKey.shortLabel(today)}")
        Spacer(modifier = Modifier.height(0.25f.gridUnitsAsDp()))
        Row(verticalAlignment = Alignment.Bottom) {
            LightText(
                text = remainingKcal?.let { Format.integer(it) } ?: "unknown",
                variant = LightTextVariant.Subtitle,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
            LightText(
                text = "KCAL LEFT",
                variant = LightTextVariant.Detail,
                lighten = true,
                modifier = Modifier.padding(bottom = 0.5f.gridUnitsAsDp()),
            )
        }
        Spacer(modifier = Modifier.height(0.4f.gridUnitsAsDp()))
        TrackBar(fraction)
        Spacer(modifier = Modifier.height(0.25f.gridUnitsAsDp()))
        Row(modifier = Modifier.fillMaxWidth()) {
            LightText(
                text = consumedKcal?.let { "${Format.integer(it)} IN" } ?: "INTAKE UNKNOWN",
                variant = LightTextVariant.Detail,
                lighten = true,
            )
            Spacer(modifier = Modifier.weight(1f))
            LightText(
                text = if (goalKcal > 0.0) "OF ${Format.integer(goalKcal)} KCAL" else "NO GOAL",
                variant = LightTextVariant.Detail,
                lighten = true,
            )
        }
    }
}

@Composable
private fun MacrosSection(totals: NutrientAmounts, targets: DailyTargets?) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(glyph = Glyph.LEAF, label = "MACROS")
        Spacer(modifier = Modifier.height(0.25f.gridUnitsAsDp()))
        MacroRow("PROTEIN", totals.proteinG, targets?.proteinG)
        Spacer(modifier = Modifier.height(0.15f.gridUnitsAsDp()))
        MacroRow("CARBS", totals.carbohydrateG, targets?.carbohydrateG)
        Spacer(modifier = Modifier.height(0.15f.gridUnitsAsDp()))
        MacroRow("FAT", totals.fatG, targets?.fatG)
        Spacer(modifier = Modifier.height(0.35f.gridUnitsAsDp()))
        MacroEnergyBar(
            proteinG = totals.proteinG,
            carbohydrateG = totals.carbohydrateG,
            fatG = totals.fatG,
        )

        val ceiling = targets?.netCarbCeilingG
        val netCarbs = totals.netCarbsG
        val comparison = when (DayTotals.underNetCarbCeiling(netCarbs, ceiling)) {
            true -> " · UNDER ${Format.grams(ceiling)} G"
            false -> " · OVER ${Format.grams(ceiling)} G"
            null -> ""
        }
        LightText(
            text = "NET CARBS ${Format.grams(netCarbs)} G$comparison",
            variant = LightTextVariant.Detail,
            lighten = true,
            modifier = Modifier.padding(top = 0.3f.gridUnitsAsDp()),
        )
    }
}

@Composable
private fun MacroRow(label: String, amount: Double?, target: Double?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
    ) {
        LightText(
            text = label,
            variant = LightTextVariant.Detail,
            lighten = true,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        LightText(
            text = "${Format.grams(amount)} G",
            variant = LightTextVariant.Copy,
            maxLines = 1,
        )
        if (target != null) {
            LightText(
                text = " / ${Format.grams(target)} G",
                variant = LightTextVariant.Detail,
                lighten = true,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WaterSection(
    waterMl: Double,
    goalMl: Double,
    unitSystem: Units.UnitSystem,
    onWater: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            glyph = Glyph.DROP,
            label = "WATER",
            trailing = {
                LightText(
                    text = "+ ADD",
                    variant = LightTextVariant.Detail,
                    modifier = Modifier
                        .lightClickable(onClick = onWater)
                        .padding(start = 0.5f.gridUnitsAsDp()),
                )
            },
        )
        Spacer(modifier = Modifier.height(0.3f.gridUnitsAsDp()))
        Row(verticalAlignment = Alignment.Bottom) {
            LightText(
                text = Units.formatVolume(waterMl, unitSystem),
                variant = LightTextVariant.Heading,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
            LightText(
                text = "/ ${Units.formatVolume(goalMl, unitSystem)}",
                variant = LightTextVariant.Detail,
                lighten = true,
                modifier = Modifier.padding(bottom = 0.35f.gridUnitsAsDp()),
            )
        }
        Spacer(modifier = Modifier.height(0.4f.gridUnitsAsDp()))
        WaterBlocks(
            waterMl = waterMl,
            goalMl = goalMl,
            modifier = Modifier.lightClickable(onClick = onWater),
        )
    }
}

@Composable
private fun FastingSection(
    start: Long?,
    presetHours: Int,
    onFast: () -> Unit,
) {
    if (start == null) {
        FastingIdle(presetHours = presetHours, onFast = onFast)
    } else {
        FastingActive(start = start, presetHours = presetHours, onFast = onFast)
    }
}

@Composable
private fun FastingIdle(presetHours: Int, onFast: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .lightClickable(onClick = onFast),
    ) {
        SectionHeader(glyph = Glyph.CLOCK, label = "FASTING")
        Spacer(modifier = Modifier.height(0.25f.gridUnitsAsDp()))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LightText(
                text = windowLabel(presetHours),
                variant = LightTextVariant.Heading,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.weight(1f))
            LightIcon(icon = LightIcons.ALARM, size = 0.75f)
            Spacer(modifier = Modifier.width(0.25f.gridUnitsAsDp()))
            LightText(
                text = "TAP TO START",
                variant = LightTextVariant.Detail,
            )
        }
    }
}

@Composable
private fun FastingActive(start: Long, presetHours: Int, onFast: () -> Unit) {
    val now = rememberNow()
    val elapsed = Fasting.elapsedMillis(start, null, now)
    val target = Fasting.targetEndMillis(start, presetHours)
    val fraction = Fasting.targetFraction(start, presetHours, now)
    val met = Fasting.isTargetMet(start, presetHours, now) == true

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .lightClickable(onClick = onFast),
    ) {
        SectionHeader(
            glyph = Glyph.CLOCK,
            label = if (met) "FAST COMPLETE" else "FASTING",
        )
        Spacer(modifier = Modifier.height(0.25f.gridUnitsAsDp()))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            LightText(
                text = Fasting.formatElapsed(elapsed),
                variant = LightTextVariant.Subheading,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.weight(1f))
            LightText(
                text = if (presetHours > 0) "OF ${presetHours}H" else "CUSTOM",
                variant = LightTextVariant.Detail,
                lighten = true,
                modifier = Modifier.padding(bottom = 0.25f.gridUnitsAsDp()),
            )
        }
        Spacer(modifier = Modifier.height(0.35f.gridUnitsAsDp()))
        TrackBar(fraction)
        Spacer(modifier = Modifier.height(0.3f.gridUnitsAsDp()))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (target != null) {
                LightIcon(icon = LightIcons.ALARM, size = 0.75f)
                Spacer(modifier = Modifier.width(0.25f.gridUnitsAsDp()))
                LightText(
                    text = "EATS AT ${Format.clockTime(target)}",
                    variant = LightTextVariant.Detail,
                )
            } else {
                LightText(
                    text = "NO TARGET WINDOW",
                    variant = LightTextVariant.Detail,
                    lighten = true,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            LightText(
                text = "TAP TO END",
                variant = LightTextVariant.Detail,
                lighten = true,
            )
        }
    }
}

@Composable
private fun MicronutrientsSection(micros: List<NutrientStatus>, tracked: Int) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            icon = LightIcons.STAR,
            label = "MICRONUTRIENTS · $tracked OF ${Nutrients.microDefinitions.size} TRACKED",
        )
        Spacer(modifier = Modifier.height(0.25f.gridUnitsAsDp()))
        micros.forEachIndexed { index, status ->
            if (index > 0) Spacer(modifier = Modifier.height(0.15f.gridUnitsAsDp()))
            MicronutrientRow(status)
        }
    }
}

@Composable
private fun MicronutrientRow(status: NutrientStatus) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            LightText(
                text = status.definition.label.uppercase(Locale.US),
                variant = LightTextVariant.Detail,
                lighten = true,
                maxLines = 1,
                modifier = Modifier.weight(1.2f),
            )
            LightText(
                text = Format.microValue(status),
                variant = LightTextVariant.Copy,
                align = TextAlign.End,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            LightText(
                text = Format.percent(status),
                variant = LightTextVariant.Detail,
                align = TextAlign.End,
                lighten = true,
                maxLines = 1,
                modifier = Modifier.width(2.5f.gridUnitsAsDp()),
            )
        }
        Spacer(modifier = Modifier.height(0.15f.gridUnitsAsDp()))
        TrackBar(status.percentOfDailyValue?.let { (it / 100.0).coerceIn(0.0, 1.0).toFloat() })
    }
}

@Composable
private fun WeekSection(points: List<SparkPoint>, goalKcal: Double, today: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(glyph = Glyph.TREND, label = "LAST 7 DAYS")
        Spacer(modifier = Modifier.height(0.5f.gridUnitsAsDp()))
        SparklineChart(points = points, goalKcal = goalKcal, today = today)
        Spacer(modifier = Modifier.height(0.3f.gridUnitsAsDp()))
        Row(modifier = Modifier.fillMaxWidth()) {
            LightText(
                text = if (goalKcal > 0.0) "GOAL ${Format.integer(goalKcal)}" else "NO GOAL",
                variant = LightTextVariant.Detail,
                lighten = true,
            )
            Spacer(modifier = Modifier.weight(1f))
            LightText(
                text = "${points.count { it.kcal != null }} OF 7 DAYS",
                variant = LightTextVariant.Detail,
                lighten = true,
            )
        }
    }
}

/** "16:8" for the preset hour count; anything outside a day has no fixed window. */
private fun windowLabel(hours: Int): String =
    if (hours in 1 until 24) "$hours:${24 - hours}" else "CUSTOM"
