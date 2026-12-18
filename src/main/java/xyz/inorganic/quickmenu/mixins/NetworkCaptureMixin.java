package xyz.inorganic.quickmenu.mixins;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundDisguisedChatPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerChatPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.inorganic.quickmenu.macros.ChatCapture;

@Mixin(ClientPacketListener.class)
public class NetworkCaptureMixin {

    @Inject(method = "handlePlayerChat(Lnet/minecraft/network/protocol/game/ClientboundPlayerChatPacket;)V", at = @At("TAIL"))
    private void quickmenu$capturePlayerChat(ClientboundPlayerChatPacket packet, CallbackInfo ci) {
        try {
            ChatCapture.INSTANCE.onPlayerChat(packet.sender(), packet.body().content());
        } catch (Throwable ignored) {
        }
    }

    @Inject(method = "handleSystemChat(Lnet/minecraft/network/protocol/game/ClientboundSystemChatPacket;)V", at = @At("TAIL"))
    private void quickmenu$captureSystemChat(ClientboundSystemChatPacket packet, CallbackInfo ci) {
        try {
            ChatCapture.INSTANCE.onSystemChat(packet.content().getString());
        } catch (Throwable ignored) {
        }
    }

    @Inject(method = "handleDisguisedChat(Lnet/minecraft/network/protocol/game/ClientboundDisguisedChatPacket;)V", at = @At("TAIL"))
    private void quickmenu$captureDisguisedChat(ClientboundDisguisedChatPacket packet, CallbackInfo ci) {
        try {
            ChatCapture.INSTANCE.onDisguisedChat(packet.message().getString());
        } catch (Throwable ignored) {
        }
    }

    @Inject(method = "handlePongResponse(Lnet/minecraft/network/protocol/ping/ClientboundPongResponsePacket;)V", at = @At("TAIL"))
    private void quickmenu$capturePong(ClientboundPongResponsePacket packet, CallbackInfo ci) {
        try {
            ChatCapture.INSTANCE.onPongResponse(packet.time());
        } catch (Throwable ignored) {
        }
    }
}
