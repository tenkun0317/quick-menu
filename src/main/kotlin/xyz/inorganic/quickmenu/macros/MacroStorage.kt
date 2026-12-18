package xyz.inorganic.quickmenu.macros

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import net.fabricmc.loader.api.FabricLoader

object MacroStorage {
    private val FILE = FabricLoader.getInstance().configDir.resolve("quickmenu_storage.json").toFile()
    private val GSON = Gson()
    private val data = mutableMapOf<String, String>()
    private var loaded = false

    fun get(key: String): String? {
        ensureLoaded()
        return data[key]
    }

    fun set(key: String, value: String) {
        ensureLoaded()
        data[key] = value
        save()
    }

    fun delete(key: String) {
        ensureLoaded()
        if (data.remove(key) != null) save()
    }

    fun all(): Map<String, String> {
        ensureLoaded()
        return data.toMap()
    }

    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        runCatching {
            if (!FILE.exists()) return@runCatching
            val type = object : TypeToken<MutableMap<String, String>>() {}.type
            GSON.fromJson<MutableMap<String, String>>(FILE.readText(), type)?.let { data.putAll(it) }
        }
    }

    private fun save() {
        runCatching { FILE.writeText(GSON.toJson(data)) }
    }
}
