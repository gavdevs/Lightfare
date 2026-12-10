package dev.loosewire.lightfare.ui

import android.view.KeyEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SealedLightContext
import com.thelightphone.sdk.SimpleLightScreen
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
import dev.loosewire.lightfare.domain.DayLedger
import dev.loosewire.lightfare.domain.DayTotals
import dev.loosewire.lightfare.domain.Fasting
import dev.loosewire.lightfare.domain.Gauge
import dev.loosewire.lightfare.domain.GaugeReading
import dev.loosewire.lightfare.domain.HomeSection
import dev.loosewire.lightfare.domain.MacroShade
import dev.loosewire.lightfare.domain.Macros
import dev.loosewire.lightfare.domain.NutrientAmounts
import dev.loosewire.lightfare.domain.NutrientStatus
import dev.loosewire.lightfare.domain.Nutrients
import dev.loosewire.lightfare.domain.SparkPoint
import dev.loosewire.lightfare.domain.Sparkline
import dev.loosewire.lightfare.domain.Units
import dev.loosewire.lightfare.domain.Water
import dev.loosewire.lightfare.domain.WaterBlock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale

/** The optical wheel sends two key notches per detent a thumb feels. */
private const val NOTCHES_PER_STEP = 2

data class HomeState(
    val loaded: Boolean = false,
    val today: String = DayKey.today(),
    val totals: NutrientAmounts = NutrientAmounts(),
    val targets: DailyTargets? = null,
    val waterMl: Double = 0.0,
    val waterGoalMl: Double = 2500.0,
    val waterContainerMl: Double = Water.DEFAULT_CONTAINER_ML,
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
    private val waterWrites = Mutex()

    /** Sensor notches banked until a full detent; the Pixart sensor emits two per detent. */
    private var wheelNotches = 0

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

    /** One wheel notch; a detent (two notches) moves the total by one container. */
    fun wheelNotch(direction: Int) {
        wheelNotches += direction
        while (wheelNotches >= NOTCHES_PER_STEP) {
            wheelNotches -= NOTCHES_PER_STEP
            stepWater(1)
        }
        while (wheelNotches <= -NOTCHES_PER_STEP) {
            wheelNotches += NOTCHES_PER_STEP
            stepWater(-1)
        }
    }

    fun stepWater(direction: Int) {
        val current = _state.value
        setWaterTotal(Water.step(current.waterMl, current.waterContainerMl, direction))
    }

    /** Selecting a glyph jumps straight to that container count. */
    fun jumpWater(glyphIndex: Int) {
        val current = _state.value
        setWaterTotal(Water.jump(current.waterContainerMl, glyphIndex))
    }

    /** The glyph row and the number follow the wheel immediately, then the write persists. */
    private fun setWaterTotal(millilitres: Double) {
        val current = _state.value
        val value = millilitres.coerceAtLeast(0.0)
        if (value == current.waterMl) return
        _state.value = current.copy(waterMl = value)
        viewModelScope.launch {
            val written = runCatching {
                waterWrites.withLock {
                    withContext(Dispatchers.IO) {
                        repository.setWaterTotal(current.today, value)
                    }
                }
            }
            if (written.isFailure) refresh()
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
        val ledger = DayLedger(dayEntries.map { it.amounts() })
        return HomeState(
            loaded = true,
            today = today,
            totals = ledger.totals,
            targets = repository.targets(),
            waterMl = repository.waterMillilitres(today),
            waterGoalMl = settings.waterGoalMl,
            waterContainerMl = settings.waterContainerMl,
            unitSystem = settings.unitSystem(),
            activeFastStart = active?.takeIf { it.endMillis == null }?.startMillis,
            fastingEnabled = settings.fastingEnabled,
            fastPresetHours = active?.presetHours ?: settings.fastingPresetHours,
            weekKcal = repository.kcalByDay(Sparkline.datesEnding(today)),
            hasEntries = ledger.hasEntries,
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
                    rightButton = LightBarButton.LightIcon(
                        icon = LightIcons.SETTINGS,
                        contentDescription = "Settings",
                        onClick = {
                            navigateTo(
                                { SettingsScreen(it, PanelHistory.ROOT.push(Panel.SETTINGS)) },
                            ) {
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
                        onWaterJump = viewModel::jumpWater,
                        onWaterCustom = ::openWaterCustom,
                        onFast = viewModel::toggleFast,
                        onFastWindow = ::openFastWindow,
                        modifier = Modifier.weight(1f),
                    )
                }

                Footer(
                    history = PanelHistory.ROOT,
                    // Home is the root: the left slot is the Home marker, with no panel behind it.
                    onBack = null,
                    onAdd = {
                        navigateTo(
                            {
                                AddScreen(
                                    it,
                                    state.today,
                                    null,
                                    PanelHistory.ROOT.push(Panel.ADD),
                                )
                            },
                        ) { viewModel.refresh() }
                    },
                    onDiary = {
                        navigateTo(
                            {
                                DiaryScreen(
                                    it,
                                    state.today,
                                    PanelHistory.ROOT.push(Panel.DIARY),
                                )
                            },
                        ) { viewModel.refresh() }
                    },
                )
            }
        }
    }

    /**
     * The wheel is this screen's water scrubber: one detent changes the total by one container.
     * WHEEL_CLICK is the wheel held in, which opens the custom amount instead.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val wheel = WheelKeys.of(event) ?: return super.onKeyDown(keyCode, event)
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (wheel) {
                WheelKey.UP -> viewModel.wheelNotch(1)
                WheelKey.DOWN -> viewModel.wheelNotch(-1)
                WheelKey.CLICK -> openWaterCustom()
            }
        }
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        if (WheelKeys.of(event) != null) true else super.onKeyUp(keyCode, event)

    private fun openWaterCustom() {
        val today = viewModel.state.value.today
        navigateTo(
            { WaterCustomScreen(it, today, PanelHistory.ROOT.push(Panel.WATER)) },
        ) { viewModel.refresh() }
    }

    /** The window picker: presets, a custom length, and the alarm the fast ends with. */
    private fun openFastWindow() {
        navigateTo(
            { FastScreen(it, PanelHistory.ROOT.push(Panel.FAST)) },
        ) { viewModel.refresh() }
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
    onWaterJump: (Int) -> Unit,
    onWaterCustom: () -> Unit,
    onFast: () -> Unit,
    onFastWindow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val targets = state.targets
    val goalKcal = targets?.kcal ?: 0.0
    val consumed = state.totals.energyKcal ?: if (state.hasEntries) null else 0.0
    val remaining = consumed?.let { goalKcal - it }
    val rail = Gauge.of(consumed, goalKcal)
    val micros = Nutrients.rankedMicros(state.totals)
    val week = Sparkline.week(state.today, state.weekKcal)

    LightScrollView(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
        scrollBarPosition = LightScrollBarPosition.None,
    ) {
        HomeSection.order(state.fastingEnabled).forEachIndexed { index, section ->
            if (index > 0) SectionDivider()
            when (section) {
                HomeSection.REMAINING -> RemainingSection(
                    today = state.today,
                    remainingKcal = remaining,
                    consumedKcal = consumed,
                    goalKcal = goalKcal,
                    rail = rail,
                )

                HomeSection.MACROS -> MacrosSection(state.totals, targets)
                HomeSection.WATER -> WaterSection(
                    waterMl = state.waterMl,
                    goalMl = state.waterGoalMl,
                    containerMl = state.waterContainerMl,
                    unitSystem = state.unitSystem,
                    onJump = onWaterJump,
                    onCustom = onWaterCustom,
                )

                HomeSection.FASTING -> FastingSection(
                    start = state.activeFastStart,
                    presetHours = state.fastPresetHours,
                    onFast = onFast,
                    onWindow = onFastWindow,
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
    rail: GaugeReading?,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(label = "TODAY · ${DayKey.shortLabel(today)}")
        Spacer(modifier = Modifier.height(0.4f.gridUnitsAsDp()))
        Row(verticalAlignment = Alignment.Bottom) {
            LightText(
                text = remainingKcal?.let { Format.integer(it) } ?: "unknown",
                variant = LightTextVariant.Heading,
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
        // Two grid units above and below: the rail is data, never a rule between sections.
        Spacer(modifier = Modifier.height(2f.gridUnitsAsDp()))
        Rail(
            heightUnits = 1f,
            fill = rail?.fill,
            goalTick = rail?.ceiling,
        )
        Spacer(modifier = Modifier.height(2f.gridUnitsAsDp()))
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
    val shares = Macros.energyShares(totals.proteinG, totals.carbohydrateG, totals.fatG)
    val ceiling = targets?.netCarbCeilingG
    val netCarbs = totals.netCarbsG
    val gauge = Gauge.of(netCarbs, ceiling)
    val netCarbAmount = netCarbs?.let { "${Format.grams(it)} G" } ?: "UNKNOWN"
    val netCarbState = when (DayTotals.underNetCarbCeiling(netCarbs, ceiling)) {
        true -> " · UNDER ${Format.grams(ceiling)} G"
        false -> " · OVER ${Format.grams(ceiling)} G"
        null -> ""
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(label = "MACROS")
        Spacer(modifier = Modifier.height(0.4f.gridUnitsAsDp()))
        // Stacked, one macro a line. Three pairs across the width only fitted by shrinking the
        // type to Superfine, and each macro's amount is the number people actually read.
        MacroLine(MacroShade.PROTEIN, "PROTEIN", totals.proteinG, targets?.proteinG)
        Spacer(modifier = Modifier.height(0.25f.gridUnitsAsDp()))
        MacroLine(MacroShade.CARBOHYDRATE, "CARBS", totals.carbohydrateG, targets?.carbohydrateG)
        Spacer(modifier = Modifier.height(0.25f.gridUnitsAsDp()))
        MacroLine(MacroShade.FAT, "FAT", totals.fatG, targets?.fatG)
        Spacer(modifier = Modifier.height(0.6f.gridUnitsAsDp()))
        MacroEnergyBar(shares)
        Spacer(modifier = Modifier.height(0.25f.gridUnitsAsDp()))
        // The percentages answer "where did my macro energy come from", not "how much of the day
        // did I eat": say so, or the bar is three numbers with no referent.
        LightText(
            text = "SHARE OF MACRO ENERGY",
            variant = LightTextVariant.Detail,
            lighten = true,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(0.6f.gridUnitsAsDp()))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LightText(
                text = "NET CARBS $netCarbAmount$netCarbState",
                variant = LightTextVariant.Detail,
                lighten = true,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            if (gauge != null) {
                Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
                Rail(
                    heightUnits = 0.8f,
                    fill = gauge.fill,
                    goalTick = gauge.ceiling,
                    modifier = Modifier.weight(0.6f),
                )
            }
        }
    }
}

/** One macro on its own line: the bar's shade, its name, its amount, and its target. */
@Composable
private fun MacroLine(
    shade: MacroShade,
    label: String,
    amount: Double?,
    target: Double?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(0.6f.gridUnitsAsDp())
                .background(shade.contentColor()),
        )
        Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
        LightText(
            text = label,
            variant = LightTextVariant.Detail,
            lighten = true,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        LightText(
            text = Format.grams(amount),
            variant = LightTextVariant.Paragraph,
            maxLines = 1,
        )
        LightText(
            text = if (target != null) " / ${Format.grams(target)} G" else " G",
            variant = LightTextVariant.Detail,
            lighten = true,
            maxLines = 1,
        )
    }
}

@Composable
private fun WaterSection(
    waterMl: Double,
    goalMl: Double,
    containerMl: Double,
    unitSystem: Units.UnitSystem,
    onJump: (Int) -> Unit,
    onCustom: () -> Unit,
) {
    val scale = Water.scale(waterMl, goalMl, containerMl)
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            label = "WATER",
            trailing = {
                LightText(
                    text = Units.formatVolume(waterMl, unitSystem),
                    variant = LightTextVariant.Paragraph,
                    maxLines = 1,
                )
                LightText(
                    text = " / ${Units.formatVolume(goalMl, unitSystem)}",
                    variant = LightTextVariant.Detail,
                    lighten = true,
                    maxLines = 1,
                )
            },
        )
        Spacer(modifier = Modifier.height(0.4f.gridUnitsAsDp()))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                scale.blocks.forEachIndexed { index, block ->
                    GlassGlyph(
                        block = block,
                        selected = scale.cursor == index,
                        description = Water.glyphDescription(index, scale.containerMl, unitSystem),
                        onClick = { onJump(index) },
                        onLongClick = onCustom,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (scale.overflow > 0) {
                Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
                LightText(
                    text = "+${scale.overflow}",
                    variant = LightTextVariant.Copy,
                    maxLines = 1,
                )
            }
        }
        Spacer(modifier = Modifier.height(0.45f.gridUnitsAsDp()))
        // A row of identical glasses says nothing about what it counts. Name the container, the
        // count and both gestures under it; a number over a goal stays the headline.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LightText(
                text = "${scale.blocks.size} × ${Units.formatVolume(containerMl, unitSystem)} · " +
                    "TAP SETS · WHEEL ADDS",
                variant = LightTextVariant.Detail,
                lighten = true,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            LightText(
                text = "CUSTOM",
                variant = LightTextVariant.Detail,
                modifier = Modifier
                    .lightClickable(onClick = onCustom)
                    .semantics { contentDescription = Water.CUSTOM_HOLD_DESCRIPTION }
                    .padding(start = 0.5f.gridUnitsAsDp()),
            )
        }
    }
}

/**
 * One container. Empty is a 1 dp outline, a full glass is solid, and a partial glass keeps its
 * fraction visibly grey instead of rounding to full or empty. The cursor marks the current glass.
 */
@Composable
private fun GlassGlyph(
    block: WaterBlock,
    selected: Boolean,
    description: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LightThemeTokens.colors
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .semantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.1f.gridUnitsAsDp()),
        ) {
            drawGlass(block.fill, colors.content, colors.contentSecondary)
        }
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (selected) colors.content else Color.Transparent),
        )
    }
}

