package xyz.inorganic.quickmenu.mixins;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.inorganic.quickmenu.macros.MacroUseHold;

@Mixin(MultiPlayerGameMode.class)
public class MultiPlayerGameModeMixin {
    @Inject(method = "releaseUsingItem", at = @At("HEAD"), cancellable = true)
    private void quickmenu$suppressMacroUseRelease(Player player, CallbackInfo ci) {
        if (MacroUseHold.shouldSuppress(player)) {
            ci.cancel();
        }
    }
}
