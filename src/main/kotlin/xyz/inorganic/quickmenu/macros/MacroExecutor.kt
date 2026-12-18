package xyz.inorganic.quickmenu.macros

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import org.luaj.vm2.LuaError
import org.luaj.vm2.LuaValue
import xyz.inorganic.quickmenu.QuickMenu
import xyz.inorganic.quickmenu.data.ActionButtonData
import xyz.inorganic.quickmenu.data.command_actions.MacroActionData
import xyz.inorganic.quickmenu.macros.lua.LuaMacroInstance
import xyz.inorganic.quickmenu.macros.lua.LuaSandbox
import xyz.inorganic.quickmenu.macros.lua.MacroCompiler
import xyz.inorganic.quickmenu.other.KeybindHandler

object MacroExecutor {

    private data class Entry(
        val owner: ActionButtonData?,
        val instance: LuaMacroInstance,
        val startTick: Long
    ) {
        val ownerName: String
            get() = instance.name

        val heldKeys = mutableSetOf<String>()

        var stopAfterTick: Long? = null
    }

    private class PassiveCondition(
        val fn: LuaValue,
        val limiter: LuaSandbox.InstructionLimiter,
        var lastResult: Boolean = false
    )

    private val entries = mutableListOf<Entry>()

    private val passives = mutableMapOf<String, PassiveCondition>()

    private const val MAX_PASSIVES = 32

    private const val PASSIVE_STOP_GRACE_TICKS = 4L

    private var currentEntry: Entry? = null

    private var tickCounter = 0L

    private val maxRunTicks: Long
        get() = QuickMenu.CONFIG.macroMaxRunSeconds * 20L

    private const val MAX_INSTANCES = 64

    fun toggle(owner: ActionButtonData, action: MacroActionData) {
        val existing = entries.firstOrNull { it.owner === owner }
        if (existing != null) {
            stopEntry(existing)
            passives.remove(owner.name)
        } else if (passives.containsKey(owner.name)) {
            passives.remove(owner.name)
        } else {
            start(owner, owner.name, action.script)
        }
    }

    fun testRun(script: String) {
        entries.filter { it.owner == null }.forEach { removeEntry(it) }
        passives.remove("test")
        start(null, "test", script)
    }

    fun stopTest() {
        entries.removeAll { it.owner == null }
    }

    fun testRunning(): Boolean {
        return entries.any { it.owner == null }
    }

    fun stop(owner: ActionButtonData) {
        val existing = entries.firstOrNull { it.owner === owner }
        if (existing != null) stopEntry(existing)
        passives.remove(owner.name)
    }

    fun runNamed(name: String, args: List<String>): Boolean {
        val macro = MacroRegistry.resolve(name) ?: return false
        if (entries.size >= MAX_INSTANCES) return false
        start(null, name, macro.script, args)
        return true
    }

    fun stopNamed(name: String) {
        val button = MacroRegistry.resolveButton(name) ?: return
        stop(button)
    }

    private fun start(owner: ActionButtonData?, name: String, script: String, args: List<String> = emptyList()) {
        val (instance, error) = MacroCompiler.newInstance(
            name, script, ClientLuaApi, args,
            instructionBudget = QuickMenu.CONFIG.macroMaxStepsPerTick
        )
        if (instance == null) {
            error?.let {
                sendMessage(Component.translatable("quickmenu.macro.msg.parse_failed", it.toComponent()))
            }
            return
        }
        entries.add(Entry(owner, instance, tickCounter))
    }

    private fun stopEntry(entry: Entry) {
        entry.instance.alive = false
        entry.instance.error = null
        removeEntry(entry)
    }

    private fun removeEntry(entry: Entry) {
        entry.heldKeys.forEach { KeybindHandler.releaseKey(it) }
        entry.heldKeys.clear()
        entries.remove(entry)
    }

    fun noteHeldKey(key: String) {
        currentEntry?.heldKeys?.add(key)
    }

    fun forgetHeldKey(key: String) {
        currentEntry?.heldKeys?.remove(key)
    }

