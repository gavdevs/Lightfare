package dev.loosewire.lightfare.data

import com.thelightphone.sdk.LightNotifications
import dev.loosewire.lightfare.domain.Fasting

/** The slice of alerts fasting needs, kept narrow so the scheduling decisions are unit-testable. */
interface FastAlertSink {
    fun schedule(id: String, triggerAtMillis: Long, title: String, text: String)

    fun cancel(id: String)

    fun canPost(): Boolean
}

/** The SDK's alert scheduler. A refused permission or a missing alarm grant never throws here. */
class LightFastAlertSink(private val notifications: LightNotifications) : FastAlertSink {
    override fun schedule(id: String, triggerAtMillis: Long, title: String, text: String) {
        runCatching { notifications.schedule(id, triggerAtMillis, title, text) }
    }

    override fun cancel(id: String) {
        runCatching { notifications.cancel(id) }
    }

    override fun canPost(): Boolean =
        runCatching { notifications.canPostNotifications() }.getOrDefault(false)
}

/**
 * One alert per fast, at `start + window`. Scheduling the same id replaces the pending alert, and
 * a null sink (no permission or no notifications surface) leaves fasting itself untouched.
 */
class FastAlerts(private val sink: FastAlertSink?) {
    fun schedule(fast: FastEntity) {
        val sink = sink ?: return
        val trigger = Fasting.alertTriggerMillis(fast.startMillis, fast.presetHours) ?: return
        sink.schedule(
            id = Fasting.alertId(fast.id),
            triggerAtMillis = trigger,
            title = Fasting.ALERT_TITLE,
            text = Fasting.alertText(fast.presetHours),
        )
    }

    fun cancel(fastId: Long) {
        sink?.cancel(Fasting.alertId(fastId))
    }

    fun canAlert(): Boolean = sink?.canPost() ?: false
}
