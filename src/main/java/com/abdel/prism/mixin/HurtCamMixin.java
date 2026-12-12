package com.abdel.prism.mixin;

import com.abdel.prism.config.Config;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class HurtCamMixin {
    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
    private void prism$noHurt(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        // крен камеры из Fun накладывается здесь, потому что метод вызывается каждый кадр
        if (Config.CAMERA.enabled) {
            float angle = Config.CAMERA.get(1);
            float roll = switch (Config.CAMERA.idx(0)) {
                case 0 -> angle;
                case 1 -> angle * (float) Math.sin(System.currentTimeMillis() % 100_000L / 500.0);
                default -> 180f;
            };
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(roll));
        }
        if (Config.NOHURT.enabled) ci.cancel();
    }
}
