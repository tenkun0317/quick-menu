package xyz.inorganic.quickmenu.other

import xyz.inorganic.quickmenu.data.ActionButtonData
import xyz.inorganic.quickmenu.data.command_actions.KeybindActionData
import xyz.inorganic.quickmenu.data.command_actions.KeyPressMode
import xyz.inorganic.quickmenu.data.command_actions.MacroActionData
import xyz.inorganic.quickmenu.data.command_actions.SleepActionData
import xyz.inorganic.quickmenu.macros.MacroExecutor

object ActionExecutor {
    private class Execution(val button: ActionButtonData) {
        var index = 0
        var remainingTicks = 0
        val heldKeys = mutableSetOf<String>()
        var looping = false
        var completedPasses = 0
    }

    private val executions = mutableListOf<Execution>()

    fun submit(button: ActionButtonData, looping: Boolean = false) {
        val removed = executions.filter { it.button === button }
        executions.removeAll { it.button === button }
        removed.forEach { releaseHeld(it) }
        val exec = Execution(button)
        exec.looping = looping
        executions.add(exec)
        runForward(exec)
        if (exec.index >= button.actions.size && !looping) {
            executions.remove(exec)
            releaseHeld(exec)
        }
    }

    fun advance() {
        val iterator = executions.iterator()
        while (iterator.hasNext()) {
            val exec = iterator.next()
            if (exec.remainingTicks > 0) {
                exec.remainingTicks--
            } else if (exec.looping && exec.index >= exec.button.actions.size) {
                exec.index = 0
                exec.completedPasses++
                runForward(exec)
            } else {
                runForward(exec)
            }
            if (exec.index >= exec.button.actions.size && !exec.looping) {
                iterator.remove()
                releaseHeld(exec)
            }
        }
    }

    fun cancel(button: ActionButtonData) {
        MacroExecutor.stop(button)
        val removed = executions.filter { it.button === button }
        executions.removeAll { it.button === button }
        removed.forEach { releaseHeld(it) }
    }

    fun cancelAll() {
        val removed = executions.toList()
        executions.clear()
        removed.forEach { MacroExecutor.stop(it.button); releaseHeld(it) }
    }

    private fun releaseHeld(exec: Execution) {
        for (translationKey in exec.heldKeys) {
            KeybindHandler.releaseKey(translationKey)
        }
        exec.heldKeys.clear()
    }

    private fun runForward(exec: Execution) {
        val actions = exec.button.actions
        while (exec.index < actions.size) {
            val action = actions[exec.index]
            exec.index++
            if (action is SleepActionData) {
                if (action.ticks > 0) {
                    exec.remainingTicks = action.ticks
                    return
                }
            } else {
                if (action is MacroActionData) {
                    if (exec.completedPasses == 0 || !MacroExecutor.isRunning(exec.button)) {
                        MacroExecutor.toggle(exec.button, action)
                    }
                    continue
                }
                action.run()
                if (action is KeybindActionData && action.mode == KeyPressMode.PRESS) {
                    exec.heldKeys.add(action.translationKey)
                }
            }
        }
    }
}