package xyz.inorganic.quickmenu.macros.lua

import org.luaj.vm2.LuaError
import org.luaj.vm2.LuaThread
import org.luaj.vm2.lib.jse.JsePlatform
import xyz.inorganic.quickmenu.macros.MacroError

object MacroCompiler {

    fun checkSyntax(script: String): List<MacroError> = try {
        val globals = JsePlatform.standardGlobals()
        globals.load(script, "macro")
        emptyList()
    } catch (e: LuaError) {
        listOf(fromLuaError(e))
    }

    fun newInstance(
        name: String,
        script: String,
        api: LuaApi,
        args: List<String> = emptyList(),
        instructionBudget: Int = 100_000
    ): Pair<LuaMacroInstance?, MacroError?> {
        val globals = try {
            LuaSandbox.createGlobals(api, args, instructionBudget)
        } catch (e: LuaError) {
            return null to fromLuaError(e)
        }
        return try {
            val chunk = globals.load(script, "macro:$name")
            val thread = LuaThread(globals, chunk)
            val limiter = globals.debuglib as LuaSandbox.InstructionLimiter
            LuaMacroInstance(name, globals, thread, limiter) to null
        } catch (e: LuaError) {
            null to fromLuaError(e)
        }
    }

    fun previewLine(script: String): String {
        val line = script.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?: return "…"
        val text = if (line.startsWith("--")) line.removePrefix("--").trim() else line
        return if (text.length > 40) text.take(37) + "…" else text
    }

    fun fromLuaError(e: LuaError): MacroError {
        val message = e.luaErrorString()
        return MacroError(extractLine(message), message)
    }

    private fun LuaError.luaErrorString(): String {
        val obj = this.messageObject
        return when {
            obj == null -> message ?: "unknown Lua error"
            obj.isstring() -> obj.tojstring()
            else -> "Lua error: ${obj.tojstring()}"
        }
    }
}
