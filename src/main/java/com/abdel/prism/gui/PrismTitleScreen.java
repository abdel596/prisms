package com.abdel.prism.gui;

import com.abdel.prism.config.Config;
import com.abdel.prism.hud.Draw;
import com.abdel.prism.render.Colors;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Своё главное меню. */
public class PrismTitleScreen extends Screen {
    /** Игрок нажал «Обычное меню»: до перезапуска не подменяем. */
    public static boolean skipped;
    private static final String[] BUTTONS = {"Одиночная игра", "Сетевая игра", "Настройки", "Визуалы", "Обычное меню", "Выход"};
    private final float[] hover = new float[BUTTONS.length];
    private final long opened = System.currentTimeMillis();

    /** Круг, который можно схватить мышкой и бросить. Хранится между открытиями меню. */
    private static final class Orb {
        float x, y, vx, vy, r, hue;
    }

    private static final List<Orb> ORBS = new ArrayList<>();
    private Orb held;
    private float mouseX, mouseY;
    private long lastFrame = System.nanoTime();

    public PrismTitleScreen() { super(Text.literal("Prism")); }

    private int buttonY(int i) { return height / 2 - 40 + i * 24; }

    @Override
    public void renderBackground(DrawContext g, int mx, int my, float delta) {
        mouseX = mx;
        mouseY = my;
        double t = System.currentTimeMillis() % 10_000_000L / 1000.0;
        float px = (mx / (float) Math.max(1, width) - 0.5f) * Config.TITLEBG.get(2);
        switch (Config.TITLEBG.idx(0)) {
            case 0 -> mountains(g, t, px, 0xFF140A2E, 0xFFFF7A50, 0x2A1450);
            case 1 -> space(g, t, px);
            case 2 -> mountains(g, t, px, 0xFF2A0A3A, 0xFFFF4A6A, 0x5A1A5A);
            default -> neon(g, t, px);
        }
        for (int i = 0; i < 120; i++) {
            double r = Math.abs(Math.sin(i * 91.7) * 43758.5) % 1.0;
            double r2 = Math.abs(Math.sin(i * 37.3) * 24634.6) % 1.0;
            int x = (int) ((r * width + t * (2 + r2 * 6)) % width);
            int y = (int) (r2 * height * 0.7);
            int alpha = (int) (90 + 90 * Math.sin(t * 2 + i));
            g.fill(x, y, x + 1, y + 1, (Math.max(20, alpha) << 24) | 0xFFFFFF);
        }
    }

    private void disc(DrawContext g, float cx, float cy, float r, int left, int right) {
        Draw.gradient(g, cx - r, cy - r, r * 2, r * 2, r, left, right);
    }

    /** Небо, луна или солнце и три слоя гор с параллаксом от мыши. */
    private void mountains(DrawContext g, double t, float px, int top, int horizon, int glow) {
        g.fillGradient(0, 0, width, height, top, horizon);
        float sx = width * 0.72f - px * 20, sy = height * 0.28f;
        Draw.shadow(g, sx - 22, sy - 22, 44, 44, 22, 70, Colors.alpha(Colors.theme(0.3f), 0.22f));
        disc(g, sx, sy, 22, 0xFFFFF2D8, 0xFFFFC890);
        for (int layer = 0; layer < 3; layer++) {
            int shade = layer == 0 ? 0xFF3A1E5C : layer == 1 ? 0xFF22103A : 0xFF0C061A;
            int color = Colors.mix(shade & 0xFFFFFF, glow, layer == 0 ? 0.25f : 0f) | 0xFF000000;
            float base = height * (0.52f + layer * 0.14f);
            float amp = 22 + layer * 14;
            double shift = px * (14 + layer * 22);
            for (int x = 0; x < width; x += 2) {
                double hgt = Math.sin((x + shift) * 0.011 + layer * 2.1) * amp
                        + Math.sin((x + shift) * 0.027 + layer) * amp * 0.45
                        + Math.sin((x + shift) * 0.06 + layer * 5) * amp * 0.12;
                int y = (int) (base - hgt);
                g.fill(x, y, x + 2, height, color);
            }
        }
    }

