package dev.loosewire.lightfare.ui

import android.Manifest
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import com.thelightphone.sdk.rememberPermissionRequestLauncher
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeColors
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import dev.loosewire.lightfare.data.BackupCodec
import dev.loosewire.lightfare.data.BackupFiles
import dev.loosewire.lightfare.data.BackupRepository
import dev.loosewire.lightfare.data.Databases
import dev.loosewire.lightfare.data.DiaryRepository
import dev.loosewire.lightfare.data.FastAlerts
import dev.loosewire.lightfare.data.LightFastAlertSink
import dev.loosewire.lightfare.data.ImportCounts
import dev.loosewire.lightfare.data.ImportPreview
import dev.loosewire.lightfare.data.SettingsDefaults
import dev.loosewire.lightfare.data.SettingsEntity
import dev.loosewire.lightfare.data.bodyStats
import dev.loosewire.lightfare.data.defaultEntryUnit
import dev.loosewire.lightfare.data.dietPreset
import dev.loosewire.lightfare.data.unitSystem
import dev.loosewire.lightfare.domain.ActivityLevel
import dev.loosewire.lightfare.domain.ChoiceSet
import dev.loosewire.lightfare.domain.Choices
import dev.loosewire.lightfare.domain.DailyTargets
import dev.loosewire.lightfare.domain.DayKey
import dev.loosewire.lightfare.domain.DietPreset
import dev.loosewire.lightfare.domain.FastingPreset
import dev.loosewire.lightfare.domain.GoalDirection
import dev.loosewire.lightfare.domain.GoalRate
import dev.loosewire.lightfare.domain.ServerOrigin
import dev.loosewire.lightfare.domain.Sex
import dev.loosewire.lightfare.domain.SyncForeground
import dev.loosewire.lightfare.domain.SyncGate
import dev.loosewire.lightfare.domain.SyncTrigger
import dev.loosewire.lightfare.domain.Units
import dev.loosewire.lightfare.domain.Water
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private data class LoadedSettings(
    val settings: SettingsEntity,
    val targets: DailyTargets,
    val files: List<String>,
    val alertsAllowed: Boolean,
    val syncOrigin: String?,
    val syncOn: Boolean,
    val syncTokenSet: Boolean,
    val syncStatus: String,
)

data class SettingsState(
    val loaded: Boolean = false,
    val settings: SettingsEntity = SettingsDefaults.settings,
    val targets: DailyTargets? = null,
    val alertsAllowed: Boolean = false,
    val files: List<String> = emptyList(),
    val confirmClear: Boolean = false,
    val importFile: String? = null,
    val importPreview: ImportPreview? = null,
    /** The Fat Secret disclosure replaced the list: only its TURN ON stores the setting. */
    val disclosureOpen: Boolean = false,
    val syncOrigin: String? = null,
    val syncOn: Boolean = false,
    val syncTokenSet: Boolean = false,
    val syncStatus: String = "OFF",
    val syncBusy: Boolean = false,
    /** The self-hosted sync disclosure; it closes before the Fat Secret one on back. */
    val syncDisclosureOpen: Boolean = false,
    val message: String? = null,
    val error: String? = null,
)

