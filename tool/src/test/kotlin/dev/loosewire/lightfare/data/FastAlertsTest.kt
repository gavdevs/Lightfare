package dev.loosewire.lightfare.data

import dev.loosewire.lightfare.domain.Fasting
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class FastAlertsTest {
    private data class Sent(
        val id: String,
        val triggerAtMillis: Long,
        val title: String,
        val text: String,
    )

    private class RecordingSink : FastAlertSink {
        val scheduled = mutableListOf<Sent>()
        val cancelled = mutableListOf<String>()
        var canPost = true

        override fun schedule(id: String, triggerAtMillis: Long, title: String, text: String) {
            scheduled += Sent(id, triggerAtMillis, title, text)
        }

        override fun cancel(id: String) {
            cancelled += id
        }

        override fun canPost(): Boolean = canPost
    }

    private val start = 1_000_000L
    private val hour = 3_600_000L

    @Test
    fun oneAlertPerFastAtTheWindowEnd() {
        val sink = RecordingSink()
        FastAlerts(sink).schedule(FastEntity(id = 7, startMillis = start, endMillis = null, presetHours = 16))

        assertEquals(
            listOf(
                Sent(
                    id = "fast-7",
                    triggerAtMillis = start + 16 * hour,
                    title = "FAST COMPLETE",
                    text = "16H · EATING WINDOW OPEN",
                ),
            ),
            sink.scheduled,
        )
    }

    @Test
    fun aNewWindowReschedulesTheSameFastFromItsRealStart() {
        val sink = RecordingSink()
        val alerts = FastAlerts(sink)
        alerts.schedule(FastEntity(id = 7, startMillis = start, endMillis = null, presetHours = 16))
        alerts.cancel(7)
        alerts.schedule(FastEntity(id = 7, startMillis = start, endMillis = null, presetHours = 18))

        assertEquals(listOf("fast-7", "fast-7"), sink.scheduled.map { it.id })
        assertEquals(start + 16 * hour, sink.scheduled[0].triggerAtMillis)
        assertEquals(start + 18 * hour, sink.scheduled[1].triggerAtMillis)
        assertEquals(listOf("fast-7"), sink.cancelled)
    }

    @Test
    fun endingEarlyCancelsTheFastAlert() {
        val sink = RecordingSink()
        FastAlerts(sink).cancel(42)
        assertEquals(listOf(Fasting.alertId(42)), sink.cancelled)
    }

    @Test
    fun aRefusedNotificationPermissionNeverThrowsOrBlocksFasting() {
        val sink = RecordingSink().apply { canPost = false }
        val alerts = FastAlerts(sink)
        alerts.schedule(FastEntity(id = 1, startMillis = start, endMillis = null, presetHours = 12))
        alerts.cancel(1)
        assertFalse(alerts.canAlert())

        val absent = FastAlerts(null)
        absent.schedule(FastEntity(id = 1, startMillis = start, endMillis = null, presetHours = 12))
        absent.cancel(1)
        assertFalse(absent.canAlert())
    }
}
