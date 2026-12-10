package dev.loosewire.lightfare.domain

/** One of the eight water blocks. [fill] is 0..1, so a partial glass keeps its true fraction. */
data class WaterBlock(val fill: Float) {
    val isEmpty: Boolean get() = fill <= 0f
    val isFull: Boolean get() = fill >= 1f
    val isPartial: Boolean get() = fill > 0f && fill < 1f
}

object Water {
    const val DEFAULT_BLOCK_COUNT = 8

    /**
     * Splits the water goal into [count] equal blocks and fills them from the logged millilitres.
     * Each block represents `goalMl / count`, so the last block can be partial.
     */
    fun blocks(
        waterMl: Double,
        goalMl: Double,
        count: Int = DEFAULT_BLOCK_COUNT,
    ): List<WaterBlock> {
        if (count <= 0) return emptyList()
        if (!goalMl.isFinite() || goalMl <= 0.0) return List(count) { WaterBlock(0f) }
        val perBlock = goalMl / count
        val logged = if (waterMl.isFinite()) waterMl.coerceAtLeast(0.0) else 0.0
        return List(count) { index ->
            val fill = ((logged - index * perBlock) / perBlock).coerceIn(0.0, 1.0)
            WaterBlock(fill.toFloat())
        }
    }
}
