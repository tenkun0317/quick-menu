package xyz.inorganic.quickmenu.ui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import org.lwjgl.glfw.GLFW
import com.mojang.blaze3d.platform.InputConstants
import xyz.inorganic.quickmenu.QuickMenu
import xyz.inorganic.quickmenu.data.ActionButtonData
import xyz.inorganic.quickmenu.data.ActionKeyCodes
import xyz.inorganic.quickmenu.macros.MacroExecutor
import xyz.inorganic.quickmenu.other.ActionButtonDataHandler
import xyz.inorganic.quickmenu.other.ActionExecutor
import xyz.inorganic.quickmenu.other.ImportExportManager
import xyz.inorganic.quickmenu.other.ModConfig
import xyz.inorganic.quickmenu.other.ModKeybindings
import xyz.inorganic.quickmenu.other.ModMenuIntegration
import xyz.inorganic.quickmenu.other.RecentActions
import xyz.inorganic.quickmenu.ui.components.ImportConfirmScreen
import xyz.inorganic.quickmenu.ui.components.MenuScrollHandler
import xyz.inorganic.quickmenu.ui.components.QuickMenuButton
import xyz.inorganic.quickmenu.ui.popups.BreadcrumbPopupUI
import xyz.inorganic.quickmenu.ui.popups.KeybindOverviewUI
import java.util.Collections
import kotlin.math.ceil

class MainUI : Screen(Component.translatable("menu.main.title")) {
    var editMode = false

    companion object {
        private var savedEditMode = false
    }
    private var isSearching = false
    private var menuX = 0
    private var menuY = 0
    private var menuWidth = 0
    private var menuHeight = 0

    private val rowHeight = 30

    private lateinit var searchBox: EditBox
    private val buttonDataMap = mutableMapOf<QuickMenuButton, ActionButtonData>()
    private var firstInit = true
    private var suppressNextChar = false
    private var lastMouseX = 0
    private var lastMouseY = 0

    private val scrollHandler = MenuScrollHandler(
        rowHeight = rowHeight,
        getTotalHeight = { currentActionsTotalHeight() },
        getVisibleHeight = { QuickMenu.CONFIG.visibleRows * rowHeight }
    )

