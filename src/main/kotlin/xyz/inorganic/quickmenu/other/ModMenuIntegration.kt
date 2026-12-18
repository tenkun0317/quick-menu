package xyz.inorganic.quickmenu.other

import com.terraformersmc.modmenu.api.ConfigScreenFactory
import com.terraformersmc.modmenu.api.ModMenuApi
import dev.isxander.yacl3.api.ConfigCategory
import dev.isxander.yacl3.api.Option
import dev.isxander.yacl3.api.YetAnotherConfigLib
import dev.isxander.yacl3.api.controller.BooleanControllerBuilder
import dev.isxander.yacl3.api.controller.EnumControllerBuilder
import dev.isxander.yacl3.api.controller.IntegerFieldControllerBuilder
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import xyz.inorganic.quickmenu.QuickMenu

class ModMenuIntegration : ModMenuApi {
    override fun getModConfigScreenFactory(): ConfigScreenFactory<Screen> {
        return ConfigScreenFactory { parent ->
            createConfigScreen(parent)
        }
    }

    private fun createConfigScreen(parent: Screen?): Screen {
        val config = QuickMenu.CONFIG
        return YetAnotherConfigLib.createBuilder()
            .title(Component.translatable("text.config.quickmenu.title"))
            .save { config.save() }
            .category(ConfigCategory.createBuilder()
                .name(Component.translatable("text.config.quickmenu.section.menu"))
                .option(Option.createBuilder<Int>()
                    .name(Component.translatable("text.config.quickmenu.option.buttonsPerRow"))
                    .controller { opt ->
                        IntegerFieldControllerBuilder.create(opt)
                            .min(1)
                            .max(15)
                    }
                    .binding(5, { config.buttonsPerRow }, { config.buttonsPerRow = it })
                    .build())
                .option(Option.createBuilder<Int>()
                    .name(Component.translatable("text.config.quickmenu.option.visibleRows"))
                    .controller { opt ->
                        IntegerFieldControllerBuilder.create(opt)
                            .min(1)
                            .max(10)
                    }
                    .binding(2, { config.visibleRows }, { config.visibleRows = it })
                    .build())
                .option(Option.createBuilder<ModConfig.MenuOpenMode>()
                    .name(Component.translatable("text.config.quickmenu.option.menuOpenMode"))
                    .controller { opt ->
                        EnumControllerBuilder.create(opt)
                            .enumClass(ModConfig.MenuOpenMode::class.java)
                    }
                    .binding(ModConfig.MenuOpenMode.TOGGLE, { config.menuOpenMode }, { config.menuOpenMode = it })
                    .build())
                .option(Option.createBuilder<Boolean>()
                    .name(Component.translatable("text.config.quickmenu.option.hideEditIcon"))
                    .controller { BooleanControllerBuilder.create(it) }
                    .binding(false, { config.hideEditIcon }, { config.hideEditIcon = it })
                    .build())
                .option(Option.createBuilder<Boolean>()
                    .name(Component.translatable("text.config.quickmenu.option.rememberEditMode"))
                    .controller { BooleanControllerBuilder.create(it) }
                    .binding(false, { config.rememberEditMode }, { config.rememberEditMode = it })
                    .build())
                .option(Option.createBuilder<Boolean>()
                    .name(Component.translatable("text.config.quickmenu.option.saveOnEscape"))
                    .controller { BooleanControllerBuilder.create(it) }
                    .binding(false, { config.saveOnEscape }, { config.saveOnEscape = it })
                    .build())
                .option(Option.createBuilder<Boolean>()
                    .name(Component.translatable("text.config.quickmenu.option.menuKeyAllowModifiers"))
                    .controller { BooleanControllerBuilder.create(it) }
                    .binding(false, { config.menuKeyAllowModifiers }, { config.menuKeyAllowModifiers = it })
                    .build())
                .option(Option.createBuilder<Boolean>()
                    .name(Component.translatable("text.config.quickmenu.option.keepNavigationHistory"))
                    .controller { BooleanControllerBuilder.create(it) }
                    .binding(false, { config.keepNavigationHistory }, { config.keepNavigationHistory = it })
                    .build())
                .build())
            .category(ConfigCategory.createBuilder()
                .name(Component.translatable("text.config.quickmenu.section.action_buttons"))
                .option(Option.createBuilder<Boolean>()
                    .name(Component.translatable("text.config.quickmenu.option.closeOnAction"))
                    .controller { BooleanControllerBuilder.create(it) }
                    .binding(true, { config.closeOnAction }, { config.closeOnAction = it })
                    .build())
                .option(Option.createBuilder<Boolean>()
                    .name(Component.translatable("text.config.quickmenu.option.showActionsInTooltip"))
                    .controller { BooleanControllerBuilder.create(it) }
                    .binding(true, { config.showActionsInTooltip }, { config.showActionsInTooltip = it })
                    .build())
                .option(Option.createBuilder<ModConfig.DisplayRunText>()
                    .name(Component.translatable("text.config.quickmenu.option.displayRunText"))
                    .controller { opt ->
                        EnumControllerBuilder.create(opt)
                            .enumClass(ModConfig.DisplayRunText::class.java)
                    }
                    .binding(ModConfig.DisplayRunText.KEYBIND_ONLY, { config.displayRunText }, { config.displayRunText = it })
                    .build())
                .option(Option.createBuilder<ModConfig.ImportMode>()
                    .name(Component.translatable("text.config.quickmenu.option.defaultImportMode"))
                    .controller { opt ->
                        EnumControllerBuilder.create(opt)
                            .enumClass(ModConfig.ImportMode::class.java)
                    }
                    .binding(ModConfig.ImportMode.ASK, { config.defaultImportMode }, { config.defaultImportMode = it })
                    .build())
                .option(Option.createBuilder<ModConfig.StorageScope>()
                    .name(Component.translatable("text.config.quickmenu.option.storageScope"))
                    .controller { opt ->
                        EnumControllerBuilder.create(opt)
                            .enumClass(ModConfig.StorageScope::class.java)
                    }
                    .binding(ModConfig.StorageScope.GLOBAL, { config.storageScope }, { config.storageScope = it })
                    .build())
                .build())
            .category(ConfigCategory.createBuilder()
                .name(Component.translatable("text.config.quickmenu.section.radial"))
                .option(Option.createBuilder<Boolean>()
                    .name(Component.translatable("text.config.quickmenu.option.radialKeyAllowModifiers"))
                    .controller { BooleanControllerBuilder.create(it) }
                    .binding(false, { config.radialKeyAllowModifiers }, { config.radialKeyAllowModifiers = it })
                    .build())
                .option(Option.createBuilder<Int>()
                    .name(Component.translatable("text.config.quickmenu.option.radialMaxItems"))
                    .controller { opt ->
                        IntegerSliderControllerBuilder.create(opt)
                            .range(1, 16)
                            .step(1)
                    }
                    .binding(8, { config.radialMaxItems }, { config.radialMaxItems = it })
                    .build())
                .option(Option.createBuilder<ModConfig.RadialDisplayMode>()
                    .name(Component.translatable("text.config.quickmenu.option.radialDisplayMode"))
                    .controller { opt ->
                        EnumControllerBuilder.create(opt)
                            .enumClass(ModConfig.RadialDisplayMode::class.java)
                    }
                    .binding(ModConfig.RadialDisplayMode.STATIC, { config.radialDisplayMode }, { config.radialDisplayMode = it })
                    .build())
                .option(Option.createBuilder<Int>()
                    .name(Component.translatable("text.config.quickmenu.option.radialRadius"))
                    .controller { opt ->
                        IntegerSliderControllerBuilder.create(opt)
                            .range(30, 150)
                            .step(5)
                    }
                    .binding(60, { config.radialRadius }, { config.radialRadius = it })
                    .build())
                .option(Option.createBuilder<Int>()
                    .name(Component.translatable("text.config.quickmenu.option.radialDeadZoneRadius"))
                    .controller { opt ->
                        IntegerSliderControllerBuilder.create(opt)
                            .range(5, 50)
                            .step(5)
                    }
                    .binding(15, { config.radialDeadZoneRadius }, { config.radialDeadZoneRadius = it })
                    .build())
                .option(Option.createBuilder<Boolean>()
                    .name(Component.translatable("text.config.quickmenu.option.radialCloseOnAction"))
                    .controller { BooleanControllerBuilder.create(it) }
                    .binding(true, { config.radialCloseOnAction }, { config.radialCloseOnAction = it })
                    .build())
                .build())
            .category(ConfigCategory.createBuilder()
                .name(Component.translatable("text.config.quickmenu.section.macro"))
                .option(Option.createBuilder<Int>()
                    .name(Component.translatable("text.config.quickmenu.option.macroMaxStepsPerTick"))
                    .controller { opt ->
                        IntegerFieldControllerBuilder.create(opt)
                            .min(100)
                            .max(1000000)
                    }
                    .binding(100000, { config.macroMaxStepsPerTick }, { config.macroMaxStepsPerTick = it })
                    .build())
                .option(Option.createBuilder<Int>()
                    .name(Component.translatable("text.config.quickmenu.option.macroMaxRunSeconds"))
                    .controller { opt ->
                        IntegerFieldControllerBuilder.create(opt)
                            .min(0)
                            .max(300)
                    }
                    .binding(0, { config.macroMaxRunSeconds }, { config.macroMaxRunSeconds = it })
                    .build())
                .option(Option.createBuilder<Int>()
                    .name(Component.translatable("text.config.quickmenu.option.chatCooldownSeconds"))
                    .controller { opt ->
                        IntegerSliderControllerBuilder.create(opt)
                            .range(0, 30)
                            .step(1)
                    }
                    .binding(1, { config.chatCooldownSeconds }, { config.chatCooldownSeconds = it })
                    .build())
                .build())
            .build()
            .generateScreen(parent)
    }
}