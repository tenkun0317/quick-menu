package xyz.inorganic.quickmenu.data

import kotlinx.serialization.Serializable

@Serializable
enum class ExecutionMode(val id: String) {
    RUN_ONCE("run_once"),
    WHILE_HELD("while_held"),
    TOGGLE("toggle");

    val displayName: String
        get() = when (this) {
            RUN_ONCE -> "Once"
            WHILE_HELD -> "While Held"
            TOGGLE -> "Toggle"
        }

    fun next(): ExecutionMode = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromId(id: String?): ExecutionMode = entries.find { it.id == id } ?: RUN_ONCE
    }
}