    override fun init() {
        val config = QuickMenu.CONFIG

        if (firstInit) {
            if (QuickMenu.CONFIG.rememberEditMode) {
                editMode = savedEditMode
            }
            if (!config.keepNavigationHistory && !NavigationState.isAtRoot()) {
                NavigationState.navigateRoot()
            }
            firstInit = false
        }

        menuWidth = config.buttonsPerRow * 30 + 16
        menuHeight = 24 + config.visibleRows * 30 + 5
        menuX = (width - menuWidth) / 2
        menuY = (height - menuHeight) / 2

        buttonDataMap.clear()

        if (isSearching) {
            val existingValue = if (::searchBox.isInitialized) searchBox.value else ""
            searchBox = EditBox(font, menuX + 8, menuY + 6, menuWidth - 50, 12, Component.empty())
            searchBox.isBordered = false
            searchBox.value = existingValue
            searchBox.setResponder {
                scrollHandler.reset()
                rebuildWidgets()
            }
            addRenderableWidget(searchBox)
            setInitialFocus(searchBox)
        }

        val toggleButtonsY = menuY + 4
        var currentToggleX = menuX + menuWidth - 22

        if (!config.hideEditIcon) {
            addRenderableWidget(Button.builder(Component.literal(if (editMode) "×" else "✎")) {
                editMode = !editMode
                savedEditMode = editMode
                rebuildWidgets()
            }.pos(currentToggleX, toggleButtonsY).size(18, 18).build())
            currentToggleX -= 20
        }

        addRenderableWidget(Button.builder(Component.literal(if (isSearching) "⌫" else "🔍")) {
            isSearching = !isSearching
            if (!isSearching && ::searchBox.isInitialized) searchBox.value = ""
            rebuildWidgets()
        }.pos(currentToggleX, toggleButtonsY).size(18, 18).build())

        val actions = currentActions()
        val startX = menuX + 10
        val startY = menuY + 28
        val visibleAreaHeight = config.visibleRows * rowHeight

        actions.forEachIndexed { index, data ->
            val row = index / config.buttonsPerRow
            val col = index % config.buttonsPerRow
            val btnX = startX + col * 30
            val btnY = startY + row * rowHeight - scrollHandler.scrollOffset

            if (btnY >= startY && btnY + 26 <= startY + visibleAreaHeight) {
                val button = QuickMenuButton(data.icon, { handleLeftClick(data) }, { handleRightClick(data) }, data.isFolder, data.registeredForRadial)
                button.x = btnX
                button.y = btnY
                button.setTooltip(Tooltip.create(Component.literal(data.name)))
                addRenderableWidget(button)
                buttonDataMap[button] = data
            }
        }

        if (editMode) {
            val editorY = menuY + menuHeight + 8
            val importExportY = editorY + 22
            addRenderableWidget(Button.builder(Component.literal("+ Action")) {
                gotoActionEditor(null)
            }.pos(menuX, editorY).size(menuWidth / 2 - 2, 20).build())

            addRenderableWidget(Button.builder(Component.literal("Settings")) {
                minecraft?.gui?.setScreen(ModMenuIntegration().getModConfigScreenFactory().create(this))
            }.pos(menuX + menuWidth / 2 + 2, editorY).size(menuWidth / 2 - 2, 20).build())

            addRenderableWidget(Button.builder(Component.translatable("menu.main.button.export")) {
                handleExport()
            }.pos(menuX, importExportY).size(menuWidth / 2 - 2, 20).build())

            addRenderableWidget(Button.builder(Component.translatable("menu.main.button.import")) {
                handleImport()
            }.pos(menuX + menuWidth / 2 + 2, importExportY).size(menuWidth / 2 - 2, 20).build())

            addRenderableWidget(Button.builder(Component.translatable("menu.main.button.keybinds")) {
                val overview = KeybindOverviewUI()
                overview.previousScreen = this
                minecraft?.gui?.setScreen(overview)
            }.pos(menuX, importExportY + 22).size(menuWidth, 20).build())
        }
    }

    private fun handleExport() {
        when (val result = ImportExportManager.copyToClipboard()) {
            is ImportExportManager.Result.Success -> {
                minecraft?.player?.sendSystemMessage(Component.translatable("menu.main.export.success", result.count))
            }
            is ImportExportManager.Result.Failure -> {
                minecraft?.player?.sendSystemMessage(Component.translatable("menu.main.export.failure", result.reason))
            }
        }
    }

    private fun handleImport() {
        val raw = try {
            net.minecraft.client.Minecraft.getInstance().keyboardHandler.getClipboard()
        } catch (e: Exception) {
            null
        }
        if (raw.isNullOrBlank()) {
            minecraft?.player?.sendSystemMessage(Component.translatable("menu.main.import.failure", "Clipboard is empty"))
            return
        }

        when (val peek = ImportExportManager.peekCount(raw)) {
            is ImportExportManager.Result.Failure -> {
                minecraft?.player?.sendSystemMessage(Component.translatable("menu.main.import.failure", peek.reason))
                return
            }
            is ImportExportManager.Result.Success -> {
                val previewCount = peek.count
                val defaultMode = QuickMenu.CONFIG.defaultImportMode
                if (defaultMode == ModConfig.ImportMode.ASK) {
                    val modeScreen = ImportConfirmScreen(previewCount, { selectedMode ->
                        runImportWithMode(raw, selectedMode)
                    }, this)
                    minecraft?.gui?.setScreen(modeScreen)
                } else {
                    val modeLabelKey = when (defaultMode) {
                        ModConfig.ImportMode.REPLACE_ALL -> "menu.main.import.mode.replace_all"
                        ModConfig.ImportMode.MERGE_BY_NAME -> "menu.main.import.mode.merge_by_name"
                        ModConfig.ImportMode.ADD_ONLY -> "menu.main.import.mode.add_only"
                        ModConfig.ImportMode.ASK -> "menu.main.import.mode.replace_all"
                    }
                    val modeLabel = Component.translatable(modeLabelKey).string
                    val confirmScreen = ConfirmScreen({ confirmed ->
                        if (confirmed) {
                            runImportWithMode(raw, defaultMode)
                        }
                        minecraft?.gui?.setScreen(this)
                    }, Component.translatable("menu.main.import.confirm.title"), Component.translatable("menu.main.import.confirm.message.with_mode", previewCount, modeLabel))
                    minecraft?.gui?.setScreen(confirmScreen)
                }
            }
        }
    }

