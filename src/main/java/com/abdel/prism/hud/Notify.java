package com.abdel.prism.hud;

import com.abdel.prism.config.Config;
import com.abdel.prism.render.Colors;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

public final class Notify {
    private record Note(String text, long created) {}
    private static final List<Note> NOTES = new ArrayList<>();
    private static final long LIFE = 2200;

    public static void push(String text) {
        if (!Config.NOTIFY.enabled) return;
        NOTES.add(new Note(text, System.currentTimeMillis()));
        if (NOTES.size() > 5) NOTES.remove(0);
    }

    public static void render(DrawContext g, TextRenderer font, int w, int h) {
        long now = System.currentTimeMillis();
        NOTES.removeIf(n -> now - n.created() > LIFE);
        int y = h - 54;
        for (Note n : NOTES) {
            long age = now - n.created();
            float in = Math.min(1f, age / 220f), out = Math.min(1f, (LIFE - age) / 220f);
            float shown = Math.min(in, out);
            float eased = 1f - (1f - shown) * (1f - shown);
            int width = font.getWidth(n.text()) + 26;
            int x = w - (int) ((width + 8) * eased);
            Draw.panel(g, x, y, width, 20);
            Draw.rect(g, x + 6, y + 5, 2.5f, 10, 1.2f, Colors.alpha(Colors.theme(0), 1f));
            g.drawText(font, n.text(), x + 13, y + 6, 0xFFFFFFFF, true);
            Draw.rect(g, x + 8, y + 17, Math.max(1f, (width - 16) * (1 - age / (float) LIFE)), 1.5f, 0.7f,
                    Colors.alpha(Colors.theme(0.3f), 0.9f));
            y -= 25;
        }
    }
}