private fun DrawScope.drawGlass(fill: Float, content: Color, secondary: Color) {
    val width = size.width
    val height = size.height
    val path = Path().apply {
        moveTo(width * 0.08f, height * 0.05f)
        lineTo(width * 0.92f, height * 0.05f)
        lineTo(width * 0.72f, height * 0.95f)
        quadraticTo(width * 0.5f, height * 1.0f, width * 0.28f, height * 0.95f)
        close()
    }
    if (fill > 0f) {
        clipPath(path) {
            drawRect(
                color = if (fill >= 1f) content else secondary,
                topLeft = Offset(0f, height * (1f - fill.coerceIn(0f, 1f))),
                size = Size(width, height * fill.coerceIn(0f, 1f)),
            )
        }
    }
    drawPath(
        path = path,
        color = if (fill >= 1f) content else secondary,
        style = Stroke(width = 1.dp.toPx()),
    )
}

@Composable
private fun FastingSection(
    start: Long?,
    presetHours: Int,
    onFast: () -> Unit,
    onWindow: () -> Unit,
) {
    if (start == null) {
        FastingIdle(presetHours = presetHours, onFast = onFast, onWindow = onWindow)
    } else {
        FastingActive(start = start, presetHours = presetHours, onFast = onFast, onWindow = onWindow)
    }
}

