package dev.loosewire.lightfare.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class FooterNavigationTest {
    @Test
    fun aDoorClearsTheStackItWasTappedFrom() {
        val diary = PanelHistory.ROOT.push(Panel.DIARY)
        val copy = diary.push(Panel.COPY)

        assertEquals(listOf(Panel.LIBRARY), copy.rooted(Panel.LIBRARY).panels)
        assertEquals(listOf(Panel.SETTINGS), diary.rooted(Panel.SETTINGS).panels)
        assertEquals(listOf(Panel.FAST), PanelHistory.ROOT.rooted(Panel.FAST).panels)
    }

    @Test
    fun backUnwindsOnePanelAtATime() {
        val diary = PanelHistory.ROOT.push(Panel.DIARY)
        val detail = diary.push(Panel.ENTRY_EDIT)

        assertEquals(listOf(Panel.DIARY), diary.panels)
        assertEquals(listOf(Panel.DIARY, Panel.ENTRY_EDIT), detail.panels)
    }
}
