package com.abdel.prism.feature;

import com.abdel.prism.config.Config;
import net.minecraft.client.option.KeyBinding;

public final class Zoom {
    public static KeyBinding key;
    private static float current = 1f;
    private static long last = System.nanoTime();

    /** Делитель FOV, плавно идёт к цели. */
    public static float factor() {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1.0e9f);
        last = now;
        float goal = Config.ZOOM.enabled && key != null && key.isPressed() ? Config.ZOOM.get(0) : 1f;
        current += (goal - current) * Math.min(1f, dt * 14);
        return current;
    }
}
