package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WeightLogTest {
    @Test
    fun theBodyWeightFollowsTheLatestDatedWeighIn() {
        val rows = listOf(
            "2026-12-09" to 129.0,
            "2026-12-13" to 128.4,
            "2026-12-10" to 128.8,
        )

        assertEquals(128.4, WeightLog.latestKg(rows))
    }

    @Test
    fun aBackDatedRowNeverWinsOverALaterOne() {
        // Saving Friday after Sunday's weigh-in must not roll the targets back.
        val rows = listOf(
            "2026-12-13" to 128.4,
            "2026-12-11" to 128.9,
        )

        assertEquals(128.4, WeightLog.latestKg(rows))
    }

    @Test
    fun anEmptyLogHasNoBodyWeight() {
        assertNull(WeightLog.latestKg(emptyList()))
    }
}
