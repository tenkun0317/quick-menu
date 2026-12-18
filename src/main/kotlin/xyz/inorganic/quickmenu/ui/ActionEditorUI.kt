package xyz.inorganic.quickmenu.ui

import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.Checkbox
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import org.lwjgl.glfw.GLFW
import xyz.inorganic.quickmenu.QuickMenu
import xyz.inorganic.quickmenu.data.ActionButtonData
import xyz.inorganic.quickmenu.data.ActionKeyCodes
import xyz.inorganic.quickmenu.data.ActionKeybind
import xyz.inorganic.quickmenu.data.ExecutionMode
import xyz.inorganic.quickmenu.data.KeybindMatch
import xyz.inorganic.quickmenu.other.ActionButtonDataHandler
import xyz.inorganic.quickmenu.other.KeybindConflicts
import xyz.inorganic.quickmenu.ui.components.ConfirmScreen
import xyz.inorganic.quickmenu.ui.components.MenuScrollHandler
import xyz.inorganic.quickmenu.ui.components.QuickMenuButton
import xyz.inorganic.quickmenu.ui.popups.ItemPickerUI

class ActionEditorUI(private val originalAction: ActionButtonData? = null) : Screen(Component.translatable("menu.editor.title")) {
    private var actionButtonData = ActionButtonData()
    private var isNewAction = true
    var previousScreen: Screen? = null

    private lateinit var nameEditBox: EditBox
    private lateinit var customModelDataEditBox: EditBox
    private lateinit var folderCheckbox: Checkbox
    private lateinit var radialCheckbox: Checkbox

    private var settingKeybind = false
    private var settingKeybindIndex = -1
    private var keybind: ActionKeybind? = null
    private val extraBinds = mutableListOf<ActionKeybind?>()
    private var runModeLabelY = 0
    private var editorTotalHeight = 0
    private val scrollHandler = MenuScrollHandler(
        rowHeight = 10,
        getTotalHeight = { editorTotalHeight },
        getVisibleHeight = { menuHeight }
    )

    private var menuX = 0
    private var menuY = 0
    private var menuWidth = 260
    private var menuHeight = 175

    private lateinit var finishButton: Button
    private lateinit var cancelButton: Button

    init {
        originalAction?.let {
            actionButtonData = ActionButtonData(it.name, it.actions.toMutableList(), it.icon.copy(), it.keybind.toMutableList(), it.isFolder, it.children.toMutableList(), it.registeredForRadial, it.executionMode)
            actionButtonData.extraKeybinds = it.extraKeybinds.map { b -> b.toMutableList() }.toMutableList()
            actionButtonData.ignoreModifiers = it.ignoreModifiers
            actionButtonData.keybindMatch = it.keybindMatch
            keybind = ActionKeybind.fromList(it.keybind)
            extraBinds.addAll(it.extraKeybinds.mapNotNull { b -> ActionKeybind.fromList(b) })
            isNewAction = false
        }
    }

