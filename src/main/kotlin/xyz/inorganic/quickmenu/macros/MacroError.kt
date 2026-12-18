package xyz.inorganic.quickmenu.macros

import net.minecraft.network.chat.Component

class MacroError(
    val line: Int?,
    val message: String
) {
    fun toComponent(): Component =
        if (line != null) Component.translatable("quickmenu.macro.error.with_line", line, message)
        else Component.translatable("quickmenu.macro.error.plain", message)
}
