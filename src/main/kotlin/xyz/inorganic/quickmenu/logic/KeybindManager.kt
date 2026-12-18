package xyz.inorganic.quickmenu.logic

import net.minecraft.client.Minecraft
import xyz.inorganic.quickmenu.QuickMenu
import xyz.inorganic.quickmenu.data.ActionKeybind
import xyz.inorganic.quickmenu.data.ActionKeyCodes
import xyz.inorganic.quickmenu.data.ExecutionMode
import xyz.inorganic.quickmenu.data.KeybindMatch
import xyz.inorganic.quickmenu.mixins.KeyBindingMixin
import xyz.inorganic.quickmenu.macros.MacroExecutor
import xyz.inorganic.quickmenu.macros.MacroUseHold
import xyz.inorganic.quickmenu.other.ActionButtonDataHandler
import xyz.inorganic.quickmenu.other.ActionExecutor
import xyz.inorganic.quickmenu.other.KeybindHandler
import xyz.inorganic.quickmenu.other.ModConfig
import xyz.inorganic.quickmenu.other.ModKeybindings
import xyz.inorganic.quickmenu.ui.MainUI
import xyz.inorganic.quickmenu.ui.RadialMenuUI
import org.lwjgl.glfw.GLFW
import com.mojang.blaze3d.platform.InputConstants

object KeybindManager {
    private val MODIFIER_KEY_CODES = setOf(
        GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_KEY_RIGHT_CONTROL,
        GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT,
        GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_KEY_RIGHT_ALT,
        GLFW.GLFW_KEY_F3
    )

    private var menuKeyPressed = false
    private var menuOpenedByHold = false
    private var radialKeyPressed = false
    private var macroStopKeyPressed = false
    private var radialHoveredAction: xyz.inorganic.quickmenu.data.ActionButtonData? = null

    fun onClientTick(client: Minecraft) {
        handleMenuKey(client)
        handleRadialKey(client)
        handleMacroStopKey(client)
        ActionButtonDataHandler.onClientTick(client)
        
        handleActionKeys(client)

        KeybindHandler.runQueue()

        ActionExecutor.advance()

        MacroUseHold.update(client.player)

        MacroExecutor.advanceAll()
    }

    private fun isBindDown(client: Minecraft, key: InputConstants.Key): Boolean {
        return if (key.type == InputConstants.Type.MOUSE) {
            ActionKeyCodes.isMouseButtonDown(client, ActionKeyCodes.toStoredMouseButton(key.value))
        } else {
            InputConstants.isKeyDown(client.window, key.value)
        }
    }

    private fun handleMenuKey(client: Minecraft) {
        val rawKey = (ModKeybindings.menuOpenKeybinding as KeyBindingMixin).key
        val isDown = isBindDown(client, rawKey)
        val allowModifiers = QuickMenu.CONFIG.menuKeyAllowModifiers

        if (QuickMenu.CONFIG.menuOpenMode == ModConfig.MenuOpenMode.HOLD) {
            if (isDown) {
                if (client.gui.screen() == null && (allowModifiers || !isModifierHeld(rawKey, client))) {
                    client.gui.setScreen(MainUI())
                    menuOpenedByHold = true
                }
            } else if (menuOpenedByHold) {
                if (client.gui.screen() is MainUI) {
                    (client.gui.screen() as MainUI).runHoveredAction()
                    client.gui.setScreen(null)
                }
                menuOpenedByHold = false
            }
            return
        }

        if (isDown) {
            if (!menuKeyPressed) {
                menuKeyPressed = true
                if (client.gui.screen() is MainUI) {
                    client.gui.setScreen(null)
                } else if (client.gui.screen() == null && (allowModifiers || !isModifierHeld(rawKey, client))) {
                    client.gui.setScreen(MainUI())
                }
            }
        } else {
            menuKeyPressed = false
        }
    }

    private fun handleRadialKey(client: Minecraft) {
        val rawKey = (ModKeybindings.radialOpenKeybinding as KeyBindingMixin).key
        val isDown = isBindDown(client, rawKey)
        val allowModifiers = QuickMenu.CONFIG.radialKeyAllowModifiers

        if (isDown) {
            if (!radialKeyPressed && client.gui.screen() == null && (allowModifiers || !isModifierHeld(rawKey, client))) {
                client.gui.setScreen(RadialMenuUI())
            }
            radialKeyPressed = true
        } else {
            if (client.gui.screen() is RadialMenuUI) {
                val screen = client.gui.screen() as RadialMenuUI
                screen.handleKeyRelease()
            }
            radialKeyPressed = false
        }
    }

    private fun handleMacroStopKey(client: Minecraft) {
        val rawKey = (ModKeybindings.macroStopKeybinding as KeyBindingMixin).key
        val isDown = isBindDown(client, rawKey)

        if (isDown && !macroStopKeyPressed) {
            if (!isModifierHeld(rawKey, client)) {
                MacroExecutor.emergencyStop()
            }
            macroStopKeyPressed = true
        } else if (!isDown) {
            macroStopKeyPressed = false
        }
    }

    private fun isModifierHeld(boundKey: InputConstants.Key, client: Minecraft): Boolean {
        if (boundKey.type == InputConstants.Type.KEYSYM &&
            boundKey.value in MODIFIER_KEY_CODES
        ) {
            return false
        }
        val w = client.window
        return InputConstants.isKeyDown(w, GLFW.GLFW_KEY_LEFT_CONTROL) ||
            InputConstants.isKeyDown(w, GLFW.GLFW_KEY_RIGHT_CONTROL) ||
            InputConstants.isKeyDown(w, GLFW.GLFW_KEY_LEFT_SHIFT) ||
            InputConstants.isKeyDown(w, GLFW.GLFW_KEY_RIGHT_SHIFT) ||
            InputConstants.isKeyDown(w, GLFW.GLFW_KEY_LEFT_ALT) ||
            InputConstants.isKeyDown(w, GLFW.GLFW_KEY_RIGHT_ALT)
    }

    private fun handleActionKeys(client: Minecraft) {
        val screenOpen = client.gui.screen() != null

        ActionButtonDataHandler.actions.forEach { actionData ->
            val binds = actionData.allKeybinds().mapNotNull { ActionKeybind.fromList(it) }
            if (binds.isEmpty()) {
                actionData.keyPressed = false
                return@forEach
            }

            val down = when (actionData.keybindMatch) {
                KeybindMatch.ANY -> binds.any { it.isDown(client, actionData.ignoreModifiers) }
                KeybindMatch.ALL -> binds.all { it.isDown(client, actionData.ignoreModifiers) }
            }
            val wasPressed = actionData.keyPressed
            actionData.keyPressed = down

            val shouldRun = down && !wasPressed

            when (actionData.executionMode) {
                ExecutionMode.RUN_ONCE -> {
                    if (shouldRun && !screenOpen) {
                        actionData.run(isKeybind = true)
                    }
                }
                ExecutionMode.WHILE_HELD -> {
                    if (shouldRun && !screenOpen) {
                        actionData.run(isKeybind = true, looping = true)
                    }
                    if (!down && wasPressed) {
                        actionData.toggleActive = false
                        ActionExecutor.cancel(actionData)
                    }
                }
                ExecutionMode.TOGGLE -> {
                    if (shouldRun && !screenOpen) {
                        if (actionData.toggleActive) {
                            actionData.toggleActive = false
                            ActionExecutor.cancel(actionData)
                        } else {
                            actionData.toggleActive = true
                            actionData.run(isKeybind = true, looping = true)
                        }
                    }
                }
            }
        }
    }
}
