package dev.loosewire.lightfare.ui

import android.view.KeyEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeColors
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import dev.loosewire.lightfare.data.Databases
import dev.loosewire.lightfare.data.DiaryRepository
import dev.loosewire.lightfare.data.amounts
import dev.loosewire.lightfare.data.unitSystem
import dev.loosewire.lightfare.domain.DailyTargets
import dev.loosewire.lightfare.domain.DayKey
import dev.loosewire.lightfare.domain.DayLedger
import dev.loosewire.lightfare.domain.DayTotals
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
import dev.loosewire.lightfare.domain.SyncForeground
import dev.loosewire.lightfare.domain.SyncGate
import dev.loosewire.lightfare.domain.Units
import dev.loosewire.lightfare.domain.Water
import dev.loosewire.lightfare.domain.WaterBlock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale

data class HomeState(
    val loaded: Boolean = false,
    val today: String = DayKey.today(),
    val totals: NutrientAmounts = NutrientAmounts(),
    val targets: DailyTargets? = null,
    val waterMl: Double = 0.0,
    val waterGoalMl: Double = 2500.0,
    val waterContainerMl: Double = Water.DEFAULT_CONTAINER_ML,
    val unitSystem: Units.UnitSystem = Units.UnitSystem.METRIC,
    val weekKcal: Map<String, Double?> = emptyMap(),
    val hasEntries: Boolean = false,
    val targetsFromServer: Boolean = false,
    val error: String? = null,
)

class HomeViewModel(private val repository: DiaryRepository) : LightViewModel<Unit>() {
    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state.asStateFlow()
    private var generation = 0
    private val waterWrites = Mutex()
    private var syncJob: Job? = null

    /** Sensor notches banked until a full detent; the Pixart sensor emits two per detent. */
    private var wheelNotches = 0

    init {
        refresh()
    }

    override fun onScreenShow(screen: SimpleLightScreen<Unit>) {
        refresh()
        syncIfDue()
    }

    override fun onAppPause() {
        syncJob?.cancel()
        syncJob = null
    }

