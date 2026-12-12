package com.abdel.prism.mixin;

import com.abdel.prism.config.Config;
import com.abdel.prism.feature.Zoom;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class FovMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void prism$zoom(Camera camera, float tickDelta, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        if (!changingFov) return;
        float fov = cir.getReturnValueF() / Zoom.factor();
        if (Config.DRUNK.enabled) {
            fov *= 1 + Config.DRUNK.get(0) * (float) Math.sin(System.currentTimeMillis() % 100_000L / 420.0);
        }
        cir.setReturnValue(fov);
    }

    @Inject(method = "getBasicProjectionMatrix", at = @At("RETURN"), cancellable = true)
    private void prism$aspect(float fovDegrees, CallbackInfoReturnable<Matrix4f> cir) {
        if (!Config.ASPECT.enabled) return;
        cir.setReturnValue(new Matrix4f().scaling(1f / Config.ASPECT.get(0), 1f, 1f).mul(cir.getReturnValue()));
    }
}
