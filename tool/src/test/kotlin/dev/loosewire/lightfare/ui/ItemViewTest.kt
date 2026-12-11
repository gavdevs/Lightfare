package dev.loosewire.lightfare.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The logged item's two action-row controls and the back control that cancels. */
class ItemViewTest {
    @Test
    fun theFirstTrashPressArmsTheDelete() {
        assertEquals(ItemWrite.ARM, itemWrite(ItemControl.TRASH, armed = false))
    }

    @Test
    fun theSecondTrashPressDeletes() {
        assertEquals(ItemWrite.DELETE, itemWrite(ItemControl.TRASH, armed = true))
    }

    @Test
    fun theCheckSaves() {
        assertEquals(ItemWrite.SAVE, itemWrite(ItemControl.CHECK, armed = false))
        assertEquals(ItemWrite.SAVE, itemWrite(ItemControl.CHECK, armed = true))
    }

    @Test
    fun cancelWritesNothing() {
        assertNull(itemWrite(ItemControl.BACK, armed = false))
        assertNull(itemWrite(ItemControl.BACK, armed = true))
    }
}
