package com.abdel.prism.render;

import com.abdel.prism.config.Config;
import com.abdel.prism.hud.Draw;
import net.minecraft.client.gui.DrawContext;

import java.util.Random;

/**
 * Отдел «Шейдеры»: экранные эффекты поверх кадра. Это не настоящие GLSL-шейдеры,
 * а наложения (цветокор, виньетка, зерно и т.п.), поэтому работают с любыми версиями и без шейдер-паков.
 */
public final class ScreenFx {
    // верх (rgb), низ (rgb), сила оттенка, виньетка, серость
    private static final int[][] PRESETS = {
            {0x1E5A6E, 0xFF9A4A, 10, 45, 0}, {0x000000, 0x000000, 0, 60, 45}, {0xFF9A3C, 0xFF7A20, 14, 25, 0},
            {0x3A8CFF, 0x2060C0, 14, 25, 0}, {0xFF3DAA, 0x3DD6FF, 16, 35, 0}, {0x00E5FF, 0xFF2A8A, 14, 40, 0},
            {0xFF7A3C, 0x7A2CFF, 15, 35, 0}, {0xFFFFFF, 0xFFE8C0, 6, 20, 0}
    };

    public static void render(DrawContext g, int w, int h) {
        double t = System.currentTimeMillis() % 1_000_000L / 1000.0;

        if (Config.SHADER.enabled) {
            int[] p = PRESETS[Config.SHADER.idx(0)];
            float s = Config.SHADER.get(1);
            if (p[4] > 0) g.fill(0, 0, w, h, Colors.alpha(0x808080, Math.min(0.8f, p[4] / 100f * s)));
            if (p[2] > 0) {
                g.fillGradient(0, 0, w, h, Colors.alpha(p[0], Math.min(0.6f, p[2] / 100f * s)),
                        Colors.alpha(p[1], Math.min(0.6f, p[2] / 100f * s)));
            }
            vignette(g, w, h, p[3] / 100f * s);
        }
        if (Config.SHPULSE.enabled) {
            g.fill(0, 0, w, h, Colors.alpha(Colors.theme((float) (t * 0.1)),
                    (float) (Config.SHPULSE.get(1) * (0.5 + 0.5 * Math.sin(t * Config.SHPULSE.get(0))))));
        }
        if (Config.BLOOM.enabled) {
            float k = Config.BLOOM.get(0);
            g.fill(0, 0, w, h, Colors.alpha(0xFFFFFF, 0.04f * k));
            g.fillGradient(0, 0, w, h / 3, Colors.alpha(Colors.theme(0), 0.16f * k), 0);
            g.fillGradient(0, h - h / 3, w, h, 0, Colors.alpha(Colors.theme(0.3f), 0.16f * k));
        }
        if (Config.SHAVIG.enabled) vignette(g, w, h, Config.SHAVIG.get(0));
        if (Config.CHROMA.enabled) {
            float k = Config.CHROMA.get(0);
            int band = Math.max(4, (int) (w * 0.05f * k));
            Draw.gradient(g, 0, 0, band, h, 0, Colors.alpha(0xFF2030, 0.28f * k), Colors.alpha(0xFF2030, 0));
            Draw.gradient(g, w - band, 0, band, h, 0, Colors.alpha(0x2060FF, 0), Colors.alpha(0x2060FF, 0.28f * k));
        }
        if (Config.SCANLINES.enabled) {
            int color = Colors.alpha(0x000000, Config.SCANLINES.get(0));
            for (int y = 0; y < h; y += 3) g.fill(0, y, w, y + 1, color);
        }
        if (Config.GRAIN.enabled) {
            Random random = new Random((long) (t * 24));
            int count = Math.round(Config.GRAIN.get(0));
            for (int i = 0; i < count; i++) {
                int x = random.nextInt(Math.max(1, w)), y = random.nextInt(Math.max(1, h));
                int shade = random.nextBoolean() ? 0xFFFFFF : 0x000000;
                g.fill(x, y, x + 1, y + 1, Colors.alpha(shade, 0.18f));
            }
        }
        if (Config.LETTERBOX.enabled) {
            int bar = h * Math.round(Config.LETTERBOX.get(0)) / 100;
            g.fill(0, 0, w, bar, 0xFF000000);
            g.fill(0, h - bar, w, h, 0xFF000000);
        }
    }

    private static void vignette(DrawContext g, int w, int h, float strength) {
        float k = Math.max(0f, Math.min(1f, strength));
        int dark = Colors.alpha(0x000000, 0.75f * k);
        g.fillGradient(0, 0, w, h / 3, dark, 0);
        g.fillGradient(0, h - h / 3, w, h, 0, dark);
        Draw.gradient(g, 0, 0, w / 5f, h, 0, dark, 0);
        Draw.gradient(g, w - w / 5f, 0, w / 5f, h, 0, 0, dark);
    }
}
