package dev.loosewire.lightfare.domain

import java.util.Locale
import kotlin.math.abs

/**
 * One set the app picks from: the values in display order, their labels, and the index of the
 * current value (or -1 when nothing in the set is current). The picker renders [labels] and
 * returns an index into [values]; [selectedIndex] only marks the row.
 */
data class ChoiceSet<T>(
    val values: List<T>,
    val labels: List<String>,
    val selectedIndex: Int,
)

/**
 * The labels and current selection for every set-valued control. Pure and locale-explicit: the
 * picker shows exactly these strings, so the add screen and the logged item cannot drift.
 */
object Choices {
    fun unitSystems(current: Units.UnitSystem): ChoiceSet<Units.UnitSystem> =
        choiceSet(Units.UnitSystem.entries, { it.name.uppercase(Locale.US) }, current)

    /** The default food unit row offers only the two values it has always offered. */
    fun foodUnits(current: Units.ServingUnit): ChoiceSet<Units.ServingUnit> {
        val values = listOf(Units.ServingUnit.GRAM, Units.ServingUnit.SERVING)
        val labels = listOf("GRAMS", "SERVING")
        return ChoiceSet(values, labels, values.indexOf(current))
    }

    fun sexes(current: Sex): ChoiceSet<Sex> =
        choiceSet(Sex.entries, { it.name.uppercase(Locale.US) }, current)

    fun activities(current: ActivityLevel): ChoiceSet<ActivityLevel> =
        choiceSet(ActivityLevel.entries, { it.label.uppercase(Locale.US) }, current)

    fun dietPresets(current: DietPreset): ChoiceSet<DietPreset> =
        choiceSet(DietPreset.entries, { it.label.uppercase(Locale.US) }, current)

    /** Rates are magnitudes; the direction's sign lives in the goal, never in the picker. */
    fun goalRates(currentKgPerWeek: Double, system: Units.UnitSystem): ChoiceSet<Double> {
        val values = GoalRate.stepsKgPerWeek
        val magnitude = abs(currentKgPerWeek)
        val selected = values.indexOfFirst { abs(it - magnitude) <= 1e-9 }
        val labels = values.map { Units.formatGoalRate(it, system).uppercase(Locale.US) }
        return ChoiceSet(values, labels, selected)
    }

    fun waterContainers(currentMl: Double): ChoiceSet<Double> {
        val values = listOf(Water.DEFAULT_CONTAINER_ML, Water.BOTTLE_ML)
        val selected = values.indexOfFirst { abs(it - currentMl) <= 0.5 }
        val labels = values.map { Water.containerLabel(it).uppercase(Locale.US) }
        return ChoiceSet(values, labels, selected)
    }

    fun fastingWindows(currentHours: Int): ChoiceSet<Int> {
        val values = listOf(12, 14, 16, 18, 20)
        val labels = values.map { Fasting.windowLabel(it).uppercase(Locale.US) }
        return ChoiceSet(values, labels, values.indexOf(currentHours))
    }

    /**
     * The food's unit list, in [EntryDetail.unitChoices] order: grams, ounces, serving, then every
     * household portion. There is no "current" here; the caller marks its own unit by index.
     */
    fun entryUnits(servingGrams: Double, portions: List<FoodPortion>): ChoiceSet<EntryUnit> {
        val values = EntryDetail.unitChoices(servingGrams, portions)
        return ChoiceSet(values, values.map(::entryLabel), -1)
    }

    /** One unit's row label; a portion carries its own household measure and gram weight. */
    fun entryLabel(unit: EntryUnit): String = when (unit) {
        is EntryUnit.Portion ->
            "${unit.portion.label.uppercase(Locale.US)} - ${Units.formatGrams(unit.portion.grams)} G"
        else -> unit.label
    }

    private fun <T> choiceSet(
        values: List<T>,
        label: (T) -> String,
        current: T,
    ): ChoiceSet<T> = ChoiceSet(values, values.map(label), values.indexOf(current))
}