    override fun init() {
        val bindsCount = (if (keybind != null) 1 else 0) + extraBinds.size
        val bindSlots = minOf(4, maxOf(bindsCount, 1) + if (bindsCount < 4) 1 else 0)
        editorTotalHeight = 95 + bindSlots * 21 + 5 + 85
        val availableHeight = (height - 40).coerceAtLeast(120)
        menuHeight = minOf(editorTotalHeight, availableHeight)
        scrollHandler.setScroll(scrollHandler.scrollOffset)
        menuX = (width - menuWidth) / 2
        menuY = (height - (menuHeight + 40)) / 2
        val contentTop = menuY - scrollHandler.scrollOffset

        nameEditBox = EditBox(font, menuX + 100, contentTop + 15, 140, 20, Component.empty())
        nameEditBox.value = actionButtonData.name
        addRenderableWidget(nameEditBox)

        val iconButton = QuickMenuButton(actionButtonData.icon, {
            syncInputToData()
            val itemPicker = ItemPickerUI()
            itemPicker.previousScreen = this
            itemPicker.onSelectedItem = { item ->
                actionButtonData.icon = item
                rebuildWidgets()
            }
            minecraft?.gui?.setScreen(itemPicker)
        })
        iconButton.x = menuX + 100
        iconButton.y = contentTop + 40
        addRenderableWidget(iconButton)

        customModelDataEditBox = EditBox(font, menuX + 100, contentTop + 70, 140, 20, Component.empty())
        customModelDataEditBox.value = getCustomModelData(actionButtonData.icon)
        customModelDataEditBox.setResponder { updateCustomModelData() }
        addRenderableWidget(customModelDataEditBox)

        val conflicts = KeybindConflicts.conflictingKeybinds(exclude = originalAction)
        val binds: List<ActionKeybind?> = listOf(keybind) + extraBinds
        var rowY = contentTop + 95
        for (i in 0 until bindSlots) {
            val isAddSlot = i >= binds.size
            val bind = if (isAddSlot) null else binds[i]
            val captureActive = settingKeybind && settingKeybindIndex == i
            var label = if (isAddSlot) {
                "+ Add Keybind"
            } else {
                bind?.displayName()?.string ?: Component.translatable("menu.editor.not_bound").string
            }
            if (captureActive) label = "> $label <"
            val bindBtn = Button.builder(Component.literal(label)) {
                settingKeybind = true
                settingKeybindIndex = i
                rebuildWidgets()
            }.pos(menuX + 100, rowY).size(100, 20).build()
            if (bind != null) {
                val conflicting = conflicts.contains(bind.toMutableList())
                bindBtn.message = if (conflicting) {
                    bindBtn.message.copy().withStyle(ChatFormatting.RED)
                } else {
                    bindBtn.message.copy().withStyle(ChatFormatting.WHITE)
                }
                if (conflicting) {
                    bindBtn.setTooltip(Tooltip.create(Component.translatable("text.quickmenu.keybind_conflict")))
                }
            } else if (!isAddSlot) {
                bindBtn.message = bindBtn.message.copy().withStyle(ChatFormatting.GRAY)
            }
            if (captureActive) {
                bindBtn.message = bindBtn.message.copy().withStyle(ChatFormatting.YELLOW)
            }
            if (!isAddSlot) {
                bindBtn.setTooltip(Tooltip.create(Component.translatable("menu.editor.capture_key")))
            }
            addRenderableWidget(bindBtn)

            if (!isAddSlot) {
                addRenderableWidget(Button.builder(Component.literal("−")) {
                    if (i == 0) keybind = null else extraBinds.removeAt(i - 1)
                    rebuildWidgets()
                }.pos(menuX + 205, rowY).size(20, 20).build())
            }
            rowY += 21
        }
        val bindsEndY = rowY + 5

        folderCheckbox = Checkbox.builder(Component.literal("Folder"), font)
            .pos(menuX + 10, bindsEndY)
            .selected(actionButtonData.isFolder)
            .onValueChange { _, value ->
                toggleFolderMode(value)
            }
            .build()
        addRenderableWidget(folderCheckbox)

        radialCheckbox = Checkbox.builder(Component.translatable("menu.editor.property.radial"), font)
            .pos(menuX + 100, bindsEndY)
            .selected(actionButtonData.registeredForRadial)
            .onValueChange { _, value ->
                actionButtonData.registeredForRadial = value
            }
            .build()
        addRenderableWidget(radialCheckbox)

        if (!actionButtonData.isFolder) {
            addRenderableWidget(Button.builder(Component.literal("Edit Actions >")) {
                syncInputToData()
                val listEditor = ActionListEditorUI(actionButtonData)
                listEditor.previousScreen = this
                minecraft?.gui?.setScreen(listEditor)
            }.pos(menuX + 160, bindsEndY).size(80, 20).build())
        }

        val matchRowY = bindsEndY + 25
        val matchBtn = Button.builder(Component.literal("Match: ${actionButtonData.keybindMatch.displayName}")) {
            actionButtonData.keybindMatch = actionButtonData.keybindMatch.next()
            rebuildWidgets()
        }.pos(menuX + 10, matchRowY).size(110, 20).build()
        matchBtn.setTooltip(Tooltip.create(
            if (actionButtonData.keybindMatch == KeybindMatch.ALL) {
                Component.translatable("menu.editor.tooltip.match_all")
            } else {
                Component.translatable("menu.editor.tooltip.match_any")
            }
        ))
        addRenderableWidget(matchBtn)

        val modsBtn = Button.builder(Component.literal("Mods: ${if (actionButtonData.ignoreModifiers) "Ignore" else "Strict"}")) {
            actionButtonData.ignoreModifiers = !actionButtonData.ignoreModifiers
            rebuildWidgets()
        }.pos(menuX + 130, matchRowY).size(110, 20).build()
        modsBtn.setTooltip(Tooltip.create(
            if (actionButtonData.ignoreModifiers) {
                Component.translatable("menu.editor.tooltip.mods_ignore")
            } else {
                Component.translatable("menu.editor.tooltip.mods_strict")
            }
        ))
        addRenderableWidget(modsBtn)

        val runModeRowY = bindsEndY + 50
        runModeLabelY = runModeRowY + 5
        val runModeBtn = Button.builder(Component.literal("Run: ${actionButtonData.executionMode.displayName}")) {
            actionButtonData.executionMode = actionButtonData.executionMode.next()
            rebuildWidgets()
        }.pos(menuX + 100, runModeRowY).size(140, 20).build()
        runModeBtn.setTooltip(Tooltip.create(
            when (actionButtonData.executionMode) {
                ExecutionMode.RUN_ONCE -> Component.translatable("menu.editor.tooltip.run_once")
                ExecutionMode.WHILE_HELD -> Component.translatable("menu.editor.tooltip.run_while_held")
                ExecutionMode.TOGGLE -> Component.translatable("menu.editor.tooltip.run_toggle")
            }
        ))
        addRenderableWidget(runModeBtn)

        val footerY = menuY + menuHeight + 5
        finishButton = Button.builder(Component.translatable("menu.editor.button.finish")) {
            saveAndClose()
        }.pos(menuX + 40, footerY).size(80, 20).build()
        addRenderableWidget(finishButton)

        cancelButton = Button.builder(Component.translatable("menu.editor.button.cancel")) {
            onClose()
        }.pos(menuX + 140, footerY).size(80, 20).build()
        addRenderableWidget(cancelButton)
    }

