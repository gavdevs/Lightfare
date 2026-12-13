package dev.loosewire.lightfare.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeColors
import dev.loosewire.lightfare.data.Databases
import dev.loosewire.lightfare.data.DiaryRepository
import dev.loosewire.lightfare.data.EntryEntity
import dev.loosewire.lightfare.data.FoodRepository
import dev.loosewire.lightfare.data.RemoteFoodCache
import dev.loosewire.lightfare.data.per100g
import dev.loosewire.lightfare.data.unitSystem
import dev.loosewire.lightfare.domain.ChoiceSet
import dev.loosewire.lightfare.domain.Choices
import dev.loosewire.lightfare.domain.EntryDetail
import dev.loosewire.lightfare.domain.EntryUnit
import dev.loosewire.lightfare.domain.FoodPortion
import dev.loosewire.lightfare.domain.FoodRoute
import dev.loosewire.lightfare.domain.foodChrome
import dev.loosewire.lightfare.domain.NutrientAmounts
import dev.loosewire.lightfare.domain.QuantityDraft
import dev.loosewire.lightfare.domain.Units
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** The logged item's three controls: two action-row controls and the top-left back that cancels. */
enum class ItemControl { TRASH, CHECK, BACK }

/** What a press asks the view to do. [BACK] has no write, so cancel can never commit an edit. */
enum class ItemWrite { ARM, DELETE, SAVE }

/** Trash arms on the first press and deletes on the second; the check saves; back cancels. */
fun itemWrite(control: ItemControl, armed: Boolean): ItemWrite? = when (control) {
    ItemControl.TRASH -> if (armed) ItemWrite.DELETE else ItemWrite.ARM
    ItemControl.CHECK -> ItemWrite.SAVE
    ItemControl.BACK -> null
}

data class EntryEditState(
    val entry: EntryEntity? = null,
    /** The amount, unit, offered units, canonical grams and notice, all in one draft. */
    val draft: QuantityDraft = QuantityDraft(),
    val servingGrams: Double = 100.0,
    /** The whole food's 100 g vector: shipped data, or a custom entry's snapshot scaled up. */
    val per100g: NutrientAmounts = NutrientAmounts(),
    val source: String = EntryDetail.BUNDLED_SOURCE,
    /** The loaded food's browse category, when it carries one; the logged entry never adds one. */
    val category: String? = null,
    val loaded: Boolean = false,
    val confirmDelete: Boolean = false,
    val saved: Boolean = false,
    val deleted: Boolean = false,
)

private data class EntrySnapshot(
    val entry: EntryEntity?,
    val unitSystem: Units.UnitSystem,
    val per100g: NutrientAmounts,
    val portions: List<FoodPortion>,
    val category: String?,
)

