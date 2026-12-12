package com.abdel.prism.mixin;

import com.abdel.prism.config.Config;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public class HandMixin {
    @Unique
    private boolean prism$pushed;

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void prism$before(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                              float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
                              VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        boolean bigger = Config.WEAPONSIZE.enabled && !item.isEmpty() && hand == Hand.MAIN_HAND;
        prism$pushed = Config.HAND.enabled || bigger;
        if (!prism$pushed) return;
        matrices.push();
        float side = hand == Hand.MAIN_HAND ? 1 : -1;
        if (bigger) {
            float size = Config.WEAPONSIZE.get(0);
            matrices.translate(0.56f * side, -0.52f, -0.72f);
            matrices.scale(size, size, size);
            matrices.translate(-0.56f * side, 0.52f, 0.72f);
        }
        if (!Config.HAND.enabled) return;
        matrices.translate(Config.HAND.get(0) * side, Config.HAND.get(1), Config.HAND.get(2));
        float scale = Config.HAND.get(3);
        // масштаб и вращение вокруг примерной точки, где лежит предмет
        matrices.translate(0.56f * side, -0.52f, -0.72f);
        matrices.scale(scale, scale, scale);
        float spin = Config.HAND.get(4);
        if (spin > 0) {
            float angle = (System.currentTimeMillis() % 360_000L) / 1000f * 90f * spin;
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(angle % 360f));
        }
        matrices.translate(-0.56f * side, 0.52f, 0.72f);
    }

    /** Заменяет стандартный поворот предмета во время удара. */
    @Inject(method = "applySwingOffset", at = @At("HEAD"), cancellable = true)
    private void prism$swing(MatrixStack matrices, Arm arm, float swing, CallbackInfo ci) {
        if (!Config.SWING.enabled) return;
        ci.cancel();
        float side = arm == Arm.RIGHT ? 1 : -1;
        float power = Config.SWING.get(1);
        float wave = MathHelper.sin(MathHelper.sqrt(swing) * (float) Math.PI) * power;
        float arc = MathHelper.sin(swing * swing * (float) Math.PI) * power;
        switch (Config.SWING.idx(0)) {
            case 0 -> {
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * 45));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * wave * -60));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(wave * -70));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * -45));
            }
            case 1 -> {
                matrices.translate(side * -0.2f * wave, 0.05f * wave, -0.55f * wave);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(wave * -25));
            }
            case 2 -> {
                float turn = swing > 0 ? swing * 360 : 0;
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-turn));
            }
            case 3 -> {
                matrices.translate(side * -0.1f, 0.1f, 0);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (45 + arc * -20)));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * wave * -20));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(wave * -80));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * -45));
            }
            case 4 -> {
                matrices.translate(0, 0.25f * wave, -0.15f * wave);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(wave * -120));
            }
            case 5 -> {
                float scale = 1 + 0.35f * wave;
                matrices.scale(scale, scale, scale);
            }
            default -> matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(wave * -20));
        }
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void prism$after(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                             float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
                             VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        if (prism$pushed) matrices.pop();
        prism$pushed = false;
    }
}
