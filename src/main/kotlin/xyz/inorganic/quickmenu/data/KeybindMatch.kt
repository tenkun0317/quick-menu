package xyz.inorganic.quickmenu.data

import kotlinx.serialization.Serializable

@Serializable
enum class KeybindMatch(val id: String) {
    ANY("any"),
    ALL("all");

    val displayName: String
        get() = when (this) {
            ANY -> "Any"
            ALL -> "All"
        }

    fun next(): KeybindMatch = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromId(id: String?): KeybindMatch = entries.find { it.id == id } ?: ANY
    }
}
