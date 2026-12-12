package com.abdel.prism.mixin;

import com.abdel.prism.config.Config;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.concurrent.ThreadLocalRandom;

@Mixin(ParticleManager.class)
public class ParticleMixin {
    @Inject(method = "addParticle(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true)
    private void prism$limit(Particle particle, CallbackInfo ci) {
        if (Config.BOOST.enabled && ThreadLocalRandom.current().nextInt(100) >= Config.BOOST.idx(1)) ci.cancel();
    }
}
