package dev.loosewire.lightfare.ui

import com.thelightphone.sdk.ui.LightIcons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * The footer's fixed contract. Every panel carries the same five doors, so navigation is not a
 * per-screen decision; the logged item alone swaps in its two controls.
 */
class FooterSlotsTest {
    private val doors = listOf(
        FooterSlot.HOME,
        FooterSlot.FASTING,
        FooterSlot.QUICK_ADD,
        FooterSlot.LIBRARY,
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
        assertEquals(Panel.FAST, footerTarget(FooterSlot.FASTING))
        assertEquals(Panel.ADD, footerTarget(FooterSlot.QUICK_ADD))
        assertEquals(Panel.LIBRARY, footerTarget(FooterSlot.LIBRARY))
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
            slots.forEach { slot -> assertNotNull(footerGlyph(slot), "no glyph for $slot on $panel") }
            assertEquals(
                if (panel == Panel.ENTRY_EDIT) 2 else 5,
                slots.size,
                "wrong glyph count for $panel",
            )
        }
    }

    @Test
    fun theLibrarySlotIsTheMagnifierNotTheList() {
        assertEquals(FooterGlyph.Sdk(LightIcons.SEARCH), footerGlyph(FooterSlot.LIBRARY))
    }

    @Test
    fun theOtherFourDoorsKeepTheirSdkGlyphs() {
        assertEquals(FooterGlyph.Sdk(LightIcons.ALARM), footerGlyph(FooterSlot.FASTING))
        assertEquals(FooterGlyph.Sdk(LightIcons.ADD), footerGlyph(FooterSlot.QUICK_ADD))
        assertEquals(FooterGlyph.Sdk(LightIcons.SETTINGS), footerGlyph(FooterSlot.SETTINGS))
        assertEquals(FooterGlyph.Local(Glyph.HOUSE), footerGlyph(FooterSlot.HOME))
    }
}
