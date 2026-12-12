package com.abdel.prism.mixin;

import com.abdel.prism.config.Config;
import com.abdel.prism.render.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Fog;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BackgroundRenderer.class)
public class FogMixin {
    @Inject(method = "applyFog", at = @At("RETURN"), cancellable = true)
    private static void prism$fog(Camera camera, BackgroundRenderer.FogType fogType, Vector4f color, float viewDistance,
                                  boolean thickenFog, float tickDelta, CallbackInfoReturnable<Fog> cir) {
        if (!Config.FOG.enabled) return;
        MinecraftClient client = MinecraftClient.getInstance();
        // в воде и лаве оставляем игровой туман, чтобы настройка не давала лишнего обзора
        if (client.player == null || client.player.isSubmergedInWater() || client.player.isInLava()) return;
        int[] presets = {Colors.theme(0), 0xE8EEF5, 0x050508, 0xFF9AC8, 0x2A55C8, 0x6A0612};
        int rgb = presets[Config.FOG.idx(0)];
        float start = Config.FOG.get(1);
        float end = Math.max(start + 4, Config.FOG.get(2));
        cir.setReturnValue(new Fog(start, end, cir.getReturnValue().shape(),
                ((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f, Config.FOG.get(3)));
    }
}
