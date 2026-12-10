package dev.loosewire.lightfare.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FooterNavigationTest {
    @Test
    fun onlyTheRootReadsHome() {
        assertEquals("Home", PanelHistory.ROOT.exitDescription())
        Panel.entries.filterNot { it == Panel.HOME }.forEach { panel ->
            assertEquals(
                "Back",
                PanelHistory.ROOT.push(panel).exitDescription(),
                "${panel.name} should offer a back step",
            )
        }
    }

    @Test
    fun everyOpenedPanelIsNoLongerTheRoot() {
        assertTrue(PanelHistory.ROOT.atRoot)
        assertFalse(PanelHistory.ROOT.push(Panel.DIARY).atRoot)
    }

    @Test
    fun backUnwindsOnePanelAtATime() {
        val diary = PanelHistory.ROOT.push(Panel.DIARY)
        val detail = diary.push(Panel.ENTRY_EDIT)

        assertEquals(listOf(Panel.DIARY), diary.panels)
        assertEquals(listOf(Panel.DIARY, Panel.ENTRY_EDIT), detail.panels)
        // The detail's back step hands control to the diary, which already holds the shorter
        // history; the diary's own back step hands control to the root.
        assertEquals("Back", detail.exitDescription())
        assertEquals("Back", diary.exitDescription())
        assertEquals("Home", PanelHistory.ROOT.exitDescription())
    }
}
