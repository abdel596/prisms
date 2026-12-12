package com.abdel.prism.render;

import com.abdel.prism.config.Config;

public final class Colors {
    private static final int[][] PALETTES = {
            {0x45F5C0, 0x7A5CFF}, {0xFF9A3C, 0xFF3D81}, {0xFFB7D5, 0xFF5FA2},
            {0xB6FF2E, 0x00D68F}, {0xCFF4FF, 0x3AA8FF}, {0, 0},
            {0x00E5FF, 0x1740FF}, {0xFF2A3D, 0x7A0018}, {0xFFE27A, 0xFF8A00}, {0xC86BFF, 0x2B4BFF}
    };

    /** Цвет темы в точке offset (0..1) градиента. */
    public static int theme(float offset) {
        float t = (System.currentTimeMillis() % 1_000_000L) / 1000f * Config.THEME.get(1) * 0.25f + offset;
        int p = Config.THEME.idx(0);
        if (p == 10) {
            float k = 0.5f - 0.5f * (float) Math.cos(t * Math.PI * 2);
            return mix(hue(Config.THEME.get(2)), hue(Config.THEME.get(3)), k);
        }
        if (p == 5) return java.awt.Color.HSBtoRGB(t - (float) Math.floor(t), 0.65f, 1f) & 0xFFFFFF;
        float k = 0.5f - 0.5f * (float) Math.cos(t * Math.PI * 2);
        return mix(PALETTES[p][0], PALETTES[p][1], k);
    }

    private static int hue(float h) { return java.awt.Color.HSBtoRGB(h, 0.8f, 1f) & 0xFFFFFF; }

    public static int mix(int a, int b, float k) {
        int r = (int) (((a >> 16) & 255) + ((((b >> 16) & 255) - ((a >> 16) & 255)) * k));
        int g = (int) (((a >> 8) & 255) + ((((b >> 8) & 255) - ((a >> 8) & 255)) * k));
        int bl = (int) ((a & 255) + (((b & 255) - (a & 255)) * k));
        return (r << 16) | (g << 8) | bl;
    }

    public static int alpha(int rgb, float a) {
        int al = (int) (Math.max(0f, Math.min(1f, a)) * 255);
        return (al << 24) | (rgb & 0xFFFFFF);
    }
}