    private fun toggleFolderMode(isFolder: Boolean) {
        if (!isFolder && actionButtonData.children.isNotEmpty()) {
            val warningScreen = ConfirmScreen({ confirmed ->
                if (confirmed) {
                    actionButtonData.isFolder = false
                    rebuildWidgets()
                }
                minecraft?.gui?.setScreen(this)
            }, Component.literal("Convert to Action"), Component.literal("This folder has items. Move them to the parent list?"))
            minecraft?.gui?.setScreen(warningScreen)
        } else {
            actionButtonData.isFolder = isFolder
            rebuildWidgets()
        }
    }

    private fun syncInputToData() {
        if (::nameEditBox.isInitialized) actionButtonData.name = nameEditBox.value
        updateCustomModelData()
    }

    private fun applyCapturedKeybind(kb: ActionKeybind) {
        if (settingKeybindIndex <= 0) {
            keybind = kb
        } else {
            while (extraBinds.size < settingKeybindIndex - 1) extraBinds.add(null)
            if (settingKeybindIndex - 1 < extraBinds.size) {
                extraBinds[settingKeybindIndex - 1] = kb
            } else {
                extraBinds.add(kb)
            }
        }
    }

    private fun getReadableKeyName(translationKey: String): String {
        return Component.translatable(translationKey).string
    }

    private fun getCustomModelData(item: ItemStack): String {
        if (item.isEmpty) return ""
        val cmd = item.get(DataComponents.CUSTOM_MODEL_DATA) ?: return ""
        return if (cmd.strings().isNotEmpty()) cmd.strings()[0] else ""
    }

    private fun updateCustomModelData() {
        if (!::customModelDataEditBox.isInitialized) return
        val text = customModelDataEditBox.value
        if (actionButtonData.icon.isEmpty) return
        try {
            if (text.isNotEmpty()) {
                val values = ActionButtonData.CustomModelDataValues(text)
                actionButtonData.icon.set(DataComponents.CUSTOM_MODEL_DATA, values.getComponent())
            } else {
                actionButtonData.icon.remove(DataComponents.CUSTOM_MODEL_DATA)
            }
        } catch (ignored: Exception) {}
    }

    override fun rebuildWidgets() {
        clearWidgets()
        init()
    }

