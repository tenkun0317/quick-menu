package xyz.inorganic.quickmenu.other

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import xyz.inorganic.quickmenu.QuickMenu
import xyz.inorganic.quickmenu.data.*
import java.io.File
import java.nio.file.StandardCopyOption

object ActionButtonDataHandler {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    val actions = mutableListOf<ActionButtonData>()

    private val configDir: File
        get() = FabricLoader.getInstance().configDir.toFile()

    private val globalFile: File
        get() = configDir.resolve("quickmenu_data.json")

    private fun backupFileFor(file: File): File =
        File(file.parentFile, file.name + ".bak")

    private var currentFile: File? = null

    fun initialize() {
        currentFile = globalFile
        loadWithRecovery(globalFile)
    }

    fun onClientTick(client: Minecraft) {
        val desired = fileFor(client)
        if (desired != currentFile) {
            currentFile?.let { saveToFile(it) }
            currentFile = desired
            if (!desired.exists() && globalFile.exists()) {
                try {
                    globalFile.copyTo(desired, overwrite = false)
                } catch (e: Exception) {
                    QuickMenu.LOGGER.warn("Failed to seed scoped data file", e)
                }
            }
            loadWithRecovery(desired)
        }
    }

    private fun fileFor(client: Minecraft): File = when (QuickMenu.CONFIG.storageScope) {
        ModConfig.StorageScope.GLOBAL -> globalFile
        ModConfig.StorageScope.SERVER -> serverFile(client) ?: globalFile
        ModConfig.StorageScope.WORLD -> worldFile(client) ?: globalFile
    }

    private fun serverFile(client: Minecraft): File? {
        val ip = client.currentServer?.ip ?: return null
        return scopedFile("server", ip)
    }

    private fun worldFile(client: Minecraft): File? {
        val server = client.singleplayerServer ?: return null
        val levelName = server.worldData.levelName
        return scopedFile("world", levelName)
    }

    private fun scopedFile(kind: String, id: String): File {
        val sanitized = id.lowercase().replace(Regex("[^a-z0-9._-]"), "_").take(64)
        return configDir.resolve("quickmenu_${kind}_${sanitized}.json")
    }

    fun add(action: ActionButtonData) {
        actions.add(action)
        save()
    }

    fun remove(action: ActionButtonData) {
        actions.remove(action)
        save()
    }

    private fun loadWithRecovery(file: File): Boolean {
        if (loadFrom(file)) return true
        val backup = backupFileFor(file)
        if (loadFrom(backup)) {
            saveToFile(file)
            QuickMenu.LOGGER.warn("Recovered action data from backup {}", backup.name)
            return true
        }
        return false
    }

    private fun loadFrom(file: File): Boolean {
        if (!file.exists()) return false
        return try {
            val content = file.readText()
            val jsonList = json.decodeFromString<List<ActionButtonDataJSON>>(content)
            actions.clear()
            actions.addAll(jsonList.map { it.toActionButtonData() })
            true
        } catch (e: Exception) {
            QuickMenu.LOGGER.error("Failed to load action data from ${file.name}", e)
            false
        }
    }

    fun save() {
        saveToFile(currentFile ?: globalFile)
    }

    private fun saveToFile(file: File) {
        try {
            val jsonList = actions.map { it.toJSON() }
            val content = json.encodeToString(jsonList)
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(content)
            if (file.exists()) {
                file.copyTo(backupFileFor(file), overwrite = true)
            }
            try {
                java.nio.file.Files.move(
                    tmp.toPath(), file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE
                )
            } catch (e: java.nio.file.AtomicMoveNotSupportedException) {
                java.nio.file.Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (e: Exception) {
            QuickMenu.LOGGER.error("Failed to save action data", e)
        }
    }
}
