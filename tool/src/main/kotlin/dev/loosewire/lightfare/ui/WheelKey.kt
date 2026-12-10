package dev.loosewire.lightfare.ui

import android.view.KeyEvent

/**
 * The LP3 wheel is an optical sensor, not a rotary encoder: it emits one DOWN+UP key pair per
 * notch. LightOS relabels the scancodes as `WHEEL_CCW`, `WHEEL_CW` and `WHEEL_CLICK`; the scan
 * codes are the hardware fallback for builds whose label table lacks them.
 */
internal enum class WheelKey { UP, DOWN, CLICK }

/** Two sensor notches make one thumb-felt detent, so a step counts detents, not notches. */
internal const val WHEEL_NOTCHES_PER_STEP = 2

internal object WheelKeys {
    private const val SCAN_UP = 19 // KEY_R on the Pixart sensor
    private const val SCAN_DOWN = 20 // KEY_T on the Pixart sensor
    private const val SCAN_CLICK = 66 // F8 on the board's buttons
    private const val PIXART = "Pixart pat9126ja"

    private val labels: Map<Int, WheelKey> by lazy {
        buildMap {
            label("WHEEL_CCW")?.let { put(it, WheelKey.UP) }
            label("WHEEL_CW")?.let { put(it, WheelKey.DOWN) }
            label("WHEEL_CLICK")?.let { put(it, WheelKey.CLICK) }
        }
    }

    /** Which wheel control produced [event], or null when it is an ordinary key. */
    fun of(event: KeyEvent): WheelKey? {
        labels[event.keyCode]?.let { return it }
        val device = event.device?.name ?: return null
        return when (event.scanCode) {
            SCAN_UP -> WheelKey.UP.takeIf { device == PIXART }
            SCAN_DOWN -> WheelKey.DOWN.takeIf { device == PIXART }
            SCAN_CLICK -> WheelKey.CLICK.takeIf { device.startsWith("gpio", ignoreCase = true) }
            else -> null
        }
    }

    private fun label(name: String): Int? =
        runCatching { KeyEvent.keyCodeFromString(name) }
            .getOrNull()
            ?.takeIf { it != KeyEvent.KEYCODE_UNKNOWN }
}