    /**
     * The same single foreground attempt Settings runs. Both share the process debounce, so
     * opening one then the other in the same minute issues one request, not two.
     */
    private fun syncIfDue() {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            val now = System.currentTimeMillis()
            val gate = withContext(Dispatchers.IO) {
                val config = repository.config()
                Gate(
                    enabled = config.enabled,
                    hasOrigin = config.origin != null,
                    pending = repository.pendingCount(),
                    lastAttemptAt = repository.syncLastAttemptAt(),
                )
            }
            if (!SyncGate.shouldAttempt(gate.enabled, gate.hasOrigin, gate.pending, gate.lastAttemptAt, now)) {
                return@launch
            }
            if (!SyncGate.shouldStartAfterRecentAttempt(gate.lastAttemptAt, now)) return@launch
            if (!SyncForeground.start(now)) return@launch
            try {
                withContext(Dispatchers.IO) { repository.syncEngine().run() }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // The queue and its row text are the report; home stays readable either way.
            }
            refresh()
        }
    }

    private data class Gate(
        val enabled: Boolean,
        val hasOrigin: Boolean,
        val pending: Int,
        val lastAttemptAt: Long?,
    )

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
        while (wheelNotches >= WHEEL_NOTCHES_PER_STEP) {
            wheelNotches -= WHEEL_NOTCHES_PER_STEP
            stepWater(1)
        }
        while (wheelNotches <= -WHEEL_NOTCHES_PER_STEP) {
            wheelNotches += WHEEL_NOTCHES_PER_STEP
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

    private suspend fun load(): HomeState {
        val settings = repository.settings()
        val today = repository.today()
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
            weekKcal = repository.kcalByDay(Sparkline.datesEnding(today)),
            hasEntries = ledger.hasEntries,
            targetsFromServer = repository.syncTargetsFromServer(),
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
                // Home is the root: no back at the left and no control at the right. Settings is
                // the footer's fifth slot on every panel, so a gear here would draw it twice.
                LightTopBar(center = LightTopBarCenter.Text("LIGHTFARE"))

                if (!state.loaded) {
                    LoadingPane(modifier = Modifier.weight(1f))
                } else {
                    HomePanel(
                        state = state,
                        onWaterJump = viewModel::jumpWater,
                        onWaterCustom = ::openWaterCustom,
                        onDiary = ::openDiary,
                        modifier = Modifier.weight(1f),
                    )
                }

                Footer(
                    panel = Panel.HOME,
                    onOpen = { openPanel(it, Panel.HOME, PanelHistory.ROOT) },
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

    /** The day block is the way in: today's diary, rooted, and back returns here. */
    private fun openDiary() {
        val door = diaryDoor()
        navigateTo({ DiaryScreen(it, door.date, door.history) }) { viewModel.refresh() }
    }

    private fun openWaterCustom() {
        val today = viewModel.state.value.today
        navigateTo(
            { WaterCustomScreen(it, today, PanelHistory.ROOT.push(Panel.WATER)) },
        ) { viewModel.refresh() }
    }

    @Composable
    private fun LoadingPane(modifier: Modifier = Modifier) {
        Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            RoleText("READING THE DIARY", role = Role.BODY, lighten = true)
        }
    }
}

@Composable
private fun HomePanel(
    state: HomeState,
    onWaterJump: (Int) -> Unit,
    onWaterCustom: () -> Unit,
    onDiary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val targets = state.targets
    val goalKcal = targets?.kcal ?: 0.0
    val consumed = state.totals.energyKcal ?: if (state.hasEntries) null else 0.0
    val remaining = consumed?.let { goalKcal - it }
    val rail = Gauge.of(consumed, goalKcal)
    val micros = Nutrients.rankedMicros(state.totals)
    val week = Sparkline.week(state.today, state.weekKcal)

    FareScroll(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
    ) {
        HomeSection.ORDER.forEachIndexed { index, section ->
            if (index > 0) SectionDivider()
            when (section) {
                HomeSection.REMAINING -> RemainingSection(
                    today = state.today,
                    remainingKcal = remaining,
                    consumedKcal = consumed,
                    goalKcal = goalKcal,
                    rail = rail,
                    targetsFromServer = state.targetsFromServer,
                    onOpen = onDiary,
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
            RoleText(
                text = it.uppercase(Locale.US),
                role = Role.BODY,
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
    targetsFromServer: Boolean,
    onOpen: () -> Unit,
) {
    // The block draws exactly as before; only its touch makes it the diary's door.
    Column(modifier = Modifier.fillMaxWidth().lightClickable(onClick = onOpen)) {
        SectionHeader(glyph = Glyph.FLAME, label = "TODAY · ${DayKey.shortLabel(today)}")
        Spacer(modifier = Modifier.height(0.4f.gridUnitsAsDp()))
        Row(verticalAlignment = Alignment.Bottom) {
            RoleText(
                text = remainingKcal?.let { Format.integer(it) } ?: "unknown",
                role = Role.HERO,
                figures = true,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.width(0.5f.gridUnitsAsDp()))
            RoleText(
                text = "KCAL LEFT",
                role = Role.BODY,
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
            RoleText(
                text = consumedKcal?.let { "${Format.integer(it)} IN" } ?: "INTAKE UNKNOWN",
                role = Role.BODY,
                lighten = true,
                figures = true,
            )
            Spacer(modifier = Modifier.weight(1f))
            RoleText(
                text = if (goalKcal > 0.0) "OF ${Format.integer(goalKcal)} KCAL" else "NO GOAL",
                role = Role.BODY,
                lighten = true,
                figures = true,
            )
        }
        if (targetsFromServer) {
            Spacer(modifier = Modifier.height(0.4f.gridUnitsAsDp()))
            Kicker("TARGETS FROM SERVER")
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
        SectionHeader(glyph = Glyph.LEAF, label = "MACROS")
        Spacer(modifier = Modifier.height(0.4f.gridUnitsAsDp()))
        // Stacked, one macro a line. Three pairs across the width only fitted by shrinking the
        // type to Superfine, and each macro's amount is the number people actually read.
        MacroLine(MacroShade.PROTEIN, "PROTEIN", totals.proteinG, targets?.proteinG)
        Spacer(modifier = Modifier.height(0.6f.gridUnitsAsDp()))
        MacroLine(MacroShade.CARBOHYDRATE, "CARBS", totals.carbohydrateG, targets?.carbohydrateG)
        Spacer(modifier = Modifier.height(0.6f.gridUnitsAsDp()))
        MacroLine(MacroShade.FAT, "FAT", totals.fatG, targets?.fatG)
        // The bar takes its own air below the last macro row: at rest it crowded the fat amount,
        // so the gap is a unit and a half; what follows the bar keeps its two units.
        Spacer(modifier = Modifier.height(1.5f.gridUnitsAsDp()))
        MacroEnergyBar(shares)
        Spacer(modifier = Modifier.height(2f.gridUnitsAsDp()))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoleText(
                text = "NET CARBS $netCarbAmount$netCarbState",
                role = Role.BODY,
                lighten = true,
                figures = true,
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
        RoleText(
            text = label,
            role = Role.BODY,
            lighten = true,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        RoleText(
            text = Format.grams(amount),
            role = Role.BODY,
            figures = true,
            maxLines = 1,
        )
        RoleText(
            text = if (target != null) " / ${Format.grams(target)} G" else " G",
            role = Role.BODY,
            lighten = true,
            figures = true,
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
            glyph = Glyph.DROP,
            label = "WATER",
            trailing = {
                RoleText(
                    text = Units.formatVolume(waterMl, unitSystem),
                    role = Role.BODY,
                    figures = true,
                    maxLines = 1,
                )
                RoleText(
                    text = " / ${Units.formatVolume(goalMl, unitSystem)}",
                    role = Role.BODY,
                    lighten = true,
                    figures = true,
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
                RoleText(
                    text = "+${scale.overflow}",
                    role = Role.BODY,
                    figures = true,
                    maxLines = 1,
                )
            }
        }
        Spacer(modifier = Modifier.height(0.6f.gridUnitsAsDp()))
        // A row of identical glasses says nothing about what it counts. Name the container, the
        // count and both gestures under it; a number over a goal stays the headline.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoleText(
                text = "${scale.blocks.size} × ${Units.formatVolume(containerMl, unitSystem)} · " +
                    "TAP SETS · WHEEL ADDS",
                role = Role.BODY,
                lighten = true,
                figures = true,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            RoleText(
                text = "CUSTOM",
                role = Role.ITEM,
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
private fun MicronutrientsSection(micros: List<NutrientStatus>, tracked: Int) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            glyph = Glyph.STAR,
            label = "MICRONUTRIENTS · $tracked OF ${Nutrients.microDefinitions.size} TRACKED",
        )
        // More air than the macro block: each row is its own read, and the list scrolls.
        Spacer(modifier = Modifier.height(0.6f.gridUnitsAsDp()))
        micros.forEachIndexed { index, status ->
            if (index > 0) Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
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
            RoleText(
                text = status.definition.label.uppercase(Locale.US),
                role = Role.BODY,
                lighten = true,
                maxLines = 1,
                modifier = Modifier.weight(1.2f),
            )
            RoleText(
                text = Format.microValue(status),
                role = Role.BODY,
                figures = true,
                align = TextAlign.End,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            RoleText(
                text = Format.percent(status),
                role = Role.BODY,
                align = TextAlign.End,
                lighten = true,
                figures = true,
                maxLines = 1,
                modifier = Modifier.width(4f.gridUnitsAsDp()),
            )
        }
        Spacer(modifier = Modifier.height(0.05f.gridUnitsAsDp()))
        TrackBar(status.percentOfDailyValue?.let { (it / 100.0).coerceIn(0.0, 1.0).toFloat() })
    }
}

@Composable
private fun WeekSection(points: List<SparkPoint>, goalKcal: Double, today: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(glyph = Glyph.WEEK, label = "LAST 7 DAYS")
        Spacer(modifier = Modifier.height(0.4f.gridUnitsAsDp()))
        SparklineChart(points = points, goalKcal = goalKcal, today = today)
        Spacer(modifier = Modifier.height(0.6f.gridUnitsAsDp()))
        Row(modifier = Modifier.fillMaxWidth()) {
            RoleText(
                text = if (goalKcal > 0.0) "GOAL ${Format.integer(goalKcal)}" else "NO GOAL",
                role = Role.BODY,
                lighten = true,
                figures = true,
            )
            Spacer(modifier = Modifier.weight(1f))
            RoleText(
                text = "${points.count { it.kcal != null }} OF 7 DAYS",
                role = Role.BODY,
                lighten = true,
                figures = true,
            )
        }
    }
}
