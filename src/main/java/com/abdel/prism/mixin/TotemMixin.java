package com.abdel.prism.mixin;

import com.abdel.prism.config.Config;
import com.abdel.prism.feature.Utilities;
import com.abdel.prism.hud.Notify;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public class TotemMixin {
    @Inject(method = "onEntityStatus", at = @At("TAIL"))
    private void prism$totem(EntityStatusS2CPacket packet, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        // 35: сработал тотем бессмертия
        if (!Config.TOTEMS.enabled || packet.getStatus() != 35 || client.world == null) return;
        Entity entity = packet.getEntity(client.world);
        if (entity instanceof PlayerEntity player) {
            String name = Config.STREAMER.enabled ? "Игрок" : player.getName().getString();
            Notify.push(name + ": тотем #" + Utilities.pop(player.getUuid()));
        }
    }
}