    private fun saveAndClose() {
        syncInputToData()
        actionButtonData.keybind = keybind?.toMutableList() ?: mutableListOf()
        actionButtonData.extraKeybinds = extraBinds.filterNotNull().map { it.toMutableList() }.toMutableList()

        val parentList = NavigationState.getCurrentChildren()

        if (isNewAction) {
            parentList.add(actionButtonData)
        } else {
            originalAction?.let {
                it.name = actionButtonData.name
                it.actions = actionButtonData.actions
                it.icon = actionButtonData.icon
                it.keybind = actionButtonData.keybind
                it.registeredForRadial = actionButtonData.registeredForRadial
                it.executionMode = actionButtonData.executionMode
                it.extraKeybinds = actionButtonData.extraKeybinds
                it.ignoreModifiers = actionButtonData.ignoreModifiers
                it.keybindMatch = actionButtonData.keybindMatch

                if (it.isFolder && !actionButtonData.isFolder && actionButtonData.children.isNotEmpty()) {
                    val index = parentList.indexOf(it)
                    if (index != -1) {
                        parentList.addAll(index + 1, actionButtonData.children)
                    } else {
                        parentList.addAll(actionButtonData.children)
                    }
                    actionButtonData.children.clear()
                }

                it.isFolder = actionButtonData.isFolder
                it.children = actionButtonData.children
            }
        }

        ActionButtonDataHandler.save()
        onClose()
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        if (settingKeybind) {
            if (event.key() != GLFW.GLFW_KEY_ESCAPE) {
                if (event.key() != GLFW.GLFW_KEY_LEFT_CONTROL && event.key() != GLFW.GLFW_KEY_RIGHT_CONTROL &&
                    event.key() != GLFW.GLFW_KEY_LEFT_SHIFT && event.key() != GLFW.GLFW_KEY_RIGHT_SHIFT &&
                    event.key() != GLFW.GLFW_KEY_LEFT_ALT && event.key() != GLFW.GLFW_KEY_RIGHT_ALT) {
                    applyCapturedKeybind(
                        ActionKeybind.keyboard(
                            ActionKeyCodes.toStoredKey(event.key()),
                            event.scancode(),
                            ActionKeyCodes.toStoredModifiers(event.modifiers())
                        )
                    )
                    settingKeybind = false
                    rebuildWidgets()
                }
            } else {
                settingKeybind = false
                rebuildWidgets()
            }
            return true
        }
        if (event.key() == GLFW.GLFW_KEY_ESCAPE && QuickMenu.CONFIG.saveOnEscape) {
            saveAndClose()
            return true
        }
        return super.keyPressed(event)
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (settingKeybind) {
            val stored = ActionKeyCodes.toStoredMouseButton(event.button())
            if (stored >= 0) {
                applyCapturedKeybind(ActionKeybind.mouse(stored))
            }
            settingKeybind = false
            rebuildWidgets()
            return true
        }
        return super.mouseClicked(event, doubleClick)
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        val titleWidth = font.width(title)
        graphics.centeredText(font, title, (width - titleWidth) / 2, menuY - 15, -1)
        graphics.fill(menuX - 1, menuY - 1, menuX + menuWidth + 1, menuY + menuHeight + 1, 0x44000000.toInt())
        graphics.fill(menuX, menuY, menuX + menuWidth, menuY + menuHeight, 0xCC121212.toInt())
        graphics.fill(menuX, menuY, menuX + menuWidth, menuY + 1, 0x33FFFFFF.toInt())
        graphics.fill(menuX, menuY + menuHeight - 1, menuX + menuWidth, menuY + menuHeight, 0x33FFFFFF.toInt())
        graphics.fill(menuX, menuY, menuX + 1, menuY + menuHeight, 0x33FFFFFF.toInt())
        graphics.fill(menuX + menuWidth - 1, menuY, menuX + menuWidth, menuY + menuHeight, 0x33FFFFFF.toInt())

        finishButton.visible = false
        cancelButton.visible = false
        graphics.enableScissor(menuX, menuY, menuX + menuWidth, menuY + menuHeight)
        super.extractRenderState(graphics, mouseX, mouseY, delta)
        graphics.disableScissor()

        val footerY = menuY + menuHeight + 5
        for (child in children()) {
            if (child !== finishButton && child !== cancelButton) {
                (child as? AbstractWidget)?.visible = false
            }
        }
        finishButton.visible = true
        cancelButton.visible = true
        graphics.enableScissor(menuX, footerY - 2, menuX + menuWidth, footerY + 24)
        super.extractRenderState(graphics, mouseX, mouseY, delta)
        graphics.disableScissor()
        for (child in children()) {
            (child as? AbstractWidget)?.visible = true
        }

        val contentTop = menuY - scrollHandler.scrollOffset
        graphics.text(font, Component.translatable("menu.editor.property.name"), menuX + 10, contentTop + 20, 0xFFAAAAAA.toInt(), true)
        graphics.text(font, Component.translatable("menu.editor.property.icon"), menuX + 10, contentTop + 45, 0xFFAAAAAA.toInt(), true)
        graphics.text(font, "CustomModelData", menuX + 10, contentTop + 75, 0xFFAAAAAA.toInt(), true)
        graphics.text(font, Component.translatable("menu.editor.property.keybind"), menuX + 10, contentTop + 100, 0xFFAAAAAA.toInt(), true)
        graphics.text(font, Component.translatable("menu.editor.property.runmode"), menuX + 10, runModeLabelY, 0xFFAAAAAA.toInt(), true)

        if (scrollHandler.hasScrollbar()) {
            val sbX = menuX + menuWidth - 6
            val sbY = menuY + 10
            val visibleH = menuHeight - 20
            val thumbH = scrollHandler.thumbHeight(visibleH)
            val thumbY = scrollHandler.thumbY(sbY, visibleH)
            graphics.fill(sbX, sbY, sbX + 3, sbY + visibleH, 0x22FFFFFF.toInt())
            graphics.fill(sbX, thumbY, sbX + 3, thumbY + thumbH, 0x88FFFFFF.toInt())
        }
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, horizontalAmount: Double, verticalAmount: Double): Boolean {
        scrollHandler.scroll(verticalAmount)
        rebuildWidgets()
        return true
    }

    override fun onClose() {
        minecraft?.gui?.setScreen(previousScreen) ?: super.onClose()
    }

    override fun isPauseScreen(): Boolean = false
}