    private void space(DrawContext g, double t, float px) {
        g.fillGradient(0, 0, width, height, 0xFF070316, 0xFF120A2E);
        for (int i = 0; i < 5; i++) {
            float x = (float) (width * (0.15 + 0.17 * i) + Math.sin(t * 0.1 + i) * 30 - px * 18 * (i % 3 + 1));
            float y = (float) (height * (0.3 + 0.12 * Math.sin(i * 2.3)) + Math.cos(t * 0.12 + i) * 20);
            Draw.shadow(g, x - 10, y - 10, 20, 20, 10, 80, Colors.alpha(Colors.theme(i * 0.2f), 0.16f));
        }
        float cx = width * 0.7f - px * 30, cy = height * 0.45f, r = Math.min(width, height) * 0.22f;
        Draw.shadow(g, cx - r, cy - r, r * 2, r * 2, r, 40, Colors.alpha(Colors.theme(0.2f), 0.3f));
        disc(g, cx, cy, r, Colors.alpha(Colors.theme(0), 1f), Colors.alpha(0x120A2E, 1f));
        disc(g, cx - r * 0.25f, cy - r * 0.25f, r * 0.6f, Colors.alpha(0xFFFFFF, 0.10f), Colors.alpha(0xFFFFFF, 0f));
    }

    private void neon(DrawContext g, double t, float px) {
        g.fillGradient(0, 0, width, height, 0xFF0A0420, 0xFF2A0A4A);
        int horizon = (int) (height * 0.55f);
        float sx = width / 2f - px * 18, sr = Math.min(width, height) * 0.2f;
        Draw.shadow(g, sx - sr, horizon - sr * 1.5f, sr * 2, sr * 2, sr, 60, Colors.alpha(0xFF2A8A, 0.25f));
        disc(g, sx, horizon - sr * 0.5f, sr, 0xFFFFE060, 0xFFFF2A8A);
        g.fill(0, horizon, width, height, 0xFF0A0420);
        int line = Colors.alpha(0xFF3DAA, 0.55f);
        for (int i = 1; i < 14; i++) {
            double k = Math.pow((i + (t * 0.4) % 1) / 14.0, 2.2);
            int y = horizon + (int) (k * (height - horizon));
            g.fill(0, y, width, y + 1, line);
        }
        for (int i = -12; i <= 12; i++) {
            for (int y = horizon; y < height; y += 3) {
                float k = (y - horizon) / (float) (height - horizon);
                int x = (int) (width / 2f - px * 20 + i * width * 0.09f * k);
                g.fill(x, y, x + 1, y + 1, line);
            }
        }
    }

    private void orbs(DrawContext g, float dt) {
        int wanted = Math.round(Config.TITLEBG.get(1));
        while (ORBS.size() < wanted) {
            Orb o = new Orb();
            o.r = 9 + (float) Math.random() * 16;
            o.x = o.r + (float) Math.random() * Math.max(1, width - o.r * 2);
            o.y = o.r + (float) Math.random() * Math.max(1, height - o.r * 2);
            o.vx = (float) (Math.random() - 0.5) * 60;
            o.vy = (float) (Math.random() - 0.5) * 60;
            o.hue = (float) Math.random();
            ORBS.add(o);
        }
        while (ORBS.size() > wanted) ORBS.remove(ORBS.size() - 1);

        for (Orb o : ORBS) {
            if (o == held) continue;
            o.x += o.vx * dt;
            o.y += o.vy * dt;
            float drag = 1f - Math.min(1f, 0.5f * dt);
            o.vx *= drag;
            o.vy *= drag;
            if (o.x < o.r) { o.x = o.r; o.vx = Math.abs(o.vx) * 0.85f; }
            if (o.x > width - o.r) { o.x = width - o.r; o.vx = -Math.abs(o.vx) * 0.85f; }
            if (o.y < o.r) { o.y = o.r; o.vy = Math.abs(o.vy) * 0.85f; }
            if (o.y > height - o.r) { o.y = height - o.r; o.vy = -Math.abs(o.vy) * 0.85f; }
            // медленно дрейфуют, даже если их не трогали
            if (Math.abs(o.vx) + Math.abs(o.vy) < 8) {
                o.vx += (float) Math.sin(o.hue * 40 + System.currentTimeMillis() / 3000.0) * 4 * dt * 10;
                o.vy += (float) Math.cos(o.hue * 30 + System.currentTimeMillis() / 3500.0) * 4 * dt * 10;
            }
        }
        // столкновения кругов друг с другом
        for (int i = 0; i < ORBS.size(); i++) {
            for (int j = i + 1; j < ORBS.size(); j++) {
                Orb a = ORBS.get(i), b = ORBS.get(j);
                float dx = b.x - a.x, dy = b.y - a.y, min = a.r + b.r;
                float dist2 = dx * dx + dy * dy;
                if (dist2 >= min * min || dist2 < 0.0001f) continue;
                float dist = (float) Math.sqrt(dist2), nx = dx / dist, ny = dy / dist, push = (min - dist) / 2;
                if (a != held) { a.x -= nx * push; a.y -= ny * push; }
                if (b != held) { b.x += nx * push; b.y += ny * push; }
                float rel = (b.vx - a.vx) * nx + (b.vy - a.vy) * ny;
                if (rel < 0) {
                    if (a != held) { a.vx += nx * rel; a.vy += ny * rel; }
                    if (b != held) { b.vx -= nx * rel; b.vy -= ny * rel; }
                }
            }
        }
        for (Orb o : ORBS) {
            float r = o == held ? o.r * 1.12f : o.r;
            int c1 = Colors.theme(o.hue), c2 = Colors.theme(o.hue + 0.3f);
            Draw.shadow(g, o.x - r, o.y - r, r * 2, r * 2, r, r * 0.9f, Colors.alpha(c1, o == held ? 0.5f : 0.28f));
            disc(g, o.x, o.y, r, Colors.alpha(c1, 0.85f), Colors.alpha(c2, 0.85f));
            disc(g, o.x - r * 0.3f, o.y - r * 0.3f, r * 0.35f, Colors.alpha(0xFFFFFF, 0.45f), Colors.alpha(0xFFFFFF, 0.05f));
            Draw.border(g, o.x - r, o.y - r, r * 2, r * 2, r, Colors.alpha(0xFFFFFF, 0.22f));
        }
    }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        long nowNs = System.nanoTime();
        float dt = Math.min(0.05f, (nowNs - lastFrame) / 1.0e9f);
        lastFrame = nowNs;
        orbs(g, dt);
        float intro = Math.min(1f, (System.currentTimeMillis() - opened) / 500f);
        float ease = 1 - (1 - intro) * (1 - intro) * (1 - intro);

