package com.abdel.prism.mixin;

import com.abdel.prism.config.Config;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Только картинка на клиенте: серверное время не меняется. */
@Mixin(ClientWorld.Properties.class)
public class TimeMixin {
    @Inject(method = "getTimeOfDay", at = @At("HEAD"), cancellable = true)
    private void prism$time(CallbackInfoReturnable<Long> cir) {
        if (!Config.TIME.enabled) return;
        int mode = Config.TIME.idx(0);
        long[] presets = {1000L, 6000L, 12500L, 15000L, 18000L, 23000L};
        long time = mode < presets.length ? presets[mode]
                : (long) (System.currentTimeMillis() / 50.0 * 10 * Config.TIME.get(1)) % 24000L;
        cir.setReturnValue(time);
    }
}