    private fun runImportWithMode(raw: String, mode: ModConfig.ImportMode) {
        if (mode == ModConfig.ImportMode.REPLACE_ALL) {
            ActionExecutor.cancelAll()
        }
        when (val result = ImportExportManager.applyImport(raw, mode)) {
            is ImportExportManager.Result.Success -> {
                NavigationState.navigateRoot()
                scrollHandler.reset()
                rebuildWidgets()
                minecraft?.player?.sendSystemMessage(Component.translatable("menu.main.import.success", result.count))
            }
            is ImportExportManager.Result.Failure -> {
                minecraft?.player?.sendSystemMessage(Component.translatable("menu.main.import.failure", result.reason))
            }
        }
    }

    private fun getFilteredActions(query: String): List<ActionButtonData> {
        val result = mutableListOf<ActionButtonData>()
        fun collect(actions: List<ActionButtonData>) {
            for (action in actions) {
                if (action.name.contains(query, ignoreCase = true)) {
                    result.add(action)
                }
                if (action.isFolder) {
                    collect(action.children)
                }
            }
        }
        collect(ActionButtonDataHandler.actions)
        return result
    }

    private fun findActionByName(name: String): ActionButtonData? {
        fun collect(actions: List<ActionButtonData>): ActionButtonData? {
            for (action in actions) {
                if (action.name == name) return action
                if (action.isFolder) {
                    collect(action.children)?.let { return it }
                }
            }
            return null
        }
        return collect(ActionButtonDataHandler.actions)
    }

    private fun currentActions(): List<ActionButtonData> {
        if (isSearching) {
            val query = if (::searchBox.isInitialized) searchBox.value else ""
            return if (query.isEmpty()) {
                RecentActions.resolve().mapNotNull { findActionByName(it) }
            } else {
                getFilteredActions(query)
            }
        }
        return NavigationState.getCurrentChildren()
    }

    private fun currentActionsTotalHeight(): Int {
        val totalRows = ceil(currentActions().size.toDouble() / QuickMenu.CONFIG.buttonsPerRow.toDouble()).toInt()
        return totalRows * rowHeight
    }

    override fun rebuildWidgets() {
        clearWidgets()
        init()
    }

    private fun isMouseOverScrollbar(mouseX: Double, mouseY: Double): Boolean {
        return scrollHandler.isMouseOverScrollbar(
            mouseX, mouseY,
            scrollbarX = menuX + menuWidth - 6,
            scrollbarY = menuY + 28,
            scrollbarHeight = QuickMenu.CONFIG.visibleRows * rowHeight
        )
    }

