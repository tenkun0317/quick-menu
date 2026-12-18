package xyz.inorganic.quickmenu.other

import xyz.inorganic.quickmenu.data.ActionButtonData

object KeybindConflicts {
    data class Entry(val data: ActionButtonData, val path: String)

    fun collectEntries(): List<Entry> {
        val result = mutableListOf<Entry>()
        fun walk(actions: List<ActionButtonData>, prefix: String) {
            for (action in actions) {
                val path = if (prefix.isEmpty()) action.name else "$prefix / ${action.name}"
                if (action.allKeybinds().isNotEmpty()) {
                    result.add(Entry(action, path))
                }
                if (action.isFolder) {
                    walk(action.children, path)
                }
            }
        }
        walk(ActionButtonDataHandler.actions, "")
        return result
    }

    fun conflictingKeybinds(exclude: ActionButtonData? = null): Set<List<Int>> {
        return collectEntries()
            .filter { it.data !== exclude }
            .flatMap { it.data.allKeybinds() }
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
    }

    fun isConflicting(data: ActionButtonData, exclude: ActionButtonData? = null): Boolean {
        val conflicts = conflictingKeybinds(exclude)
        return data.allKeybinds().any { conflicts.contains(it) }
    }
}
