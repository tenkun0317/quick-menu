package xyz.inorganic.quickmenu.data

import kotlinx.serialization.Serializable
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.item.ItemStack
import xyz.inorganic.quickmenu.data.command_actions.ActionData
import xyz.inorganic.quickmenu.data.command_actions.CommandActionData
import xyz.inorganic.quickmenu.data.command_actions.KeybindActionData
import xyz.inorganic.quickmenu.data.command_actions.KeyPressMode
import xyz.inorganic.quickmenu.data.command_actions.MacroActionData
import xyz.inorganic.quickmenu.data.command_actions.SleepActionData

@Serializable
data class ActionButtonDataJSON(
    val name: String,
    val actions: List<List<String>> = emptyList(),
    val icon: String? = null,
    val customModelData: String? = null,
    val keybind: List<Int> = emptyList(),
    val isFolder: Boolean = false,
    val children: List<ActionButtonDataJSON> = emptyList(),
    val registeredForRadial: Boolean = false,
    val executionMode: String? = null,
    val keybinds: List<List<Int>> = emptyList(),
    val ignoreModifiers: Boolean? = null,
    val keybindMatch: String? = null
) {
    fun toActionButtonData(): ActionButtonData {
        val data = ActionButtonData(
            name = name,
            keybind = keybind.toMutableList(),
            isFolder = isFolder,
            registeredForRadial = registeredForRadial
        )

        val binds = if (keybinds.isNotEmpty()) keybinds else listOfNotNull(keybind.takeIf { it.size >= 4 })
        if (binds.isNotEmpty()) {
            data.keybind = binds.first().toMutableList()
            data.extraKeybinds = binds.drop(1).map { it.toMutableList() }.toMutableList()
        }
        data.ignoreModifiers = ignoreModifiers ?: false
        data.keybindMatch = KeybindMatch.fromId(keybindMatch)

        data.actions = actions.mapNotNull { actionList ->
            if (actionList.size < 2) return@mapNotNull null
            val type = actionList[0]
            val value = actionList[1]
            
            when (type) {
                "cmd" -> CommandActionData(value)
                "key" -> KeybindActionData(value, KeyPressMode.fromId(actionList.getOrNull(2)))
                "sleep" -> SleepActionData(value.toIntOrNull() ?: 0)
                "macro" -> MacroActionData(value)
                else -> null
            }
        }.toMutableList()
        
        if (icon != null) {
            data.setIconFromLoad(ItemStack.EMPTY, icon, customModelData)
        }

        data.children = children.map { it.toActionButtonData() }.toMutableList()

        data.executionMode = ExecutionMode.fromId(executionMode)

        return data
    }
}

fun ActionButtonData.toJSON(): ActionButtonDataJSON {
    val actionList = actions.map { action ->
        if (action is KeybindActionData) {
            listOf(action.type, action.value, action.mode.id)
        } else {
            listOf(action.type, action.value)
        }
    }
    
    val iconStr = if (!icon.isEmpty) {
        BuiltInRegistries.ITEM.getKey(icon.item).toString()
    } else iconString
    
    val cmdStr = if (!icon.isEmpty) {
        val cmd = icon.get(DataComponents.CUSTOM_MODEL_DATA)
        if (cmd != null && cmd.strings().isNotEmpty()) cmd.strings()[0] else null
    } else customModelDataString
    
    return ActionButtonDataJSON(
        name = name,
        actions = actionList,
        icon = iconStr,
        customModelData = cmdStr,
        keybind = keybind.toList(),
        isFolder = isFolder,
        children = children.map { it.toJSON() },
        registeredForRadial = registeredForRadial,
        executionMode = if (executionMode != ExecutionMode.RUN_ONCE) executionMode.id else null,
        keybinds = allKeybinds().let { if (it.size > 1) it else emptyList() },
        ignoreModifiers = if (ignoreModifiers) true else null,
        keybindMatch = if (keybindMatch != KeybindMatch.ANY) keybindMatch.id else null
    )
}