    private fun updateScrollFromMouse(mouseY: Double) {
        scrollHandler.updateScrollFromMouse(mouseY, menuY + 28, QuickMenu.CONFIG.visibleRows * rowHeight)
        rebuildWidgets()
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (isMouseOverScrollbar(event.x(), event.y())) {
            scrollHandler.startDragging()
            updateScrollFromMouse(event.y())
            return true
        }

        if (!isSearching) {
            val y = menuY + 8
            val breadcrumbs = getBreadcrumbs()
            breadcrumbs.forEach { (label, level, bounds) ->
                if (event.x() >= bounds.first && event.x() <= bounds.second && event.y() >= y && event.y() <= y + 9) {
                    if (level == -2) {
                        val visibleLevels = breadcrumbs.map { it.level }.toSet()
                        val omitted = NavigationState.getStackItems().mapNotNull { (index, data) ->
                            if (!visibleLevels.contains(index)) index to data.name else null
                        }
                        if (omitted.isNotEmpty()) {
                            minecraft?.gui?.setScreen(BreadcrumbPopupUI(omitted, {
                                NavigationState.navigateToLevel(it)
                                scrollHandler.reset()
                                rebuildWidgets()
                            }, this))
                        }
                        return true
                    } else {
                        NavigationState.navigateToLevel(level)
                        scrollHandler.reset()
                        rebuildWidgets()
                        return true
                    }
                }
            }
        }

        return super.mouseClicked(event, doubleClick)
    }

    override fun mouseDragged(event: MouseButtonEvent, deltaX: Double, deltaY: Double): Boolean {
        if (scrollHandler.isDraggingScrollbar) {
            updateScrollFromMouse(event.y())
            return true
        }
        return super.mouseDragged(event, deltaX, deltaY)
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        scrollHandler.stopDragging()
        return super.mouseReleased(event)
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, horizontalAmount: Double, verticalAmount: Double): Boolean {
        scrollHandler.scroll(verticalAmount)
        rebuildWidgets()
        return true
    }

    private fun isKeyDown(keyName: String): Boolean {
        val client = Minecraft.getInstance()
        val window = client.window
        return try {
            val key = InputConstants.getKey(keyName)
            if (key == InputConstants.UNKNOWN) return false

            if (key.type == InputConstants.Type.MOUSE) {
                ActionKeyCodes.isMouseButtonDown(client, ActionKeyCodes.toStoredMouseButton(key.value))
            } else {
                InputConstants.isKeyDown(window, key.value)
            }
        } catch (e: Exception) {
            false
        }
    }

