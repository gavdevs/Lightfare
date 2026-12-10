package dev.loosewire.lightfare.ui

import com.thelightphone.sdk.ui.LightIcons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class FooterNavigationTest {
    @Test
    fun homeIsTheOnlyPanelWhoseLeftSlotStartsAFast() {
        assertSame(LightIcons.ALARM, Panel.HOME.leftFooterIcon())
        assertEquals("Fasting", Panel.HOME.leftFooterDescription())
    }

    @Test
    fun everyOtherPanelExitsThroughOneBackGlyph() {
        Panel.entries.filterNot { it == Panel.HOME }.forEach { panel ->
            assertSame(LightIcons.BACK, panel.leftFooterIcon(), panel.name)
            assertEquals("Back", panel.leftFooterDescription(), panel.name)
        }
    }

    @Test
    fun backIsDescribedForEveryExit() {
        Panel.entries.forEach { panel ->
            assertEquals(
                true,
                panel.leftFooterDescription().isNotBlank(),
                "${panel.name} has no spoken name for its exit",
            )
        }
    }
}
