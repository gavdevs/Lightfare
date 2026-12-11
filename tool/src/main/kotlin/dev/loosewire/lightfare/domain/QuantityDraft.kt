package dev.loosewire.lightfare.domain

/** Another standard unit's read of the same amount. */
data class Equivalent(val count: Double, val label: String)

/**
 * The one owner of an amount under edit: its count, its unit, the units offered, the food's
 * serving weight, the canonical grams and the refusal notice. Both the add flow and the logged
 * entry hold one; no view model re-implements a step, a typed value or a unit change.
 */
data class QuantityDraft(
    val quantity: Double = 1.0,
    val unit: EntryUnit = EntryUnit.Serving,
    val units: List<EntryUnit> = EntryDetail.standardUnits,
    val servingGrams: Double = 100.0,
    val grams: Double = 0.0,
    val notice: String? = null,
) {
    /** A stepper press: the count clamps at the shared minimum and grams follow. */
    fun changeQuantity(delta: Double): QuantityDraft {
        val next = ServingEdit.stepperQuantity(quantity, delta)
        return copy(
            quantity = next,
            grams = ServingEdit.round2(unit.gramsFor(next, servingGrams)),
            notice = null,
        )
    }

    /** A typed amount replaces the count in the current unit and re-derives the grams. */
    fun setQuantity(value: Double): QuantityDraft {
        val next = ServingEdit.round2(value)
        return copy(
            quantity = next,
            grams = ServingEdit.round2(unit.gramsFor(next, servingGrams)),
            notice = null,
        )
    }

    /**
     * Grams, ounces and servings keep the canonical grams and re-express the count. A household
     * portion starts at one measure and its own gram weight.
     */
    fun chooseUnit(unit: EntryUnit): QuantityDraft =
        if (unit is EntryUnit.Portion) {
            copy(
                unit = unit,
                quantity = 1.0,
                grams = ServingEdit.round2(unit.gramsFor(1.0, servingGrams)),
                notice = null,
            )
        } else {
            copy(
                unit = unit,
                quantity = ServingEdit.round2(unit.countFor(grams, servingGrams)),
                notice = null,
            )
        }

    /** A refusal replaces the notice; the next edit clears it. */
    fun refuse(notice: String): QuantityDraft = copy(notice = notice)

    companion object {
        /** A draft opened on a known gram weight, expressed in [unit]. */
        fun of(
            grams: Double,
            unit: EntryUnit,
            units: List<EntryUnit>,
            servingGrams: Double,
        ): QuantityDraft = QuantityDraft(
            quantity = ServingEdit.round2(unit.countFor(grams, servingGrams)),
            unit = unit,
            units = units,
            servingGrams = servingGrams,
            grams = grams,
        )
    }
}

/** The other standard units' reads of [grams]; the current unit is never repeated. */
fun equivalents(grams: Double, servingGrams: Double, unit: EntryUnit): List<Equivalent> =
    EntryDetail.standardUnits
        .filter { it != unit }
        .map { other ->
            Equivalent(
                count = ServingEdit.round2(other.countFor(grams, servingGrams)),
                label = other.label,
            )
        }
