package com.abdel.prism.hud;

import com.abdel.prism.config.Config;
import com.abdel.prism.render.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.Random;

/** Развлекательные эффекты поверх экрана. Всё считается от времени, без состояния частиц. */
public final class FunHud {
    private static long killAt;

    public static void onKill() { killAt = System.currentTimeMillis(); }

    private static float frac(double v) { return (float) (v - Math.floor(v)); }

    private static float seed(int i, int salt) { return frac(Math.sin(i * 127.1 + salt * 311.7) * 43758.5453); }

    public static void render(DrawContext g, int w, int h) {
        MinecraftClient mc = MinecraftClient.getInstance();
        long now = System.currentTimeMillis();
        double t = now % 10_000_000L / 1000.0;

        if (Config.DISCO.enabled) g.fill(0, 0, w, h, Colors.alpha(Colors.theme((float) (t * 0.6)), Config.DISCO.get(0)));

        if (Config.SCREENSNOW.enabled) {
            for (int i = 0; i < 120; i++) {
                int x = (int) (seed(i, 1) * w + Math.sin(t + i) * 8);
                int y = (int) (frac(seed(i, 2) + t * (0.05 + seed(i, 3) * 0.1)) * h);
                int size = seed(i, 4) > 0.7f ? 2 : 1;
                g.fill(x, y, x + size, y + size, 0xC0FFFFFF);
            }
        }

        if (Config.SCREENMATRIX.enabled) {
            for (int i = 0; i < w / 14; i++) {
                int x = i * 14 + 3;
                float head = frac(seed(i, 5) + t * (0.12 + seed(i, 6) * 0.25)) * (h + 100);
                for (int s = 0; s < 8; s++) {
                    String ch = String.valueOf((char) ('0' + new Random(i * 31L + s + (long) (t * 6)).nextInt(10)));
                    int alpha = 170 - s * 20;
                    g.drawText(mc.textRenderer, ch, x, (int) head - s * 10, (alpha << 24) | 0x33FF66, false);
                }
            }
        }

        boolean celebrating = now - killAt < 2500;
        if (Config.CONFETTI.enabled && (Config.CONFETTI.idx(0) == 1 || celebrating)) {
            for (int i = 0; i < 100; i++) {
                int x = (int) (seed(i, 7) * w + Math.sin(t * 3 + i) * 12);
                int y = (int) (frac(seed(i, 8) + t * (0.18 + seed(i, 9) * 0.2)) * h);
                int flip = 1 + (int) (Math.abs(Math.sin(t * 6 + i)) * 4);
                g.fill(x, y, x + flip, y + 3, Colors.alpha(java.awt.Color.HSBtoRGB(seed(i, 10), 0.8f, 1f), 0.9f));
            }
        }

        if (Config.DVD.enabled) {
            double speed = Config.DVD.get(0);
            int bw = 74, bh = 20;
            int x = bounce(t * 47 * speed, w - bw), y = bounce(t * 31 * speed, h - bh);
            Draw.rect(g, x, y, bw, bh, 6, Colors.alpha(Colors.theme((float) (t * 0.1)), 0.9f));
            g.drawCenteredTextWithShadow(mc.textRenderer, "PRISM", x + bw / 2, y + 6, 0xFFFFFFFF);
        }

        if (Config.KILLTEXT.enabled && celebrating) {
            float k = (now - killAt) / 2500f;
            float scale = 2.5f + (float) Math.max(0, 0.15 - k) * 12;
            g.getMatrices().push();
            g.getMatrices().translate(w / 2f, h / 4f, 0);
            g.getMatrices().scale(scale, scale, 1);
            g.drawCenteredTextWithShadow(mc.textRenderer, "ХОРОШ!", 0, 0, Colors.alpha(Colors.theme(k), 1 - k * 0.9f));
            g.getMatrices().pop();
        }
    }

    private static int bounce(double distance, int span) {
        if (span <= 0) return 0;
        double v = distance % (span * 2.0);
        return (int) (v > span ? span * 2 - v : v);
    }
}
