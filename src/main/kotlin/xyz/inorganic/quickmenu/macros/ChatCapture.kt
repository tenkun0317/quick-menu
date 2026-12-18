package xyz.inorganic.quickmenu.macros

import net.minecraft.client.Minecraft
import xyz.inorganic.quickmenu.macros.lua.ChatEntry
import java.util.UUID

object ChatCapture {
    private const val MAX_MESSAGES = 64
    private val messages = ArrayDeque<ChatEntry>()

    @Volatile
    var lastPingMillis: Long = -1
        private set

    fun onPlayerChat(sender: UUID, content: String) {
        add(resolveSenderName(sender), content)
    }

    fun onSystemChat(content: String) {
        add("system", content)
    }

    fun onDisguisedChat(content: String) {
        add("system", content)
    }

    fun onPongResponse(timeMillis: Long) {
        val latency = System.currentTimeMillis() - timeMillis
        if (latency in 0..10_000) lastPingMillis = latency
    }

    fun count(): Int = messages.size

    fun at(index: Int): ChatEntry? = messages.getOrNull(index)

    private fun resolveSenderName(sender: UUID): String {
        val level = Minecraft.getInstance().level ?: return "unknown"
        return level.players().firstOrNull { it.getUUID() == sender }?.gameProfile?.name ?: "unknown"
    }

    private fun add(sender: String, text: String) {
        if (text.isEmpty()) return
        messages.addLast(ChatEntry(text, sender, System.currentTimeMillis()))
        while (messages.size > MAX_MESSAGES) messages.removeFirst()
    }
}
