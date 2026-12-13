package dev.loosewire.lightfare.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** What asked for the pull. The window is a property of the trigger, not of the caller. */
enum class SyncTrigger { AUTOMATIC, EXPLICIT, DAY }

/** One inclusive date range on the wire, `device.days`'s only input. */
data class SyncRange(val from: String, val to: String) {
    /** Inclusive day count, the number the contract's 31-day cap is measured in. */
    val days: Int
        get() = (
            ChronoUnit.DAYS.between(LocalDate.parse(from), LocalDate.parse(to)).toInt() + 1
            ).coerceAtLeast(0)

    val singleDay: Boolean get() = from == to
}

/**
 * How far back each trigger asks. The automatic attempt is what an app-open costs, so it keeps the
 * week the app shipped with; an explicit sync is the owner asking for history and takes the
 * contract's whole window. A day pull is one date, from = to.
 */
object SyncWindow {
    const val AUTOMATIC_DAYS = 7

    /** `docs/sync-protocol.md`: a range is at most 31 days. */
    const val EXPLICIT_DAYS = 31

    fun range(trigger: SyncTrigger, today: String, openDate: String? = null): SyncRange =
        when (trigger) {
            SyncTrigger.AUTOMATIC -> ending(today, AUTOMATIC_DAYS)
            SyncTrigger.EXPLICIT -> ending(today, EXPLICIT_DAYS)
            SyncTrigger.DAY -> {
                val date = openDate ?: today
                SyncRange(date, date)
            }
        }

    private fun ending(to: String, days: Int): SyncRange =
        SyncRange(DayKey.shift(to, -(days - 1L)), to)
}

/**
 * The diary day bar's one sync action. It is drawn while sync is on and the open day holds no
 * local rows, and it is absent — never disabled — once the day has something to show. A day pull
 * that arrives with nothing is still an answer: the control stays and the day stays empty.
 */
object SyncDayAction {
    const val IDLE = "SYNC DAY"
    const val BUSY = "SYNCING"

    /** A pull that arrived and found nothing: the day stays empty, and says why. */
    const val NOTHING = "NOTHING ON THE SERVER FOR THIS DAY"

    fun shown(loaded: Boolean, syncOn: Boolean, entries: Int): Boolean =
        loaded && syncOn && entries == 0

    fun label(syncing: Boolean): String = if (syncing) BUSY else IDLE
}
