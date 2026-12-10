package dev.loosewire.lightfare.ui

import com.thelightphone.sdk.ui.LightIcons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * The footer's fixed contract. Every panel carries the same five doors, so navigation is not a
 * per-screen decision; the logged item alone swaps in its two controls.
 */
class FooterSlotsTest {
    private val doors = listOf(
        FooterSlot.HOME,
        FooterSlot.DIARY,
        FooterSlot.QUICK_ADD,
        FooterSlot.FASTING,
        FooterSlot.SETTINGS,
    )

    @Test
    fun everyPanelCarriesTheSameFiveDoorsInTheSameOrder() {
        Panel.entries.filterNot { it == Panel.ENTRY_EDIT }.forEach { panel ->
            assertEquals(doors, footerSlots(panel), "wrong footer slots for $panel")
        }
    }

    @Test
    fun onlyTheLoggedItemChangesItsSlots() {
        assertEquals(
            listOf(FooterSlot.TRASH, null, FooterSlot.CHECK),
            footerSlots(Panel.ENTRY_EDIT),
        )
    }

    @Test
    fun everyDoorOpensItsOwnPanel() {
        assertEquals(Panel.HOME, footerTarget(FooterSlot.HOME))
        assertEquals(Panel.DIARY, footerTarget(FooterSlot.DIARY))
        assertEquals(Panel.ADD, footerTarget(FooterSlot.QUICK_ADD))
        assertEquals(Panel.FAST, footerTarget(FooterSlot.FASTING))
        assertEquals(Panel.SETTINGS, footerTarget(FooterSlot.SETTINGS))
    }

    @Test
    fun theItemControlsOpenNoPanel() {
        assertNull(footerTarget(FooterSlot.TRASH))
        assertNull(footerTarget(FooterSlot.CHECK))
    }

    @Test
    fun everyPanelCarriesFiveGlyphs() {
        Panel.entries.forEach { panel ->
            val slots = footerSlots(panel).filterNotNull()
            slots.forEach { slot ->
                // Every navigation slot and the trash have an SDK drawable; the check is drawn.
                if (slot != FooterSlot.CHECK) assertNotNull(footerIcon(slot), "no icon for $slot on $panel")
            }
            assertEquals(
                if (panel == Panel.ENTRY_EDIT) 2 else 5,
                slots.size,
                "wrong glyph count for $panel",
            )
        }
    }

    @Test
    fun theDiarySlotIsTheListNotTheSearch() {
        assertEquals(LightIcons.LIST, footerIcon(FooterSlot.DIARY))
        assertNotEquals(LightIcons.SEARCH, footerIcon(FooterSlot.DIARY))
    }

    @Test
    fun everyNavigationDoorUsesAnSdkGlyph() {
        doors.forEach { slot ->
            assertNotNull(footerIcon(slot), "no SDK glyph for $slot")
        }
        assertEquals(LightIcons.LIGHT_LOGO, footerIcon(FooterSlot.HOME))
        assertEquals(LightIcons.ADD, footerIcon(FooterSlot.QUICK_ADD))
        assertEquals(LightIcons.ALARM, footerIcon(FooterSlot.FASTING))
        assertEquals(LightIcons.SETTINGS, footerIcon(FooterSlot.SETTINGS))
    }

    @Test
    fun theItemViewKeepsItsTrashAndCheck() {
        assertEquals(LightIcons.TRASH, footerIcon(FooterSlot.TRASH))
        assertNull(footerIcon(FooterSlot.CHECK))
    }
}
