package xyz.inorganic.quickmenu.data

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import org.lwjgl.glfw.GLFW

class ActionKeybind private constructor(
    val keyCode: Int,
    val scancode: Int,
    val modifiers: Int,
    val isMouse: Boolean
) {
    fun toMutableList(): MutableList<Int> = mutableListOf(keyCode, scancode, modifiers, if (isMouse) 1 else 0)

    fun isDown(client: Minecraft, ignoreModifiers: Boolean = false): Boolean = when {
        isMouse -> ActionKeyCodes.isMouseButtonDown(client, keyCode)
        else -> {
            val key = InputConstants.Type.KEYSYM.getOrCreate(ActionKeyCodes.toNativeKey(keyCode))
            InputConstants.isKeyDown(client.window, key.value) && when {
                ignoreModifiers -> true
                isF3Down(client) && keyCode != GLFW.GLFW_KEY_F3 -> false
                else -> modifiersMatchHeld(
                    modifiers,
                    isCtrlDown(client),
                    isShiftDown(client),
                    isAltDown(client)
                )
            }
        }
    }

    fun displayName(): Component = if (isMouse) {
        Component.translatable("text.quickmenu.mouse_button", keyCode + 1)
    } else {
        Component.literal(displayString())
    }

    private fun displayString(): String {
        val sb = StringBuilder()
        if (modifiers and ActionKeyCodes.MOD_CONTROL != 0) sb.append("Ctrl+")
        if (modifiers and ActionKeyCodes.MOD_SHIFT != 0) sb.append("Shift+")
        if (modifiers and ActionKeyCodes.MOD_ALT != 0) sb.append("Alt+")
        sb.append(
            InputConstants.Type.KEYSYM
                .getOrCreate(ActionKeyCodes.toNativeKey(keyCode))
                .displayName.string
        )
        return sb.toString()
    }

    private fun isCtrlDown(client: Minecraft): Boolean =
        isKeyDown(client, GLFW.GLFW_KEY_LEFT_CONTROL) || isKeyDown(client, GLFW.GLFW_KEY_RIGHT_CONTROL)

    private fun isShiftDown(client: Minecraft): Boolean =
        isKeyDown(client, GLFW.GLFW_KEY_LEFT_SHIFT) || isKeyDown(client, GLFW.GLFW_KEY_RIGHT_SHIFT)

    private fun isAltDown(client: Minecraft): Boolean =
        isKeyDown(client, GLFW.GLFW_KEY_LEFT_ALT) || isKeyDown(client, GLFW.GLFW_KEY_RIGHT_ALT)

    private fun isF3Down(client: Minecraft): Boolean = isKeyDown(client, GLFW.GLFW_KEY_F3)

    private fun isKeyDown(client: Minecraft, key: Int): Boolean =
        InputConstants.isKeyDown(client.window, key)

    companion object {
        fun fromList(list: List<Int>?): ActionKeybind? {
            if (list == null || list.size < 4) return null
            return if (list[3] == 0) keyboard(list[0], list[1], list[2]) else mouse(list[0])
        }

        fun keyboard(storedKey: Int, scancode: Int, modifiers: Int): ActionKeybind =
            ActionKeybind(storedKey, scancode, modifiers, false)

        fun mouse(storedButton: Int): ActionKeybind =
            ActionKeybind(storedButton, 0, 0, true)

        fun modifiersMatchHeld(
            modifiers: Int,
            ctrlDown: Boolean,
            shiftDown: Boolean,
            altDown: Boolean
        ): Boolean {
            val ctrlRequired = modifiers and ActionKeyCodes.MOD_CONTROL != 0
            val shiftRequired = modifiers and ActionKeyCodes.MOD_SHIFT != 0
            val altRequired = modifiers and ActionKeyCodes.MOD_ALT != 0
            return ctrlDown == ctrlRequired && shiftDown == shiftRequired && altDown == altRequired
        }
    }
}
