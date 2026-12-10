package dev.loosewire.lightfare

import com.thelightphone.sdk.EntryPoint
import com.thelightphone.sdk.LightAlert
import com.thelightphone.sdk.LightEntryPoint

/**
 * A fasting completion alert has done its job when it reaches the user: dismiss the notification
 * so LightOS stops bringing the tool back, but leave the fast itself open. Reaching the window is
 * not the same as ending the fast, and the elapsed clock keeps counting until the user ends it.
 */
@EntryPoint
object ToolEntryPoint : LightEntryPoint {
    override suspend fun onAlert(alert: LightAlert): Boolean {
        alert.dismiss()
        return true
    }
}
