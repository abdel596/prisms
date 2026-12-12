package com.abdel.prism.render;

import com.abdel.prism.config.Config;
import net.minecraft.client.MinecraftClient;

/** Плавно убавляет количество эффектов, когда FPS проседает. */
public final class Quality {
    private static float factor = 1f;

    public static void tick(MinecraftClient client) {
        if (!Config.ADAPTIVE.enabled) { factor = 1f; return; }
        boolean low = client.getCurrentFps() < Config.ADAPTIVE.idx(0);
        factor = Math.max(0.25f, Math.min(1f, factor + (low ? -0.01f : 0.005f)));
    }

    public static float factor() { return factor; }
}