    private fun isKeyMappingDown(keyMapping: net.minecraft.client.KeyMapping): Boolean {
        val keyBindingMixin = keyMapping as xyz.inorganic.quickmenu.mixins.KeyBindingMixin
        val key = keyBindingMixin.getKey()
        val client = Minecraft.getInstance()
        return if (key.type == InputConstants.Type.MOUSE) {
            ActionKeyCodes.isMouseButtonDown(client, ActionKeyCodes.toStoredMouseButton(key.value))
        } else {
            InputConstants.isKeyDown(client.window, key.value)
        }
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        lastMouseX = mouseX
        lastMouseY = mouseY
        graphics.fill(menuX - 1, menuY - 1, menuX + menuWidth + 1, menuY + menuHeight + 1, 0x44000000.toInt())
        graphics.fill(menuX, menuY, menuX + menuWidth, menuY + menuHeight, 0xCC121212.toInt())
        renderThinBorder(graphics, menuX, menuY, menuWidth, menuHeight, 0x33FFFFFF.toInt())
        graphics.fill(menuX, menuY, menuX + menuWidth, menuY + 24, 0x22FFFFFF.toInt())
        val separatorY = menuY + 24
        graphics.fill(menuX + 1, separatorY, menuX + menuWidth - 1, separatorY + 1, 0x44FFFFFF.toInt())

        super.extractRenderState(graphics, mouseX, mouseY, delta)

        val actions = currentActions()
        if (scrollHandler.hasScrollbar()) {
            val sbX = menuX + menuWidth - 5
            val sbY = menuY + 28
            val sbH = QuickMenu.CONFIG.visibleRows * rowHeight
            val thumbH = scrollHandler.thumbHeight(sbH)
            val thumbY = scrollHandler.thumbY(sbY, sbH)
            val thumbColor = if (scrollHandler.isDraggingScrollbar || isMouseOverScrollbar(mouseX.toDouble(), mouseY.toDouble())) 0xAAFFFFFF.toInt() else 0x66FFFFFF.toInt()
            graphics.fill(sbX, thumbY, sbX + 3, thumbY + thumbH, thumbColor)
        }

        val contentStartY = menuY + 25
        val contentEndY = contentStartY + QuickMenu.CONFIG.visibleRows * rowHeight + 3

        if (scrollHandler.scrollOffset > 0) graphics.fillGradient(menuX + 1, contentStartY, menuX + menuWidth - 1, contentStartY + 12, 0x99000000.toInt(), 0x00000000.toInt())
        if (scrollHandler.scrollOffset < scrollHandler.maxScroll) graphics.fillGradient(menuX + 1, contentEndY - 12, menuX + menuWidth - 1, contentEndY, 0x00000000.toInt(), 0x99000000.toInt())

        if (!isSearching) {
            renderBreadcrumbs(graphics, mouseX, mouseY)
        } else {
            if (::searchBox.isInitialized && searchBox.isFocused) {
                graphics.fill(menuX + 8, menuY + 18, menuX + menuWidth - 42, menuY + 19, 0xAAFFFFFF.toInt())
            }
        }

        if (actions.isEmpty()) {
            val emptyQuery = isSearching && (!::searchBox.isInitialized || searchBox.value.isEmpty())
            val emptyMsg = if (emptyQuery) {
                Component.translatable("menu.main.no_recent")
            } else {
                Component.translatable("menu.main.no_actions")
            }
            graphics.centeredText(font, emptyMsg, menuX + menuWidth / 2, menuY + menuHeight / 2, 0x66FFFFFF.toInt())
        }

        if (editMode) {
            val isDeleteDown = isKeyMappingDown(ModKeybindings.deleteModifierKeybind)
            val isMoveDown = isKeyMappingDown(ModKeybindings.moveModifierKeybind)

            buttonDataMap.keys.forEach { btn ->
                if (btn.isHovered) {
                    if (isDeleteDown) renderIndicator(graphics, btn, 0xFFFF0000.toInt(), "×")
                    else if (isMoveDown) renderIndicator(graphics, btn, 0xFF00AAFF.toInt(), "↔")
                }
            }
        }

        if (!editMode) {
            buttonDataMap.forEach { (btn, data) ->
                val xSize = 8
                val xX = btn.x + btn.width - xSize + 1
                val xY = btn.y + btn.height - xSize + 1
                if (MacroExecutor.isRunning(data)) {
                    graphics.fill(xX, xY, xX + xSize, xY + xSize, 0xFF33AA33.toInt())
                    graphics.text(font, "▶", xX + 1, xY, -1, false)
                } else if (MacroExecutor.isArmed(data.name)) {
                    graphics.fill(xX, xY, xX + xSize, xY + xSize, 0xFFCC8800.toInt())
                    graphics.text(font, "◐", xX + 1, xY, -1, false)
                }
            }
        }
    }

    data class BreadcrumbItem(val label: String, val level: Int, val bounds: Pair<Int, Int>)