class SettingsViewModel(
    private val diary: DiaryRepository,
    private val backup: BackupRepository,
    private val files: BackupFiles,
) : LightViewModel<Unit>() {
    private val _state = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = _state.asStateFlow()

    init {
        refresh()
    }

    private var syncJob: Job? = null

    override fun onScreenShow(screen: SimpleLightScreen<Unit>) {
        refresh()
        syncIfDue()
    }

    override fun onAppPause() {
        syncJob?.cancel()
        syncJob = null
        _state.update { it.copy(syncBusy = false) }
    }

    fun refresh() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val config = diary.config()
                    LoadedSettings(
                        settings = diary.settings(),
                        targets = diary.targets(),
                        files = files.list(),
                        alertsAllowed = diary.alertsAvailable(),
                        syncOrigin = config.origin,
                        syncOn = config.enabled,
                        syncTokenSet = config.token != null,
                        syncStatus = diary.syncStatusLine(System.currentTimeMillis()),
                    )
                }
            }
            result.onSuccess { loaded ->
                _state.update {
                    it.copy(
                        loaded = true,
                        settings = loaded.settings,
                        targets = loaded.targets,
                        alertsAllowed = loaded.alertsAllowed,
                        files = loaded.files,
                        syncOrigin = loaded.syncOrigin,
                        syncOn = loaded.syncOn,
                        syncTokenSet = loaded.syncTokenSet,
                        syncStatus = loaded.syncStatus,
                        error = null,
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(loaded = true, error = error.message ?: "Could not read settings")
                }
            }
        }
    }

    /**
     * The section's only setters. Normalisation happens before anything is stored: a refusal
     * changes no row and the exact message is the one line the entry screen shows.
     */
    fun saveSyncOrigin(raw: String) {
        val origin = try {
            ServerOrigin.normalize(raw)
        } catch (error: IllegalArgumentException) {
            reportError(error.message ?: "Enter an http:// or https:// server origin.")
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { diary.saveSyncOrigin(origin) }
            }
            result.onSuccess {
                _state.update {
                    it.copy(
                        syncOrigin = origin,
                        syncDisclosureOpen = true,
                        message = null,
                        error = null,
                    )
                }
            }.onFailure { reportError(it.message ?: "Could not save the server origin") }
        }
    }

    fun saveSyncToken(raw: String) {
        val token = raw.trim().ifEmpty { null }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { diary.saveSyncToken(token) }
            }
            result.onSuccess {
                _state.update { it.copy(syncTokenSet = token != null, error = null) }
            }.onFailure { reportError(it.message ?: "Could not save the token") }
        }
    }

    fun openSyncDisclosure() {
        _state.update { it.copy(syncDisclosureOpen = true, message = null, error = null) }
    }

    fun cancelSyncDisclosure() {
        _state.update { it.copy(syncDisclosureOpen = false) }
    }

    fun enableSync() {
        _state.update { it.copy(syncDisclosureOpen = false) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { diary.saveSyncEnabled(true) }
            }
            result.onSuccess {
                _state.update { it.copy(syncOn = true, syncStatus = "ON", error = null) }
            }.onFailure { reportError(it.message ?: "Could not turn sync on") }
        }
    }

    /** Turning it off is immediate and keeps the origin: turning it back on needs no retyping. */
    fun disableSync() {
        syncJob?.cancel()
        syncJob = null
        _state.update { it.copy(syncBusy = false) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { diary.saveSyncEnabled(false) }
            }
            result.onSuccess {
                _state.update { it.copy(syncOn = false, syncStatus = "OFF", error = null) }
            }.onFailure { reportError(it.message ?: "Could not turn sync off") }
        }
    }

    /** The explicit trigger: the contract's whole window, regardless of the foreground hour gate. */
    fun syncNow() {
        if (!_state.value.syncOn) return
        syncJob?.cancel()
        syncJob = viewModelScope.launch { runSync(SyncTrigger.EXPLICIT) }
    }

    private fun syncIfDue() {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            val now = System.currentTimeMillis()
            val gate = withContext(Dispatchers.IO) {
                val config = diary.config()
                SyncGateInput(
                    enabled = config.enabled,
                    hasOrigin = config.origin != null,
                    pending = diary.pendingCount(),
                    lastAttemptAt = diary.syncLastAttemptAt(),
                )
            }
            if (!SyncGate.shouldAttempt(gate.enabled, gate.hasOrigin, gate.pending, gate.lastAttemptAt, now)) {
                return@launch
            }
            if (!SyncGate.shouldStartAfterRecentAttempt(gate.lastAttemptAt, now)) return@launch
            if (!SyncForeground.start(now)) return@launch
            runSync(SyncTrigger.AUTOMATIC)
        }
    }

    private suspend fun runSync(trigger: SyncTrigger) {
        _state.update { it.copy(syncBusy = true) }
        try {
            withContext(Dispatchers.IO) { diary.syncEngine().run(trigger) }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // The failure is already a row text; no dialog, no local rollback.
        } finally {
            _state.update { it.copy(syncBusy = false) }
        }
        refresh()
    }

    private data class SyncGateInput(
        val enabled: Boolean,
        val hasOrigin: Boolean,
        val pending: Int,
        val lastAttemptAt: Long?,
    )

    fun chooseUnitSystem(value: Units.UnitSystem) {
        update { it.copy(unitSystem = value.name) }
    }

    fun chooseDefaultUnit(value: Units.ServingUnit) {
        update { it.copy(defaultUnit = value.name) }
    }

    fun chooseSex(value: Sex) {
        update { it.copy(sex = value.name) }
    }

    fun chooseActivity(value: ActivityLevel) {
        update { it.copy(activity = value.name) }
    }

    fun chooseDietPreset(value: DietPreset) {
        update { it.copy(dietPreset = value.name) }
    }

    fun toggleFastingFeature() {
        update { it.copy(fastingFeatureOn = !it.fastingFeatureOn) }
    }

    fun toggleFasting() {
        update { it.copy(fastingEnabled = !it.fastingEnabled) }
    }

    /**
     * The FAT SECRET SEARCH row: off opens the disclosure and stores nothing; on stores false
     * immediately. Turning it on is deliberately a second press inside the panel.
     */
    fun pressFatSecretRow() {
        if (_state.value.settings.fatSecretEnabled) {
            update { it.copy(fatSecretEnabled = false) }
        } else {
            _state.update { it.copy(disclosureOpen = true, message = null, error = null) }
        }
    }

    fun cancelFatSecretDisclosure() {
        _state.update { it.copy(disclosureOpen = false) }
    }

    /** The panel's only storing control, and the only path from off to on. */
    fun enableFatSecret() {
        _state.update { it.copy(disclosureOpen = false) }
        update { it.copy(fatSecretEnabled = true) }
    }

    fun chooseFastingWindow(hours: Int) {
        update { it.copy(fastingPresetHours = hours) }
    }

    fun setFastingHours(hours: Int) {
        if (hours !in 1..23) return reportError("FASTING WINDOW MUST BE 1-23 HOURS")
        update { it.copy(fastingPresetHours = hours) }
    }

    fun setNetCarbCeilingG(grams: Double) {
        if (grams !in 1.0..200.0) return reportError("NET CARB CEILING MUST BE 1-200 G")
        update { it.copy(netCarbCeilingG = grams) }
    }

    fun clearNetCarbCeiling() {
        update { it.copy(netCarbCeilingG = null) }
    }

    fun chooseGoalDirection(direction: GoalDirection) {
        update { it.copy(goalRateKgPerWeek = GoalRate.directed(it.goalRateKgPerWeek, direction)) }
    }

    /** Only a losing or gaining goal has a rate; MAINTAIN hides the row entirely. */
    fun chooseGoalRateMagnitude(magnitudeKgPerWeek: Double) {
        update {
            val direction = GoalDirection.of(it.goalRateKgPerWeek)
            it.copy(goalRateKgPerWeek = GoalRate.directed(magnitudeKgPerWeek, direction))
        }
    }

    fun setHeightCm(cm: Double) {
        if (cm !in 50.0..300.0) return reportError("HEIGHT MUST BE 50-300 CM")
        update { it.copy(heightCm = cm) }
    }

    fun setGoalWeightKg(kg: Double) {
        if (kg !in 20.0..500.0) return reportError("GOAL WEIGHT MUST BE 20-500 KG")
        update { it.copy(goalWeightKg = kg) }
    }

    fun setAge(years: Int) {
        if (years !in 1..120) return reportError("AGE MUST BE 1-120")
        update { it.copy(age = years) }
    }

    fun setWaterGoalMl(ml: Double) {
        if (ml !in 0.0..10_000.0) return reportError("WATER GOAL MUST BE 0-10 L")
        update { it.copy(waterGoalMl = ml) }
    }

    fun chooseWaterContainer(containerMl: Double) {
        update { it.copy(waterContainerMl = containerMl) }
    }

    fun setWaterContainerMl(ml: Double) {
        if (ml !in 1.0..2000.0) return reportError("CONTAINER MUST BE 1-2000 ML")
        update { it.copy(waterContainerMl = ml) }
    }

    fun reportError(message: String) {
        _state.update { it.copy(error = message, message = null) }
    }

    fun export() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val name = files.write(backup.snapshot())
                    name to files.list()
                }
            }
            result.onSuccess { (name, listed) ->
                _state.update {
                    it.copy(
                        files = listed,
                        message = "EXPORTED $name",
                        error = null,
                    )
                }
            }.onFailure { error ->
                _state.update { it.copy(error = error.message ?: "Could not export data") }
            }
        }
    }

    fun previewImport(name: String) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val text = files.read(name) ?: error("Could not read $name")
                    backup.preview(BackupCodec.decode(text))
                }
            }
            result.onSuccess { preview ->
                _state.update {
                    it.copy(
                        importFile = name,
                        importPreview = preview,
                        confirmClear = false,
                        message = null,
                        error = null,
                    )
                }
            }.onFailure { error ->
                _state.update { it.copy(error = error.message ?: "Could not read the backup") }
            }
        }
    }

    fun cancelImport() {
        _state.update { it.copy(importFile = null, importPreview = null) }
    }

    fun confirmImport() {
        val preview = _state.value.importPreview ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val counts = backup.import(preview.document)
                    Triple(counts, diary.settings(), diary.targets())
                }
            }
            result.onSuccess { (counts, settings, targets) ->
                _state.update {
                    it.copy(
                        settings = settings,
                        targets = targets,
                        importFile = null,
                        importPreview = null,
                        message = "IMPORTED · ${counts.summary()}",
                        error = null,
                    )
                }
            }.onFailure { error ->
                _state.update { it.copy(error = error.message ?: "Could not import the backup") }
            }
        }
    }

    fun requestClear() {
        _state.update {
            it.copy(confirmClear = true, importFile = null, importPreview = null, message = null)
        }
    }

    fun cancelClear() {
        _state.update { it.copy(confirmClear = false) }
    }

    fun clearAll() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    backup.clearAll()
                    Triple(diary.settings(), diary.targets(), files.list())
                }
            }
            result.onSuccess { (settings, targets, listed) ->
                _state.update {
                    it.copy(
                        settings = settings,
                        targets = targets,
                        files = listed,
                        confirmClear = false,
                        message = "ALL LOCAL DATA CLEARED · THE FOOD DATABASE IS UNTOUCHED",
                        error = null,
                    )
                }
            }.onFailure { error ->
                _state.update { it.copy(error = error.message ?: "Could not clear local data") }
            }
        }
    }

    private fun update(transform: (SettingsEntity) -> SettingsEntity) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val saved = diary.saveSettings(transform(diary.settings()))
                    saved to diary.targets()
                }
            }
            result.onSuccess { (settings, targets) ->
                _state.update {
                    it.copy(settings = settings, targets = targets, message = null, error = null)
                }
            }.onFailure { error ->
                _state.update { it.copy(error = error.message ?: "Could not save settings") }
            }
        }
    }
}

