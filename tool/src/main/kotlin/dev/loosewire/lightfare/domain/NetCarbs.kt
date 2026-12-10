package dev.loosewire.lightfare.domain

object NetCarbs {
    /**
     * Net carbohydrate is carbohydrate minus fibre, floored at zero. Either input being unknown
     * makes the result unknown: missing is never zero.
     */
    fun netCarbohydrateG(carbohydrateG: Double?, fibreG: Double?): Double? {
        if (carbohydrateG == null || fibreG == null) return null
        return (carbohydrateG - fibreG).coerceAtLeast(0.0)
    }
}
