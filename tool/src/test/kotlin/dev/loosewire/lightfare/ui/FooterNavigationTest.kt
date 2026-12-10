package dev.loosewire.lightfare.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class FooterNavigationTest {
    @Test
    fun homeIsTheOnlyPanelWhoseLeftSlotStartsAFast() {
        assertEquals("FAST", Panel.HOME.leftFooterLabel())
    }

    @Test
    fun everyOtherPanelExitsThroughHome() {
        Panel.entries.filterNot { it == Panel.HOME }.forEach { panel ->
            assertEquals("HOME", panel.leftFooterLabel(), panel.name)
        }
    }
}