    private fun getBreadcrumbs(): List<BreadcrumbItem> {
        val maxWidth = menuWidth - 30
        var currentX = menuX + 10

        val rootWidth = font.width("Root")
        var totalWidth = currentX + rootWidth + 5

        val allItems = NavigationState.getStackItems().map { (index, data) ->
            val label = data.name
            val w = font.width("> $label")
            val itemWidth = w + 5
            totalWidth += itemWidth
            Triple(label, index, w)
        }

        if (totalWidth <= menuX + maxWidth) {
            val result = mutableListOf<BreadcrumbItem>()
            var x = currentX
            result.add(BreadcrumbItem("Root", -1, x to (x + rootWidth)))
            x += rootWidth + 5
            allItems.forEach { (label, index, w) ->
                result.add(BreadcrumbItem(label, index, x to (x + w)))
                x += w + 5
            }
            return result
        }

        val result = mutableListOf<BreadcrumbItem>()
        var x = currentX

        result.add(BreadcrumbItem("Root", -1, x to (x + rootWidth)))
        x += rootWidth + 5

        val dotsW = font.width("> ...")
        result.add(BreadcrumbItem("...", -2, x to (x + dotsW)))
        x += dotsW + 5

        val availableWidth = (menuX + maxWidth) - x
        val trailingItems = mutableListOf<BreadcrumbItem>()
        var usedTrailingWidth = 0

        for (i in allItems.indices.reversed()) {
            val (label, index, w) = allItems[i]
            if (usedTrailingWidth + w + 5 <= availableWidth) {
                trailingItems.add(0, BreadcrumbItem(label, index, 0 to 0))
                usedTrailingWidth += w + 5
            } else {
                break
            }
        }

        if (trailingItems.isEmpty() && allItems.isNotEmpty()) {
            val (label, index, w) = allItems.last()
            trailingItems.add(BreadcrumbItem(label, index, 0 to 0))
        }

        trailingItems.forEach { item ->
            val w = font.width("> ${item.label}")
            val finalItem = item.copy(bounds = x to (x + w))
            result.add(finalItem)
            x += w + 5
        }

        return result
    }

    private fun renderBreadcrumbs(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        val y = menuY + 8
        val breadcrumbs = getBreadcrumbs()

        breadcrumbs.forEach { (label, level, bounds) ->
            val isRoot = level == -1
            val isDots = level == -2
            val displayText = if (isRoot) label else "> $label"

            val isHovered = mouseX >= bounds.first && mouseX <= bounds.second && mouseY >= y && mouseY <= y + 9
            val isLast = level == NavigationState.depth() - 1

            val color = when {
                isDots -> 0xFF666666.toInt()
                isLast -> -1
                isHovered -> 0xFFFFFFFF.toInt()
                else -> 0xFFAAAAAA.toInt()
            }

            graphics.text(font, displayText, bounds.first, y, color, true)
        }
    }

    private fun renderIndicator(graphics: GuiGraphicsExtractor, btn: QuickMenuButton, color: Int, text: String) {
        val xSize = 10
        val xX = btn.x + btn.width - xSize + 2
        val xY = btn.y - 2
        graphics.fill(xX, xY, xX + xSize, xY + xSize, color)
        graphics.text(font, text, xX + (xSize - font.width(text)) / 2 + 1, xY + 1, -1, false)
    }

