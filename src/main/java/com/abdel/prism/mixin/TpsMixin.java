package com.abdel.prism.mixin;

import com.abdel.prism.feature.TpsMeter;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public class TpsMixin {
    @Inject(method = "onWorldTimeUpdate", at = @At("TAIL"))
    private void prism$tps(WorldTimeUpdateS2CPacket packet, CallbackInfo ci) {
        TpsMeter.onTimePacket(MinecraftClient.getInstance().world);
    }
}
