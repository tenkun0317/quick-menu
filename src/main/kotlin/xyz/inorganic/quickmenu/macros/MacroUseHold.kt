package xyz.inorganic.quickmenu.macros

import net.minecraft.world.entity.player.Player

object MacroUseHold {
    private const val MAX_HOLD_TICKS = 300

    private var active = false
    private var ticksHeld = 0

    @JvmStatic
    fun beginUse() {
        active = true
        ticksHeld = 0
    }

    @JvmStatic
    fun update(player: Player?) {
        if (!active) return
        if (player == null || !player.isUsingItem) {
            endUse()
            return
        }
        if (++ticksHeld >= MAX_HOLD_TICKS) endUse()
    }

    @JvmStatic
    fun shouldSuppress(player: Player?): Boolean {
        if (!active) return false
        if (player == null || !player.isUsingItem) {
            endUse()
            return false
        }
        return true
    }

    private fun endUse() {
        active = false
        ticksHeld = 0
    }
}
