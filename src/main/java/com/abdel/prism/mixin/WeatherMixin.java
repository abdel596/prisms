package com.abdel.prism.mixin;

import com.abdel.prism.config.Config;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(World.class)
public class WeatherMixin {
    @Inject(method = "getRainGradient", at = @At("HEAD"), cancellable = true)
    private void prism$rain(float delta, CallbackInfoReturnable<Float> cir) {
        if (Config.WEATHER.enabled && (Object) this instanceof ClientWorld) {
            cir.setReturnValue(Config.WEATHER.idx(0) == 0 ? 0f : 1f);
        }
    }

    @Inject(method = "getThunderGradient", at = @At("HEAD"), cancellable = true)
    private void prism$thunder(float delta, CallbackInfoReturnable<Float> cir) {
        if (Config.WEATHER.enabled && (Object) this instanceof ClientWorld) {
            cir.setReturnValue(Config.WEATHER.idx(0) == 2 ? 1f : 0f);
        }
    }
}