class SettingsScreen(
    sealedActivity: SealedLightActivity,
    private val history: PanelHistory,
) : LightScreen<Unit, SettingsViewModel>(sealedActivity) {

    private val diary = DiaryRepository(
        Databases.user(lightContext),
        alerts = FastAlerts(LightFastAlertSink(lightContext.notifications)),
    )
    private val backup = BackupRepository(Databases.user(lightContext))
    private val files = BackupFiles(lightContext.fileShare)

    override val viewModelClass: Class<SettingsViewModel>
        get() = SettingsViewModel::class.java

    override fun createViewModel(): SettingsViewModel = SettingsViewModel(diary, backup, files)

    @Composable
    override fun Content() {
        val state by viewModel.state.collectAsState()
        val notificationPermission = rememberPermissionRequestLauncher(Manifest.permission.POST_NOTIFICATIONS)

        LightTheme(colors = LightThemeColors.Dark) {
            PanelScaffold(
                onAdd = { quickAdd(history) },
                actions = {
                    if (state.importPreview != null && !state.disclosureOpen) {
                        LightBottomBar(
                            items = listOf(
                                LightBarButton.Text(text = "CANCEL", onClick = viewModel::cancelImport),
                                LightBarButton.Text(text = "IMPORT", onClick = viewModel::confirmImport),
                            ),
                        )
                    }
                },
            ) {
                PanelTopBar(
                    title = "SETTINGS",
                    onBack = {
                        when {
                            state.syncDisclosureOpen -> viewModel.cancelSyncDisclosure()
                            state.disclosureOpen -> viewModel.cancelFatSecretDisclosure()
                            else -> goBack()
                        }
                    },
                    onMenu = { openPanel(Panel.MENU, Panel.SETTINGS, history) },
                )

                if (!state.loaded) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        RoleText("READING SETTINGS", role = Role.BODY, lighten = true)
                    }
                } else if (state.syncDisclosureOpen) {
                    SyncDisclosure(
                        state = state,
                        modifier = Modifier.weight(1f),
                        onToken = ::editSyncToken,
                        onTurnOn = viewModel::enableSync,
                    )
                } else if (state.disclosureOpen) {
                    FatSecretDisclosure(
                        modifier = Modifier.weight(1f),
                        onTurnOn = viewModel::enableFatSecret,
                    )
                } else {
                    SettingsPanel(
                        state = state,
                        modifier = Modifier.weight(1f),
                        onUnitSystem = {
                            pick("UNIT SYSTEM", Choices.unitSystems(state.settings.unitSystem())) {
                                viewModel.chooseUnitSystem(it)
                            }
                        },
                        onDefaultUnit = {
                            pick("FOOD OPENS IN", Choices.foodUnits(state.settings.defaultEntryUnit())) {
                                viewModel.chooseDefaultUnit(it)
                            }
                        },
                        onFatSecretRow = viewModel::pressFatSecretRow,
                        onSex = {
                            pick("SEX", Choices.sexes(state.settings.bodyStats().sex)) {
                                viewModel.chooseSex(it)
                            }
                        },
                        onActivity = {
                            pick("ACTIVITY", Choices.activities(state.settings.bodyStats().activity)) {
                                viewModel.chooseActivity(it)
                            }
                        },
                        onDietPreset = {
                            pick("PRESET", Choices.dietPresets(state.settings.dietPreset())) {
                                viewModel.chooseDietPreset(it)
                            }
                        },
                        onGoalDirection = viewModel::chooseGoalDirection,
                        onGoalRate = {
                            pick(
                                "GOAL RATE",
                                Choices.goalRates(
                                    state.settings.goalRateKgPerWeek,
                                    state.settings.unitSystem(),
                                ),
                            ) { viewModel.chooseGoalRateMagnitude(it) }
                        },
                        onFastingFeatureToggle = viewModel::toggleFastingFeature,
                        onFastingToggle = {
                            val enabling = !state.settings.fastingEnabled
                            viewModel.toggleFasting()
                            // Asking again after a refusal would block nothing; the fast still runs.
                            if (enabling) notificationPermission?.launch()
                        },
                        onFastingPreset = {
                            pick("WINDOW", Choices.fastingWindows(state.settings.fastingPresetHours)) {
                                viewModel.chooseFastingWindow(it)
                            }
                        },
                        onFastingHours = {
                            editNumber(
                                "Fasting window (hours)",
                                state.settings.fastingPresetHours.toDouble(),
                            ) { value -> viewModel.setFastingHours(value.toInt()) }
                        },
                        onNetCarbCeiling = {
                            editNumber(
                                "Net carb ceiling (g)",
                                state.settings.netCarbCeilingG
                                    ?: state.targets?.netCarbCeilingG
                                    ?: 30.0,
                            ) { value -> viewModel.setNetCarbCeilingG(value) }
                        },
                        onNetCarbClear = viewModel::clearNetCarbCeiling,
                        onHeight = {
                            navigateTo(
                                {
                                    HeightEditorScreen(
                                        it,
                                        state.settings.heightCm,
                                        state.settings.unitSystem(),
                                        history.push(Panel.HEIGHT),
                                    )
                                },
                            ) { centimetres -> viewModel.setHeightCm(centimetres) }
                        },
                        onWeight = {
                            // One write path: the weigh-in screen stores the row and queues it.
                            navigateTo(
                                {
                                    WeightEntryScreen(
                                        it,
                                        DayKey.today(),
                                        history.push(Panel.WEIGHT),
                                    )
                                },
                            ) { viewModel.refresh() }
                        },
                        onGoalWeight = {
                            editNumber(
                                "Goal weight (${state.weightUnit()})",
                                Units.displayWeight(state.settings.goalWeightKg, state.settings.unitSystem()),
                            ) { value ->
                                viewModel.setGoalWeightKg(Units.weightKg(value, state.settings.unitSystem()))
                            }
                        },
                        onAge = {
                            editNumber("Age", state.settings.age.toDouble()) { value ->
                                viewModel.setAge(value.toInt())
                            }
                        },
                        onWaterGoal = {
                            editNumber(
                                "Water goal (${state.waterUnit()})",
                                Units.displayWater(state.settings.waterGoalMl, state.settings.unitSystem()),
                            ) { value ->
                                viewModel.setWaterGoalMl(Units.waterMl(value, state.settings.unitSystem()))
                            }
                        },
                        onWaterContainer = {
                            pick(
                                "WATER CONTAINER",
                                Choices.waterContainers(state.settings.waterContainerMl),
                            ) { viewModel.chooseWaterContainer(it) }
                        },
                        onWaterContainerEdit = {
                            editNumber(
                                "Water container (ml)",
                                state.settings.waterContainerMl,
                            ) { value -> viewModel.setWaterContainerMl(value) }
                        },
                        onSyncOrigin = ::editSyncOrigin,
                        onSyncRow = {
                            when {
                                state.syncOn -> viewModel.disableSync()
                                state.syncOrigin == null -> editSyncOrigin()
                                else -> viewModel.openSyncDisclosure()
                            }
                        },
                        onSyncNow = viewModel::syncNow,
                        onExport = viewModel::export,
                        onImport = viewModel::previewImport,
                        onClearRequest = viewModel::requestClear,
                        onClearCancel = viewModel::cancelClear,
                        onClearConfirm = viewModel::clearAll,
                    )
                }

                // An action row, not navigation: the import preview's two controls stay at the foot.
                if (state.importPreview != null && !state.disclosureOpen && !state.syncDisclosureOpen) {
                    LightBottomBar(
                        items = listOf(
                            LightBarButton.Text(text = "CANCEL", onClick = viewModel::cancelImport),
                            LightBarButton.Text(text = "IMPORT", onClick = viewModel::confirmImport),
                        ),
                    )
                }
            }
        }
    }

    /** Opens the shared picker and routes the chosen index back to the owning set's value. */
    private fun <T> pick(title: String, set: ChoiceSet<T>, apply: (T) -> Unit) {
        navigateTo({ PickerScreen(it, title, set.labels, set.selectedIndex) }) { index ->
            set.values.getOrNull(index)?.let(apply)
        }
    }

    private fun editSyncOrigin() {
        editText(
            title = "Server origin",
            text = viewModel.state.value.syncOrigin ?: "http://",
            singleLine = true,
            submitLabel = "SAVE",
        ) { result ->
            if (result is LightTextEditResult.Submitted) viewModel.saveSyncOrigin(result.text)
        }
    }

    private fun editSyncToken() {
        editText(
            title = "Server token",
            text = "",
            singleLine = true,
            password = true,
            submitLabel = "SAVE",
        ) { result ->
            if (result is LightTextEditResult.Submitted) viewModel.saveSyncToken(result.text)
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
private fun SettingsPanel(
    state: SettingsState,
    modifier: Modifier,
    onUnitSystem: () -> Unit,
    onDefaultUnit: () -> Unit,
    onFatSecretRow: () -> Unit,
    onSex: () -> Unit,
    onActivity: () -> Unit,
    onDietPreset: () -> Unit,
    onGoalDirection: (GoalDirection) -> Unit,
    onGoalRate: () -> Unit,
    onFastingFeatureToggle: () -> Unit,
    onFastingToggle: () -> Unit,
    onFastingPreset: () -> Unit,
    onFastingHours: () -> Unit,
    onNetCarbCeiling: () -> Unit,
    onNetCarbClear: () -> Unit,
    onHeight: () -> Unit,
    onWeight: () -> Unit,
    onGoalWeight: () -> Unit,
    onAge: () -> Unit,
    onWaterGoal: () -> Unit,
    onWaterContainer: () -> Unit,
    onWaterContainerEdit: () -> Unit,
    onSyncOrigin: () -> Unit,
    onSyncRow: () -> Unit,
    onSyncNow: () -> Unit,
    onExport: () -> Unit,
    onImport: (String) -> Unit,
    onClearRequest: () -> Unit,
    onClearCancel: () -> Unit,
    onClearConfirm: () -> Unit,
) {
    val settings = state.settings
    val system = settings.unitSystem()
    val stats = settings.bodyStats()
    val preset = settings.dietPreset()
    val targets = state.targets
    val direction = GoalDirection.of(settings.goalRateKgPerWeek)

    FareScroll(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
    ) {
        GroupTitle("UNITS")
        SettingRow(
            label = "UNIT SYSTEM",
            value = system.name,
            onClick = onUnitSystem,
        )
        SettingRow(
            label = "FOOD OPENS IN",
            value = settings.defaultEntryUnit().label,
            onClick = onDefaultUnit,
        )

        GroupTitle("BODY")
        SettingRow("HEIGHT", Units.formatHeight(settings.heightCm, system), onHeight)
        SettingRow("WEIGHT", Units.formatWeight(settings.weightKg, system), onWeight)
        SettingRow("AGE", settings.age.toString(), onAge)
        SettingRow("SEX", stats.sex.name, onSex)
        SettingRow("ACTIVITY", stats.activity.label, onActivity)

        GroupTitle("GOAL")
        SettingRow(
            "LOSE",
            directionValue(direction, GoalDirection.LOSE),
            { onGoalDirection(GoalDirection.LOSE) },
        )
        SettingRow(
            "MAINTAIN",
            directionValue(direction, GoalDirection.MAINTAIN),
            { onGoalDirection(GoalDirection.MAINTAIN) },
        )
        SettingRow(
            "GAIN",
            directionValue(direction, GoalDirection.GAIN),
            { onGoalDirection(GoalDirection.GAIN) },
        )
        if (direction == GoalDirection.MAINTAIN) {
            Note("NO RATE · TARGETS AT MAINTENANCE")
        } else {
            SettingRow(
                "GOAL RATE",
                Units.formatGoalRate(settings.goalRateKgPerWeek, system),
                onGoalRate,
            )
        }
        SettingRow("GOAL WEIGHT", Units.formatWeight(settings.goalWeightKg, system), onGoalWeight)

        GroupTitle("DIET")
        SettingRow("PRESET", preset.label, onDietPreset)
        if (targets == null) {
            SettingRow("DAILY TARGETS", "NOT COMPUTED", null)
        } else {
            SettingRow("DAILY TARGETS", "${Format.integer(targets.kcal)} KCAL", null)
            Note(
                "P ${Format.grams(targets.proteinG)} G · C ${Format.grams(targets.carbohydrateG)} G · " +
                    "F ${Format.grams(targets.fatG)} G PER DAY",
            )
            val ceiling = targets.netCarbCeilingG
            SettingRow(
                "NET CARB CEILING",
                when {
                    settings.netCarbCeilingG != null ->
                        "${Format.grams(settings.netCarbCeilingG)} G · CUSTOM"

                    ceiling != null -> "${Format.grams(ceiling)} G · PRESET"
                    else -> "NONE"
                },
                onNetCarbCeiling,
            )
            if (settings.netCarbCeilingG != null) {
                SettingRow("CEILING", "USE PRESET", onNetCarbClear)
            }
        }

        GroupTitle("WATER & FASTING")
        SettingRow("WATER GOAL", Units.formatVolume(settings.waterGoalMl, system), onWaterGoal)
        SettingRow(
            "WATER CONTAINER",
            Water.containerLabel(settings.waterContainerMl),
            onWaterContainer,
        )
        SettingRow("CONTAINER SIZE", "TAP TO ENTER ML", onWaterContainerEdit)
        SettingRow(
            "FASTING",
            if (settings.fastingFeatureOn) "ON" else "OFF",
            onFastingFeatureToggle,
        )
        if (settings.fastingFeatureOn) {
            SettingRow("FAST ALARM", if (settings.fastingEnabled) "ON" else "OFF", onFastingToggle)
            if (settings.fastingEnabled) {
                SettingRow(
                    "WINDOW",
                    FastingPreset.entries.firstOrNull { it.hours == settings.fastingPresetHours }?.label
                        ?: "${settings.fastingPresetHours}H",
                    onFastingPreset,
                )
                SettingRow("SET WINDOW", "TAP TO ENTER", onFastingHours)
                if (!state.alertsAllowed) {
                    Note("NOTIFICATIONS OFF · NO ALERT")
                }
            }
        }

        GroupTitle("NETWORK")
        SettingRow(
            label = "FAT SECRET SEARCH",
            value = if (settings.fatSecretEnabled) "ON" else "OFF",
            onClick = onFatSecretRow,
        )
        Note(
            if (settings.fatSecretEnabled) {
                "Search text and barcodes go to Fat Secret."
            } else {
                "Searches only the foods on this phone."
            },
        )

        GroupTitle("SELF-HOSTED SYNC")
        SettingRow(
            label = "SERVER",
            value = state.syncOrigin ?: "NOT SET",
            onClick = onSyncOrigin,
        )
        SettingRow(
            label = "SYNC",
            value = if (state.syncOn) "ON" else "OFF",
            onClick = onSyncRow,
        )
        SettingRow(
            label = "SYNC NOW",
            value = when {
                state.syncBusy -> "SYNCING"
                !state.syncOn -> "OFF"
                else -> state.syncStatus
            },
            onClick = if (state.syncOn) onSyncNow else null,
        )
        if (!state.syncOn) {
            Note("Nothing leaves the phone while this is off.")
        }

        GroupTitle("DATA")
        SettingRow("EXPORT JSON", "TAP TO WRITE", onExport)
        if (state.files.isEmpty()) {
            SettingRow("IMPORT JSON", "NO EXPORT FILES YET", null)
        } else {
            state.files.forEach { name ->
                FileRow(name = name, onClick = { onImport(name) })
            }
        }

        state.importPreview?.let { preview ->
            Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))
            Hairline()
            RoleText(
                text = "IMPORT PREVIEW · ${preview.counts.added} ROWS TO ADD · " +
                    "${preview.counts.skipped} ALREADY PRESENT",
                role = Role.BODY,
                figures = true,
                modifier = Modifier.padding(top = 0.75f.gridUnitsAsDp()),
            )
            RoleText(
                text = if (preview.counts.settings) {
                    "SETTINGS WILL BE RESTORED FROM THE FILE."
                } else {
                    "THE FILE HAS NO SETTINGS."
                },
                role = Role.BODY,
                lighten = true,
                modifier = Modifier.padding(top = 0.35f.gridUnitsAsDp()),
            )
        }

        state.message?.let {
            RoleText(
                text = it,
                role = Role.BODY,
                modifier = Modifier.padding(top = 0.75f.gridUnitsAsDp()),
            )
        }
        state.error?.let {
            RoleText(
                text = it.uppercase(Locale.US),
                role = Role.BODY,
                lighten = true,
                modifier = Modifier.padding(top = 0.75f.gridUnitsAsDp()),
            )
        }

        if (state.confirmClear) {
            Spacer(modifier = Modifier.height(0.75f.gridUnitsAsDp()))
            Hairline()
            RoleText(
                text = "CLEAR ALL LOCAL DATA? THE FOOD DATABASE AND EXPORT FILES STAY.",
                role = Role.BODY,
                modifier = Modifier.padding(top = 0.75f.gridUnitsAsDp()),
            )
            SettingRow("CANCEL CLEAR", "KEEPS EVERYTHING", onClearCancel)
            SettingRow("CONFIRM CLEAR", "ERASE LOCAL DATA", onClearConfirm)
        } else {
            SettingRow("CLEAR DATA", "TAP TO CONFIRM", onClearRequest)
        }

        Spacer(modifier = Modifier.height(QUICK_ADD_RESERVE_UNITS.gridUnitsAsDp()))
    }
}

