package dev.loosewire.lightfare.ui

import com.thelightphone.sdk.ui.LightIcons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The footer's fixed contract. Every panel carries the same doors — five while fasting is on,
 * four while it is off — so navigation is not a per-screen decision; the logged item alone swaps
 * in its two controls.
 */
class FooterSlotsTest {
    private val doorsOn = listOf(
        FooterSlot.HOME,
        FooterSlot.DIARY,
        FooterSlot.QUICK_ADD,
        FooterSlot.FASTING,
        FooterSlot.SETTINGS,
    )

    private val doorsOff = listOf(
        FooterSlot.HOME,
        FooterSlot.DIARY,
        FooterSlot.QUICK_ADD,
        FooterSlot.SETTINGS,
    )

    @Test
    fun everyPanelCarriesTheSameFiveDoorsWhileFastingIsOn() {
        Panel.entries.filterNot { it == Panel.ENTRY_EDIT }.forEach { panel ->
            assertEquals(doorsOn, footerSlots(panel, fastingFeatureOn = true), "wrong footer slots for $panel")
        }
    }

    @Test
    fun everyPanelCarriesTheSameFourDoorsWhileFastingIsOff() {
        Panel.entries.filterNot { it == Panel.ENTRY_EDIT }.forEach { panel ->
            assertEquals(doorsOff, footerSlots(panel, fastingFeatureOn = false), "wrong footer slots for $panel")
        }
    }

    @Test
    fun onlyTheLoggedItemChangesItsSlots() {
        listOf(true, false).forEach { on ->
            assertEquals(
                listOf(FooterSlot.TRASH, null, FooterSlot.CHECK),
                footerSlots(Panel.ENTRY_EDIT, on),
            )
        }
    }

    @Test
    fun everyDoorOpensItsOwnPanel() {
        assertEquals(Panel.HOME, footerTarget(FooterSlot.HOME, fastingFeatureOn = true))
        assertEquals(Panel.DIARY, footerTarget(FooterSlot.DIARY, fastingFeatureOn = true))
        assertEquals(Panel.ADD, footerTarget(FooterSlot.QUICK_ADD, fastingFeatureOn = true))
        assertEquals(Panel.FAST, footerTarget(FooterSlot.FASTING, fastingFeatureOn = true))
        assertEquals(Panel.SETTINGS, footerTarget(FooterSlot.SETTINGS, fastingFeatureOn = true))
    }

    @Test
    fun noRouteReachesFastingWhileItIsOff() {
        assertFalse(routeAllowed(Panel.FAST, fastingFeatureOn = false))
        assertNull(footerTarget(FooterSlot.FASTING, fastingFeatureOn = false))
        assertTrue(routeAllowed(Panel.DIARY, fastingFeatureOn = false))
        assertTrue(routeAllowed(Panel.FAST, fastingFeatureOn = true))
    }

    @Test
    fun theItemControlsOpenNoPanel() {
        listOf(true, false).forEach { on ->
            assertNull(footerTarget(FooterSlot.TRASH, on))
            assertNull(footerTarget(FooterSlot.CHECK, on))
        }
    }

    @Test
    fun everyPanelCarriesFiveGlyphsWhenOnAndFourWhenOff() {
        Panel.entries.forEach { panel ->
            listOf(true, false).forEach { on ->
                val slots = footerSlots(panel, on).filterNotNull()
                slots.forEach { slot ->
                    // Every navigation slot and the trash have an SDK drawable; the check is drawn.
                    if (slot != FooterSlot.CHECK) {
                        assertNotNull(footerIcon(slot), "no icon for $slot on $panel")
                    }
                }
                assertEquals(
                    when {
                        panel == Panel.ENTRY_EDIT -> 2
                        on -> 5
                        else -> 4
                    },
                    slots.size,
                    "wrong glyph count for $panel while fasting on=$on",
                )
            }
        }
    }

    @Test
    fun theDiarySlotIsTheListNotTheSearch() {
        assertEquals(LightIcons.LIST, footerIcon(FooterSlot.DIARY))
        assertNotEquals(LightIcons.SEARCH, footerIcon(FooterSlot.DIARY))
    }

    @Test
    fun everyNavigationDoorUsesAnSdkGlyph() {
        doorsOn.forEach { slot ->
            assertNotNull(footerIcon(slot), "no SDK glyph for $slot")
        }
        assertEquals(LightIcons.ACCEPT, footerIcon(FooterSlot.HOME))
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
