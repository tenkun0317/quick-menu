package xyz.inorganic.quickmenu.macros.lua

import org.luaj.vm2.Globals
import org.luaj.vm2.LuaError
import org.luaj.vm2.LuaThread
import org.luaj.vm2.LuaValue
import xyz.inorganic.quickmenu.macros.MacroError

class LuaMacroInstance(
    val name: String,
    private val globals: Globals,
    private val thread: LuaThread,
    val limiter: LuaSandbox.InstructionLimiter
) {
    var waitRemaining = 0L

    var alive = true

    var error: MacroError? = null

    fun step(): Boolean {
        if (!alive) return false
        if (waitRemaining > 0) {
            waitRemaining--
            return true
        }
        limiter.reset()
        return try {
            val result = thread.resume(LuaValue.NONE)
            if (result.arg1().toboolean()) {
                if (thread.getStatus() == "dead") {
                    alive = false
                    return false
                }
                val yielded = result.arg(2)
                when {
                    yielded.isnumber() -> waitRemaining = yielded.tolong().coerceAtLeast(0)
                    yielded == LuaSandbox.EXIT_MARKER -> {
                        alive = false
                        return false
                    }
                    else -> {}
                }
                true
            } else {
                alive = false
                val message = result.arg(2).tojstring()
                error = MacroError(extractLine(message), message)
                false
            }
        } catch (e: LuaError) {
            alive = false
            error = MacroCompiler.fromLuaError(e)
            false
        }
    }
}

internal fun extractLine(message: String): Int? {
    val firstLine = message.lineSequence().firstOrNull() ?: return null
    return Regex("\\]:(\\d+):").find(firstLine)?.groupValues?.get(1)?.toIntOrNull()
        ?: Regex(":(\\d+)(:|\\s|$)").find(firstLine)?.groupValues?.get(1)?.toIntOrNull()
        ?: Regex("^(\\d+):").find(firstLine)?.groupValues?.get(1)?.toIntOrNull()
}