class EntryEditViewModel(
    private val repository: DiaryRepository,
    private val foods: FoodRepository,
    private val remote: RemoteFoodCache?,
    private val entryId: Long,
) : LightViewModel<Unit>() {
    private val _state = MutableStateFlow(EntryEditState())
    val state: StateFlow<EntryEditState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val stored = repository.entry(entryId)
                    val unitSystem = repository.settings().unitSystem()
                    val food = stored?.foodId?.let { foods.byId(it) }
                    val remoteFood = stored?.remoteFoodId?.let { remote?.food(it) }
                    val per100g = remoteFood?.per100g
                        ?: food?.per100g
                        // An adopted row keeps its vector with the row; it has no food to look up.
                        ?: stored?.per100g()
                        ?: NutrientAmounts()
                    val portions = when {
                        stored == null -> emptyList()
                        stored.foodId != null -> foods.portions(stored.foodId)
                        remoteFood != null -> remoteFood.servings.map {
                            FoodPortion(label = it.label, grams = it.grams)
                        }
                        else -> emptyList()
                    }
                    EntrySnapshot(
                        entry = stored,
                        unitSystem = unitSystem,
                        per100g = per100g,
                        portions = portions,
                        category = food?.category?.takeIf { it.isNotBlank() },
                    )
                }
            }
            result.onSuccess { snapshot ->
                val stored = snapshot.entry
                if (stored == null) {
                    refuse("ENTRY NOT FOUND")
                    _state.update { it.copy(loaded = true) }
                } else {
                    val servingGrams = stored.servingGrams.takeIf { serving -> serving > 0.0 } ?: 100.0
                    val units = EntryDetail.unitChoices(servingGrams, snapshot.portions)
                    val storedUnit = Units.ServingUnit.entries
                        .firstOrNull { it.label == stored.unit }
                        ?: Units.ServingUnit.GRAM
                    val preferred = when (
                        Units.preferredServingUnit(storedUnit, snapshot.unitSystem)
                    ) {
                        Units.ServingUnit.OUNCE -> EntryUnit.Ounce
                        Units.ServingUnit.SERVING -> EntryUnit.Serving
                        else -> EntryUnit.Gram
                    }
                    val unit = preferred.takeIf { it in units } ?: units.first()
                    _state.update {
                        it.copy(
                            entry = stored,
                            draft = QuantityDraft.of(
                                grams = stored.grams,
                                unit = unit,
                                units = units,
                                servingGrams = servingGrams,
                            ),
                            servingGrams = servingGrams,
                            per100g = snapshot.per100g,
                            source = EntryDetail.source(stored.foodId, stored.remoteFoodId),
                            category = snapshot.category,
                            loaded = true,
                        )
                    }
                }
            }.onFailure { error ->
                refuse(error.message ?: "COULD NOT READ THE ENTRY")
                _state.update { it.copy(loaded = true) }
            }
        }
    }

    fun stepQuantity(delta: Double) {
        _state.update { it.copy(draft = it.draft.changeQuantity(delta)) }
    }

    fun typeQuantity(value: Double) {
        _state.update { it.copy(draft = it.draft.setQuantity(value)) }
    }

    fun reportError(message: String) {
        refuse(message)
    }

    fun chooseUnit(unit: EntryUnit) {
        _state.update { it.copy(draft = it.draft.chooseUnit(unit)) }
    }

    /** A refusal lands in the one draft; the next amount edit clears it. */
    private fun refuse(notice: String) {
        _state.update { it.copy(draft = it.draft.refuse(notice)) }
    }

    fun save() {
        val current = _state.value
        val entry = current.entry ?: return
        val draft = current.draft
        // The action row is the only save control now, so this is the one gate before a write:
        // a unit that is no longer offered, or an amount the field could not have produced,
        // is refused here and the panel keeps the reason.
        if (draft.unit !in draft.units) return refuse("CHOOSE A UNIT")
        if (!draft.quantity.isFinite() || draft.quantity <= 0.0 ||
            !draft.grams.isFinite() || draft.grams <= 0.0
        ) {
            return refuse("ENTER AN AMOUNT ABOVE ZERO")
        }
        // Storage stays grams: a chosen USDA portion saves as its gram weight, never as a count.
        val portion = draft.unit is EntryUnit.Portion
        val unit = when {
            portion || draft.unit == EntryUnit.Gram -> Units.ServingUnit.GRAM
            draft.unit == EntryUnit.Ounce -> Units.ServingUnit.OUNCE
            else -> Units.ServingUnit.SERVING
        }
        val quantity = if (portion) draft.grams else draft.quantity
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    repository.updateEntry(
                        id = entry.id,
                        quantity = quantity,
                        unit = unit,
                        grams = draft.grams,
                    )
                }
            }
            result.onSuccess { _state.update { it.copy(saved = true) } }
                .onFailure { error ->
                    refuse(error.message ?: "COULD NOT SAVE THE ENTRY")
                }
        }
    }

    fun requestDelete() {
        _state.update { it.copy(confirmDelete = true) }
    }

    fun delete() {
        val entry = _state.value.entry ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { repository.deleteEntry(entry.id) }
            }
            result.onSuccess { _state.update { it.copy(deleted = true) } }
                .onFailure { error ->
                    _state.update { it.copy(confirmDelete = false) }
                    refuse(error.message ?: "COULD NOT DELETE THE ENTRY")
                }
        }
    }
}

