package com.abdel.prism.mixin;

import com.abdel.prism.config.Config;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
public class CullMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private <E extends Entity> void prism$cull(E entity, Frustum frustum, double x, double y, double z,
                                               CallbackInfoReturnable<Boolean> cir) {
        if (!Config.BOOST.enabled) return;
        boolean small = entity instanceof ItemEntity || entity instanceof ExperienceOrbEntity
                || entity instanceof ArmorStandEntity || entity instanceof ItemFrameEntity;
        double max = Config.BOOST.get(2);
        if (small && entity.squaredDistanceTo(x, y, z) > max * max) cir.setReturnValue(false);
    }
}