/**
 * The disclosure the off row opens: what leaves the phone, what it is for, what never leaves, and
 * the one control that stores the setting. Back at the top left leaves it off.
 */
@Composable
private fun FatSecretDisclosure(modifier: Modifier, onTurnOn: () -> Unit) {
    FareScroll(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
    ) {
        Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
        RoleText(text = "BEFORE YOU TURN THIS ON", role = Role.BODY)

        Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
        DisclosureLine("Searching Fat Secret sends three things off this phone:")
        DisclosureLine("- the words you type into a search")
        DisclosureLine("- a barcode you scan")
        DisclosureLine("- the id of a food you open")

        Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
        DisclosureLine(
            "They are used only to answer that lookup, by Fat Secret, a third-party food database.",
        )

        Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
        DisclosureLine(
            "Your meals, weight, fasts, water and history stay on this phone and are never sent.",
        )

        Spacer(modifier = Modifier.height(1.5f.gridUnitsAsDp()))
        SettingRow(label = "TURN ON", value = "", onClick = onTurnOn)
        Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
    }
}

/**
 * The same promise shape as the Fat Secret panel: one heading, one line per thing that leaves,
 * one line for what never does, then the single control that stores the opt-in.
 */
@Composable
private fun SyncDisclosure(
    state: SettingsState,
    modifier: Modifier,
    onToken: () -> Unit,
    onTurnOn: () -> Unit,
) {
    FareScroll(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
    ) {
        Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
        RoleText(text = "BEFORE YOU TURN THIS ON", role = Role.BODY)

        Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
        DisclosureLine(
            "Food entries leave with their grams and nutrients: what you ate, on which day and at which meal.",
        )
        DisclosureLine("Water totals leave with the day they belong to.")
        DisclosureLine("Weigh-ins leave with the day they were taken.")

        Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
        DisclosureLine(
            "The food catalogue, Fat Secret cache rows, fasts, meal skips and custom foods never leave this phone.",
        )
        DisclosureLine("They go only to the server you named, and nowhere else.")

        Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
        SettingRow(
            label = "TOKEN",
            value = if (state.syncTokenSet) "SET · TAP TO CHANGE" else "NOT SET",
            onClick = onToken,
        )
        Note("Only if your server asks for one.")

        Spacer(modifier = Modifier.height(1.5f.gridUnitsAsDp()))
        SettingRow(label = "TURN ON", value = "", onClick = onTurnOn)
        Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
    }
}