        g.getMatrices().push();
        g.getMatrices().translate(width / 2f, height / 2f - 88 - (1 - ease) * 30, 0);
        g.getMatrices().scale(3, 3, 1);
        g.drawCenteredTextWithShadow(textRenderer, "PRISM", 0, 0, Colors.alpha(Colors.theme(0), 1f));
        g.getMatrices().pop();
        g.drawCenteredTextWithShadow(textRenderer, LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")),
                width / 2, height / 2 - 55, 0xFFB8B8C8);

        for (int i = 0; i < BUTTONS.length; i++) {
            int y = buttonY(i);
            int x = width / 2 - 90 + (int) ((1 - ease) * (i % 2 == 0 ? -80 : 80));
            boolean over = mouseX >= x && mouseX < x + 180 && mouseY >= y && mouseY < y + 20;
            hover[i] += ((over ? 1 : 0) - hover[i]) * 0.2f;
            float grow = hover[i] * 5;
            Draw.shadow(g, x - grow, y, 180 + grow * 2, 20, 7, 9, Colors.alpha(Colors.theme(i * 0.1f), hover[i] * 0.5f));
            Draw.rect(g, x - grow, y, 180 + grow * 2, 20, 7, 0xD0141420);
            if (hover[i] > 0.02f) {
                Draw.gradient(g, x - grow, y, 180 + grow * 2, 20, 7,
                        Colors.alpha(Colors.theme(i * 0.1f), hover[i] * 0.6f),
                        Colors.alpha(Colors.theme(i * 0.1f + 0.3f), hover[i] * 0.25f));
            }
            g.drawCenteredTextWithShadow(textRenderer, BUTTONS[i], x + 90, y + 6, 0xFFFFFFFF);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return false;
        boolean inButtons = mx >= width / 2.0 - 90 && mx < width / 2.0 + 90
                && my >= buttonY(0) && my < buttonY(BUTTONS.length - 1) + 20;
        if (!inButtons) {
            // схватить круг (верхний в списке рисуется последним)
            for (int i = ORBS.size() - 1; i >= 0; i--) {
                Orb o = ORBS.get(i);
                if ((mx - o.x) * (mx - o.x) + (my - o.y) * (my - o.y) <= o.r * o.r * 1.3f) {
                    held = o;
                    o.vx = 0;
                    o.vy = 0;
                    return true;
                }
            }
            return false;
        }
        for (int i = 0; i < BUTTONS.length; i++) {
            if (my < buttonY(i) || my >= buttonY(i) + 20) continue;
            switch (i) {
                case 0 -> client.setScreen(new SelectWorldScreen(this));
                case 1 -> client.setScreen(new MultiplayerScreen(this));
                case 2 -> client.setScreen(new OptionsScreen(this, client.options));
                case 3 -> client.setScreen(new MenuScreen());
                case 4 -> {
                    skipped = true;
                    client.setScreen(new TitleScreen());
                }
                default -> {
                    Config.save();
                    client.scheduleStop();
                }
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (held == null) return false;
        held.x = (float) Math.max(held.r, Math.min(width - held.r, mx));
        held.y = (float) Math.max(held.r, Math.min(height - held.r, my));
        // скорость броска: сглаженное движение мыши
        held.vx = held.vx * 0.5f + (float) dx * 30f;
        held.vy = held.vy * 0.5f + (float) dy * 30f;
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        held = null;
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }
}
