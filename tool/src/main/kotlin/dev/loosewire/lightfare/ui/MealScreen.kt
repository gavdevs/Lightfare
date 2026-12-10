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
import dev.loosewire.lightfare.data.EntryEntity
import dev.loosewire.lightfare.data.unitSystem
import dev.loosewire.lightfare.domain.DayKey
import dev.loosewire.lightfare.domain.Units
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MealState(
    val date: String,
    val meal: String,
    val today: String,
    val entries: List<EntryEntity> = emptyList(),
    val selectedId: Long? = null,
    val unitSystem: Units.UnitSystem = Units.UnitSystem.METRIC,
    val loaded: Boolean = false,
    val error: String? = null,
)

class MealViewModel(
    private val repository: DiaryRepository,
    private val date: String,
    private val meal: String,
) : LightViewModel<Unit>() {
    private val _state = MutableStateFlow(
        MealState(date = date, meal = meal, today = DayKey.today()),
    )
    val state: StateFlow<MealState> = _state.asStateFlow()

    init {
        refresh()
    }

    override fun onScreenShow(screen: SimpleLightScreen<Unit>) {
        refresh()
    }

    fun onEntryAdded(id: Long) {
        _state.update { it.copy(selectedId = id) }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val today = repository.today()
                    Triple(today, repository.entries(date, meal), repository.settings().unitSystem())
                }
            }
            result.onSuccess { (today, entries, unitSystem) ->
                _state.update {
                    it.copy(
                        today = today,
                        entries = entries,
                        unitSystem = unitSystem,
                        loaded = true,
                        error = null,
                    )
                }
            }.onFailure { error ->
                _state.update { it.copy(loaded = true, error = error.message ?: "Could not read the meal") }
            }
        }
    }
}

class MealScreen(
    sealedActivity: SealedLightActivity,
    private val date: String,
    private val meal: String,
    private val depth: Int,
) : LightScreen<Unit, MealViewModel>(sealedActivity) {

    private val repository = DiaryRepository(Databases.user(lightContext))

    override val viewModelClass: Class<MealViewModel>
        get() = MealViewModel::class.java

    override fun createViewModel(): MealViewModel = MealViewModel(repository, date, meal)

    @Composable
    override fun Content() {
        val state by viewModel.state.collectAsState()
        val title = "${Meals.label(meal).uppercase()} · ${DayKey.shortLabel(date)}"

        LightTheme(colors = LightThemeColors.Dark) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                LightTopBar(center = LightTopBarCenter.Text(title))

                if (!state.loaded) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        LightText("READING THE MEAL", variant = LightTextVariant.Detail, lighten = true)
                    }
                } else {
                    LightScrollView(
                        scrollBarPosition = LightScrollBarPosition.None,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = PANEL_INSET_UNITS.gridUnitsAsDp()),
                    ) {
                        if (state.entries.isEmpty()) {
                            LightText(
                                text = "NOTHING LOGGED",
                                variant = LightTextVariant.Detail,
                                lighten = true,
                                modifier = Modifier.padding(vertical = 1f.gridUnitsAsDp()),
                            )
                        } else {
                            state.entries.forEach { entry ->
                                MealEntryRow(
                                    entry = entry,
                                    unitSystem = state.unitSystem,
                                    selected = entry.id == state.selectedId,
                                    onClick = if (date == state.today) {
                                        { navigateTo({ EntryEditScreen(it, entry.id, depth + 1) }) }
                                    } else {
                                        null
                                    },
                                )
                                Hairline()
                            }
                        }
                        state.error?.let {
                            LightText(
                                text = it.uppercase(),
                                variant = LightTextVariant.Detail,
                                lighten = true,
                                modifier = Modifier.padding(top = 1f.gridUnitsAsDp()),
                            )
                        }
                        Spacer(modifier = Modifier.height(1f.gridUnitsAsDp()))
                    }
                }

                if (date == state.today) {
                    LightBottomBar(
                        items = listOf(
                            LightBarButton.Text(
                                text = "ADD",
                                onClick = {
                                    navigateTo(
                                        { AddScreen(it, date, meal, depth + 1) },
                                    ) { entryId ->
                                        viewModel.onEntryAdded(entryId)
                                    }
                                },
                            ),
                        )
                    )
                }

                Footer(
                    panel = Panel.MEAL,
                    onLeft = { goHome(depth) },
                    onAdd = {
                        navigateTo({ AddScreen(it, date, null, depth + 1) }) {
                            viewModel.refresh()
                        }
                    },
                    onDiary = {
                        navigateTo({ DiaryScreen(it, date, depth + 1) })
                    },
                )
            }
        }
    }
}

@Composable
private fun MealEntryRow(
    entry: EntryEntity,
    unitSystem: Units.UnitSystem,
    selected: Boolean,
    onClick: (() -> Unit)?,
) {
    val shown = Units.displayQuantity(
        quantity = entry.quantity,
        unitLabel = entry.unit,
        system = unitSystem,
        servingGrams = entry.servingGrams,
    )
    val modifier = Modifier
        .fillMaxWidth()
        .let { base -> if (onClick != null) base.lightClickable(onClick = onClick) else base }
        .padding(vertical = 0.75f.gridUnitsAsDp())
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            LightText(
                text = if (selected) "> ${entry.name}" else entry.name,
                variant = if (selected) LightTextVariant.Fine else LightTextVariant.Detail,
                maxLines = 2,
            )
            LightText(
                text = "${Format.quantity(shown.amount)} ${shown.label.uppercase()} · ${Format.grams(entry.grams)} G",
                variant = LightTextVariant.Detail,
                lighten = true,
            )
        }
        LightText(
            text = entry.energyKcal?.let { "${Format.integer(it)} KCAL" } ?: "UNKNOWN",
            variant = LightTextVariant.Detail,
            align = TextAlign.End,
        )
    }
}
