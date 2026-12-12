package com.abdel.prism.mixin;

import com.abdel.prism.config.Config;
import com.abdel.prism.render.ModelFx;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public class ModelMixin {
    @Unique
    private boolean prism$pushed;

    @Inject(method = "render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At("HEAD"))
    private void prism$before(LivingEntityRenderState state, MatrixStack matrices, VertexConsumerProvider consumers,
                              int light, CallbackInfo ci) {
        prism$pushed = false;
        MinecraftClient client = MinecraftClient.getInstance();
        if (state instanceof PlayerEntityRenderState playerState) {
            // других игроков не меняем
            if (!Config.MODEL.enabled || client.player == null || playerState.id != client.player.getId()) return;
            matrices.push();
            ModelFx.player(matrices);
        } else {
            if (!Config.MOBS.enabled) return;
            matrices.push();
            ModelFx.mob(matrices, state.height);
        }
        prism$pushed = true;
    }

    @Inject(method = "render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At("RETURN"))
    private void prism$after(LivingEntityRenderState state, MatrixStack matrices, VertexConsumerProvider consumers,
                             int light, CallbackInfo ci) {
        if (prism$pushed) matrices.pop();
        prism$pushed = false;
    }
}
