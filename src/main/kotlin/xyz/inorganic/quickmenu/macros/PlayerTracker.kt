package xyz.inorganic.quickmenu.macros

import net.minecraft.client.Minecraft

object PlayerTracker {
    var tickCount: Long = 0
        private set

    private var lastHealth = -1f
    private var lastHurtMillis = -1L

    fun onTick(client: Minecraft) {
        tickCount++
        val player = client.player
        if (player == null) {
            lastHealth = -1f
            return
        }
        val health = player.health
        if (lastHealth >= 0 && health < lastHealth) {
            lastHurtMillis = System.currentTimeMillis()
        }
        lastHealth = health
    }

    fun timeSinceHurtMillis(): Long =
        if (lastHurtMillis < 0) -1 else System.currentTimeMillis() - lastHurtMillis
}
