package com.abdel.prism.feature;

import com.abdel.prism.config.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

public final class HitSounds {
    public static void play() {
        if (!Config.HITSOUND.enabled) return;
        SoundEvent sound = switch (Config.HITSOUND.idx(0)) {
            case 1 -> SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME;
            case 2 -> SoundEvents.ENTITY_ARROW_HIT_PLAYER;
            default -> SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
        };
        MinecraftClient.getInstance().getSoundManager()
                .play(PositionedSoundInstance.master(sound, Config.HITSOUND.get(2), Config.HITSOUND.get(1)));
    }
}