/**
 * The fast is a button, not a caption: a two-unit row carrying the alarm it will set, the window
 * it runs, and the word START. The window keeps its own action so changing it never starts a fast,
 * and the alarm is why this lives on home at all — it tells you when the window opens.
 */
@Composable
private fun FastingIdle(presetHours: Int, onFast: () -> Unit, onWindow: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            label = "FASTING",
            trailing = {
                LightText(
                    text = "CHANGE WINDOW",
                    variant = LightTextVariant.Detail,
                    modifier = Modifier
                        .lightClickable(onClick = onWindow)
                        .padding(start = 0.5f.gridUnitsAsDp()),
                )
            },
        )
        Spacer(modifier = Modifier.height(0.4f.gridUnitsAsDp()))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 2.5f.gridUnitsAsDp())
                .border(1.dp, LightThemeTokens.colors.contentSecondary)
                .lightClickable(onClick = onFast)
                .padding(horizontal = 0.5f.gridUnitsAsDp())
                .semantics {
                    contentDescription = "Start a ${windowLabel(presetHours)} fast, with the alarm at the end"
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LightIcon(icon = LightIcons.ALARM, size = 1f)
            Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
            LightText(
                text = "START ${windowLabel(presetHours)} FAST",
                variant = LightTextVariant.Button,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun FastingActive(start: Long, presetHours: Int, onFast: () -> Unit, onWindow: () -> Unit) {
    val now = rememberNow()
    val elapsed = Fasting.elapsedMillis(start, null, now)
    val target = Fasting.targetEndMillis(start, presetHours)
    val met = Fasting.isTargetMet(start, presetHours, now) == true

    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            label = if (met) "FAST COMPLETE" else "FASTING",
            trailing = {
                LightText(
                    text = "CHANGE WINDOW",
                    variant = LightTextVariant.Detail,
                    modifier = Modifier
                        .lightClickable(onClick = onWindow)
                        .padding(start = 0.5f.gridUnitsAsDp()),
                )
            },
        )
        Spacer(modifier = Modifier.height(0.4f.gridUnitsAsDp()))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 2.5f.gridUnitsAsDp())
                .border(1.dp, LightThemeTokens.colors.contentSecondary)
                .lightClickable(onClick = onFast)
                .padding(horizontal = 0.5f.gridUnitsAsDp())
                .semantics { contentDescription = "End the fast" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LightIcon(icon = LightIcons.ALARM, size = 1f)
            Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
            LightText(
                text = Fasting.formatElapsed(elapsed),
                variant = LightTextVariant.Button,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
            LightText(
                text = buildString {
                    if (presetHours > 0) append("OF ${presetHours}H · ")
                    if (target != null) append("EATS ${Format.clockTime(target)} · ")
                    append("TAP TO END")
                },
                variant = LightTextVariant.Detail,
                lighten = true,
                maxLines = 2,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MicronutrientsSection(micros: List<NutrientStatus>, tracked: Int) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(label = "MICRONUTRIENTS · $tracked OF ${Nutrients.microDefinitions.size} TRACKED")
        Spacer(modifier = Modifier.height(0.4f.gridUnitsAsDp()))
        micros.take(3).forEachIndexed { index, status ->
            if (index > 0) Spacer(modifier = Modifier.height(0.35f.gridUnitsAsDp()))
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
                variant = LightTextVariant.Detail,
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
        Spacer(modifier = Modifier.height(0.05f.gridUnitsAsDp()))
        TrackBar(status.percentOfDailyValue?.let { (it / 100.0).coerceIn(0.0, 1.0).toFloat() })
    }
}

@Composable
private fun WeekSection(points: List<SparkPoint>, goalKcal: Double, today: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(label = "LAST 7 DAYS")
        Spacer(modifier = Modifier.height(0.6f.gridUnitsAsDp()))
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
