package xyz.inorganic.quickmenu.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ActionKeybindTest {

    @Test
    fun `roundtrips keyboard binding`() {
        val mods = ActionKeyCodes.MOD_CONTROL or ActionKeyCodes.MOD_SHIFT
        val keybind = ActionKeybind.keyboard(75, 44, mods)
        val list = keybind.toMutableList()
        assertEquals(listOf(75, 44, mods, 0), list)

        val restored = ActionKeybind.fromList(list)!!
        assertEquals(75, restored.keyCode)
        assertEquals(44, restored.scancode)
        assertEquals(mods, restored.modifiers)
        assertFalse(restored.isMouse)
    }

    @Test
    fun `roundtrips mouse binding`() {
        val keybind = ActionKeybind.mouse(2)
        val list = keybind.toMutableList()
        assertEquals(listOf(2, 0, 0, 1), list)

        val restored = ActionKeybind.fromList(list)!!
        assertEquals(2, restored.keyCode)
        assertTrue(restored.isMouse)
    }

    @Test
    fun `rejects incomplete lists`() {
        assertNull(ActionKeybind.fromList(null))
        assertNull(ActionKeybind.fromList(emptyList()))
        assertNull(ActionKeybind.fromList(listOf(1, 2, 3)))
    }

    @Test
    fun `modifier match requires exact state`() {
        val mods = ActionKeyCodes.MOD_CONTROL
        assertTrue(ActionKeybind.modifiersMatchHeld(mods, ctrlDown = true, shiftDown = false, altDown = false))
        assertFalse(ActionKeybind.modifiersMatchHeld(mods, ctrlDown = false, shiftDown = false, altDown = false))
        assertFalse(ActionKeybind.modifiersMatchHeld(mods, ctrlDown = true, shiftDown = true, altDown = false))

        val none = 0
        assertTrue(ActionKeybind.modifiersMatchHeld(none, ctrlDown = false, shiftDown = false, altDown = false))
        assertFalse(ActionKeybind.modifiersMatchHeld(none, ctrlDown = true, shiftDown = false, altDown = false))

        val all = ActionKeyCodes.MOD_CONTROL or ActionKeyCodes.MOD_SHIFT or ActionKeyCodes.MOD_ALT
        assertTrue(ActionKeybind.modifiersMatchHeld(all, ctrlDown = true, shiftDown = true, altDown = true))
        assertFalse(ActionKeybind.modifiersMatchHeld(all, ctrlDown = true, shiftDown = true, altDown = false))
    }
}