class EntryEditScreen(
    sealedActivity: SealedLightActivity,
    private val entryId: Long,
    private val history: PanelHistory,
) : LightScreen<Unit, EntryEditViewModel>(sealedActivity) {

    private val database = Databases.user(lightContext)
    private val repository = DiaryRepository(database)
    private val foods = FoodRepository(
        Databases.foods(lightContext).foodDao(),
        database.customFoodDao(),
    )
    private val remote = RemoteFoodCache(database.remoteFoodDao(), database.remoteBarcodeDao())

    override val viewModelClass: Class<EntryEditViewModel>
        get() = EntryEditViewModel::class.java

    override fun createViewModel(): EntryEditViewModel =
        EntryEditViewModel(repository, foods, remote, entryId)

    /** Opens the shared picker and routes the chosen index back to the owning set's value. */
    private fun <T> pick(title: String, set: ChoiceSet<T>, apply: (T) -> Unit) {
        navigateTo({ PickerScreen(it, title, set.labels, set.selectedIndex) }) { index ->
            set.values.getOrNull(index)?.let(apply)
        }
    }

    @Composable
    override fun Content() {
        val state by viewModel.state.collectAsState()
        val chrome = foodChrome(FoodRoute.LOGGED)

        LightTheme(colors = LightThemeColors.Dark) {
            PanelScaffold(
                actions = {
                    FoodFooterBar(
                        footer = chrome.footer,
                        confirmingDelete = state.confirmDelete,
                        addLabel = "SAVE",
                        onAdd = {},
                        onArmDelete = viewModel::requestDelete,
                        onDelete = viewModel::delete,
                        onSave = viewModel::save,
                    )
                },
            ) {
                PanelTopBar(
                    title = "FOOD",
                    onBack = { goBack() },
                    onMenu = { openPanel(Panel.MENU, Panel.ENTRY_EDIT, history) },
                )

                val entry = state.entry
                when {
                    !state.loaded -> Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        RoleText("READING THE FOOD", role = Role.BODY, lighten = true)
                    }

                    entry == null -> Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        RoleText(
                            text = (state.draft.notice ?: "ENTRY NOT FOUND").uppercase(Locale.US),
                            role = Role.BODY,
                            lighten = true,
                        )
                    }

                    else -> FoodPanel(
                        content = FoodContent(
                            name = entry.name,
                            meal = entry.meal,
                            date = entry.date,
                            category = state.category,
                            per100g = state.per100g,
                            source = state.source,
                            servingGrams = state.servingGrams,
                            confirmingDelete = state.confirmDelete,
                        ),
                        draft = state.draft,
                        chrome = chrome,
                        modifier = Modifier.weight(1f),
                        reservesQuickAdd = false,
                        onStep = viewModel::stepQuantity,
                        onEditAmount = {
                            editAmount(
                                title = "AMOUNT",
                                current = viewModel.state.value.draft.quantity,
                                onAccepted = viewModel::typeQuantity,
                                onRefused = viewModel::reportError,
                            )
                        },
                        onChooseUnit = {
                            val units = state.draft.units
                            pick(
                                "UNIT",
                                ChoiceSet(
                                    values = units,
                                    labels = units.map(Choices::entryLabel),
                                    selectedIndex = units.indexOf(state.draft.unit),
                                ),
                            ) { viewModel.chooseUnit(it) }
                        },
                    )
                }
            }

            LaunchedEffect(state.saved, state.deleted) {
                if (state.saved || state.deleted) goBack()
            }
        }
    }
}