    private fun renderThinBorder(graphics: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int, color: Int) {
        graphics.fill(x, y, x + w, y + 1, color)
        graphics.fill(x, y + h - 1, x + w, y + h, color)
        graphics.fill(x, y + 1, x + 1, y + h - 1, color)
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, color)
    }

    fun runHoveredAction() {
        if (editMode) return
        for ((button, data) in buttonDataMap) {
            if (button.isMouseOver(lastMouseX.toDouble(), lastMouseY.toDouble())) {
                if (!data.isFolder) {
                    data.run()
                    if (QuickMenu.CONFIG.closeOnAction) minecraft?.gui?.setScreen(null)
                }
                return
            }
        }
    }

    private fun handleLeftClick(data: ActionButtonData) {
        if (editMode) {
            if (isKeyMappingDown(ModKeybindings.deleteModifierKeybind)) {
                deleteAction(data)
            } else if (isKeyMappingDown(ModKeybindings.moveModifierKeybind)) {
                moveAction(data, -1)
            } else {
                if (data.isFolder) {
                    if (isSearching) {
                        isSearching = false
                        if (::searchBox.isInitialized) searchBox.value = ""
                    }
                    NavigationState.navigateTo(data)
                    scrollHandler.reset()
                    rebuildWidgets()
                } else {
                    gotoActionEditor(data)
                }
            }
            return
        }

        if (data.isFolder) {
            if (isSearching) {
                isSearching = false
                if (::searchBox.isInitialized) searchBox.value = ""
            }
            NavigationState.navigateTo(data)
            scrollHandler.reset()
            rebuildWidgets()
        } else {
            data.run()
            if (QuickMenu.CONFIG.closeOnAction) minecraft?.gui?.setScreen(null)
        }
    }

    private fun handleRightClick(data: ActionButtonData) {
        if (!editMode) return

        if (isKeyMappingDown(ModKeybindings.moveModifierKeybind)) {
            moveAction(data, 1)
        } else {
            gotoActionEditor(data)
        }
    }

    private fun moveAction(data: ActionButtonData, direction: Int) {
        if (isSearching) return
        val actions = NavigationState.getCurrentChildren()
        val index = actions.indexOf(data)
        val newIndex = index + direction
        if (newIndex in 0 until actions.size) {
            Collections.swap(actions, index, newIndex)
            ActionButtonDataHandler.save()
            rebuildWidgets()
        }
    }

    private fun deleteAction(data: ActionButtonData) {
        val confirmScreen = ConfirmScreen({ confirmed ->
            if (confirmed) {
                performDelete(data)
            }
            minecraft?.gui?.setScreen(this)
        }, Component.translatable("menu.main.delete.confirm.title"), Component.translatable("menu.main.delete.confirm.message", data.name))
        minecraft?.gui?.setScreen(confirmScreen)
    }

    private fun performDelete(data: ActionButtonData) {
        ActionExecutor.cancel(data)
        if (isSearching) {
            fun findAndDelete(list: MutableList<ActionButtonData>): Boolean {
                if (list.remove(data)) return true
                for (action in list) {
                    if (action.isFolder && findAndDelete(action.children)) return true
                }
                return false
            }
            findAndDelete(ActionButtonDataHandler.actions)
        } else {
            val actions = NavigationState.getCurrentChildren()
            actions.remove(data)
        }

        ActionButtonDataHandler.save()
        rebuildWidgets()
    }

    private fun gotoActionEditor(action: ActionButtonData?) {
        val actionEditor = ActionEditorUI(action)
        actionEditor.previousScreen = this
        minecraft?.gui?.setScreen(actionEditor)
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        if (ModKeybindings.searchKeybind.matches(event) && !isSearching) {
            isSearching = true
            suppressNextChar = true
            rebuildWidgets()
            return true
        }
        if (ModKeybindings.editModeKeybind.matches(event) && !isSearching) {
            editMode = !editMode
            rebuildWidgets()
            return true
        }
        if (ModKeybindings.navigateBackKeybind.matches(event) && !NavigationState.isAtRoot() && !isSearching) {
            NavigationState.navigateBack()
            scrollHandler.reset()
            rebuildWidgets()
            return true
        }
        if (ModKeybindings.closeSearchKeybind.matches(event) && isSearching) {
            isSearching = false
            if (::searchBox.isInitialized) searchBox.value = ""
            rebuildWidgets()
            return true
        }
        return super.keyPressed(event)
    }

    override fun charTyped(event: net.minecraft.client.input.CharacterEvent): Boolean {
        val codePoint = event.codepoint()
        if (suppressNextChar && (codePoint == 'f'.code || codePoint == 'F'.code)) {
            suppressNextChar = false
            return true
        }
        suppressNextChar = false
        return super.charTyped(event)
    }

    override fun isPauseScreen(): Boolean = false

    class ConfirmScreen(val callback: (Boolean) -> Unit, title: Component, val message: Component) : Screen(title) {
        override fun init() {
            addRenderableWidget(Button.builder(Component.literal("Yes")) {
                callback(true)
            }.pos(width / 2 - 105, height / 2 + 10).size(100, 20).build())

            addRenderableWidget(Button.builder(Component.literal("No")) {
                callback(false)
            }.pos(width / 2 + 5, height / 2 + 10).size(100, 20).build())
        }
        override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
            graphics.fill(0, 0, width, height, 0xCC000000.toInt())
            graphics.centeredText(font, title, width / 2, height / 2 - 30, -1)
            graphics.centeredText(font, message, width / 2, height / 2 - 15, -1)
            super.extractRenderState(graphics, mouseX, mouseY, delta)
        }
    }
}