    fun notePassiveCondition(fn: LuaValue?) {
        val entry = currentEntry ?: return
        if (fn == null || fn.isnil()) {
            passives.remove(entry.ownerName)
            return
        }
        if (!fn.isfunction()) return
        if (!passives.containsKey(entry.ownerName) && passives.size >= MAX_PASSIVES) {
            sendMessage(Component.translatable("quickmenu.macro.msg.passive_limit"))
            return
        }
        val previous = passives[entry.ownerName]
        passives[entry.ownerName] = PassiveCondition(
            fn = fn,
            limiter = entry.instance.limiter,
            lastResult = previous?.lastResult ?: false
        )
    }

    fun isArmed(name: String): Boolean = passives.containsKey(name)

    private fun advancePassives() {
        if (passives.isEmpty()) return
        for ((name, condition) in passives.toList()) {
            val result = try {
                condition.limiter.reset()
                condition.fn.call().toboolean()
            } catch (e: LuaError) {
                passives.remove(name)
                sendMessage(
                    Component.translatable(
                        "quickmenu.macro.msg.passive_error", name, MacroCompiler.fromLuaError(e).toComponent()
                    )
                )
                continue
            }
            val was = condition.lastResult
            condition.lastResult = result
            if (was == result) continue

            val button = MacroRegistry.resolveButton(name) ?: continue
            if (result) {
                if (entries.none { it.ownerName == name } && entries.size < MAX_INSTANCES) {
                    val macro = button.actions.filterIsInstance<MacroActionData>().firstOrNull() ?: continue
                    start(button, name, macro.script)
                } else {
                    entries.firstOrNull { it.ownerName == name }?.let { it.stopAfterTick = null }
                }
            } else {
                entries.firstOrNull { it.ownerName == name }?.let {
                    if (it.stopAfterTick == null) {
                        it.stopAfterTick = tickCounter + PASSIVE_STOP_GRACE_TICKS
                    }
                }
            }
        }
    }

    fun isRunning(owner: ActionButtonData): Boolean {
        return entries.any { it.owner === owner }
    }

    val runningCount: Int
        get() = entries.count { it.owner != null }

    fun advanceAll() {
        tickCounter++
        advancePassives()
        if (entries.isEmpty()) return
        for (entry in entries.toList()) {
            if (entry !in entries) continue
            val instance = entry.instance
            if (!instance.alive) {
                removeEntry(entry)
                continue
            }
            if (maxRunTicks > 0 && tickCounter - entry.startTick > maxRunTicks) {
                removeEntry(entry)
                sendMessage(Component.translatable("quickmenu.macro.msg.run_limit", entry.ownerName))
                continue
            }
            currentEntry = entry
            try {
                instance.step()
            } finally {
                currentEntry = null
            }
            if (!instance.alive) {
                removeEntry(entry)
                instance.error?.let {
                    sendMessage(
                        Component.translatable(
                            "quickmenu.macro.msg.runtime_error", entry.ownerName, it.toComponent()
                        )
                    )
                }
            } else if (entry.stopAfterTick != null && tickCounter >= entry.stopAfterTick!!) {
                stopEntry(entry)
                sendMessage(Component.translatable("quickmenu.macro.msg.passive_stop", entry.ownerName))
            }
        }
    }

    fun emergencyStop() {
        passives.clear()
        if (entries.isEmpty()) return
        entries.toList().forEach { removeEntry(it) }
        sendMessage(Component.translatable("quickmenu.macro.msg.emergency_stop"))
    }

    fun clear() {
        passives.clear()
        entries.toList().forEach { removeEntry(it) }
    }

    fun printMessage(text: String) {
        val client = Minecraft.getInstance()
        client.player?.sendSystemMessage(Component.literal("[QuickMenu] ").append(text))
    }

    fun notifyMessage(text: String) {
        val client = Minecraft.getInstance()
        client.player?.sendSystemMessage(Component.literal(text))
    }

    private fun sendMessage(text: Component) {
        val client = Minecraft.getInstance()
        client.player?.sendSystemMessage(Component.literal("[QuickMenu] ").append(text))
    }
}
