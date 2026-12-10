package dev.loosewire.lightfare.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * The footer's per-panel contract. A control for the panel already open would be a dead target,
 * so the map is pinned here rather than only visible on a screenshot.
 */
class FooterSlotsTest {
    @Test
    fun homeCarriesFastingQuickAddAndDiary() {
        assertEquals(
            listOf(FooterSlot.FASTING, FooterSlot.QUICK_ADD, FooterSlot.DIARY),
            footerSlots(Panel.HOME),
        )
        assertNotNull(footerSlots(Panel.HOME).first(), "the root left slot is never empty")
    }

    @Test
    fun diaryReplacesTheDiaryControlWithFasting() {
        assertEquals(
            listOf(FooterSlot.BACK, FooterSlot.QUICK_ADD, FooterSlot.FASTING),
            footerSlots(Panel.DIARY),
        )
        // A past day accepts no new food; the slot stays empty rather than opening a dead add.
        assertEquals(
            listOf(FooterSlot.BACK, null, FooterSlot.FASTING),
            footerSlots(Panel.DIARY, quickAddAllowed = false),
        )
    }

    @Test
    fun foodDetailCarriesOnlyDeleteAndSave() {
        val slots = footerSlots(Panel.ENTRY_EDIT)
        assertEquals(listOf(FooterSlot.DELETE, null, FooterSlot.SAVE), slots)
        assertEquals(
            listOf(FooterSlot.CANCEL_DELETE, null, FooterSlot.CONFIRM_DELETE),
            footerSlots(Panel.ENTRY_EDIT, confirmingDelete = true),
        )
    }

    @Test
    fun everyOtherPanelKeepsBackQuickAddAndDiary() {
        val others = Panel.entries - Panel.HOME - Panel.DIARY - Panel.ENTRY_EDIT
        others.forEach { panel ->
            assertEquals(
                listOf(FooterSlot.BACK, FooterSlot.QUICK_ADD, FooterSlot.DIARY),
                footerSlots(panel),
                "wrong footer slots for $panel",
            )
        }
    }

    @Test
    fun homeDoesNotRepeatTheDiaryControlOnTheDiaryPanel() {
        assertNull(footerSlots(Panel.DIARY)[2].takeIf { it == FooterSlot.DIARY })
    }
}