@Composable
private fun DisclosureLine(text: String) {
    RoleText(
        text = text,
        role = Role.BODY,
        lighten = true,
        modifier = Modifier.padding(bottom = 0.25f.gridUnitsAsDp()),
    )
}

/**
 * A settings group title: the kicker's secondary ink, two grid units of air above so a new group
 * reads as a new block, and one unit before its first row. Row pitch inside the group is untouched.
 */
@Composable
private fun GroupTitle(text: String) {
    Spacer(modifier = Modifier.height(2f.gridUnitsAsDp()))
    RoleText(text = text, role = Role.KICKER, maxLines = 1)
    Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
}

@Composable
private fun SettingRow(label: String, value: String, onClick: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { base -> if (onClick != null) base.lightClickable(onClick = onClick) else base }
            .padding(vertical = 0.65f.gridUnitsAsDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoleText(
            text = label,
            role = Role.BODY,
            lighten = true,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        RoleText(
            text = value.uppercase(Locale.US),
            role = Role.BODY,
            figures = true,
            align = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
    }
    Hairline()
}

@Composable
private fun FileRow(name: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .lightClickable(onClick = onClick)
            .padding(vertical = 0.65f.gridUnitsAsDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoleText(
            text = name,
            role = Role.BODY,
            maxLines = 2,
            modifier = Modifier.weight(2f),
        )
        RoleText(
            text = "IMPORT",
            role = Role.BODY,
            align = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
    Hairline()
}

@Composable
private fun Note(text: String) {
    RoleText(
        text = text,
        role = Role.BODY,
        lighten = true,
        modifier = Modifier.padding(bottom = 0.35f.gridUnitsAsDp()),
    )
}

private fun directionValue(current: GoalDirection, choice: GoalDirection): String =
    if (current == choice) "SELECTED" else "TAP"

private fun SettingsState.weightUnit(): String =
    if (settings.unitSystem() == Units.UnitSystem.METRIC) "kg" else "lb"

private fun SettingsState.waterUnit(): String =
    if (settings.unitSystem() == Units.UnitSystem.METRIC) "L" else "fl oz"

private fun ImportCounts.summary(): String = buildString {
    append("$entries ENTRIES · $days DAYS")
    if (customFoods > 0) append(" · $customFoods FOODS")
    if (barcodes > 0) append(" · $barcodes CODES")
    if (water > 0) append(" · $water WATER")
    if (fasts > 0) append(" · $fasts FASTS")
    if (skips > 0) append(" · $skips SKIPPED MEALS")
    if (settings) append(" · SETTINGS RESTORED")
    if (skipped > 0) append(" · $skipped KEPT")
}
