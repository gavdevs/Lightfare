package dev.loosewire.lightfare.domain

/** What a typed amount became: a positive number, or a specific reason it was refused. */
sealed interface AmountResult {
    data class Accepted(val value: Double) : AmountResult
    data class Refused(val notice: String) : AmountResult
}

/**
 * One parse for every typed amount, so the add flow and the logged item share the same rule and
 * the same notices. The text is trimmed; `NaN`, infinities, zero and negatives are refused.
 */
object AmountEdit {
    const val NOT_A_NUMBER = "ENTER A NUMBER"
    const val NOT_POSITIVE = "AMOUNT MUST BE ABOVE ZERO"

    fun parse(text: String): AmountResult {
        val value = text.trim().toDoubleOrNull()
        return when {
            value == null || !value.isFinite() -> AmountResult.Refused(NOT_A_NUMBER)
            value <= 0.0 -> AmountResult.Refused(NOT_POSITIVE)
            else -> AmountResult.Accepted(value)
        }
    }
}
