package com.abdel.prism.gui;

import com.abdel.prism.config.Config;
import com.abdel.prism.hud.Draw;
import com.abdel.prism.hud.Notify;
import com.abdel.prism.render.Colors;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/**
 * Меню в стиле Pulse: сверху вкладки Visuals / HUD / Utilities и поиск,
 * в центре карточки модулей в две колонки, снизу плавающий док с отделами.
 * ЛКМ включает модуль, ПКМ или «···» открывает настройки, колёсико мыши назначает клавишу.
 */
public class MenuScreen extends Screen {
    private static final int TOP = 34, DOCK = 30, PAD = 14, CARD = 30, SUB = 22;
    private static int group = 0;
    private static Config.Category tab = Config.Category.TARGET;

    /** Кликабельная область, пересобирается каждый кадр. */
    private record Hit(float x, float y, float w, float h, IntConsumer action) {
        boolean contains(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final List<Hit> hits = new ArrayList<>();
    private String search = "";
    private double scroll, scrollTarget, maxScroll;
    private Config.Setting dragging;
    private float dragX, dragWidth;
    private Config.Module binding;
    private float open;
    private boolean moving;
    private long lastFrame = System.nanoTime();

    public MenuScreen() { super(Text.literal("Prism Visuals")); }

    @Override
    public void renderBackground(DrawContext g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0x9003030A);
    }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) / 1.0e9f);
        lastFrame = now;
        open += (1 - open) * Math.min(1, dt * 14);
        scroll += (scrollTarget - scroll) * Math.min(1, dt * 18);
        hits.clear();

        int w = Math.min(560, width - 12), h = Math.min(340, height - 12);
        float[] moved = Config.POSITIONS.getOrDefault("menu", new float[]{0, 0});
        int x = (width - w) / 2 + (int) (moved[0] * width), y = (height - h) / 2 + (int) (moved[1] * height);
        x = Math.max(0, Math.min(width - w, x));
        y = Math.max(0, Math.min(height - h, y));
        int slide = (int) ((1 - open) * 30);
        switch (Config.MENU.idx(0)) {
            case 0 -> y += slide;
            case 1 -> y -= slide;
            case 2 -> x -= slide;
            default -> x += slide;
        }

        Draw.shadow(g, x, y, w, h, 12, 22, Colors.alpha(Colors.theme(0), 0.30f));
        Draw.rect(g, x, y, w, h, 12, 0xF2090910);
        Draw.border(g, x, y, w, h, 12, 0x1CFFFFFF);

        topBar(g, x, y, w, mouseX, mouseY);
        g.fill(x + 1, y + TOP, x + w - 1, y + TOP + 1, 0x14FFFFFF);
        content(g, x + PAD, y + TOP + 8, w - PAD * 2, h - TOP - DOCK - 20, mouseX, mouseY, dt);
        dock(g, x, y, w, h, mouseX, mouseY);
    }

    private void topBar(DrawContext g, int x, int y, int w, int mouseX, int mouseY) {
        // логотип: за него окно можно перетащить, ПКМ возвращает в центр
        hits.add(new Hit(x + 8, y + 5, 78, 24, button -> {
            if (button == 1) Config.POSITIONS.remove("menu");
            else moving = true;
        }));
        Draw.gradient(g, x + 14, y + 11, 12, 12, 4, Colors.alpha(Colors.theme(0), 1f), Colors.alpha(Colors.theme(0.45f), 1f));
        g.drawText(textRenderer, "Prism", x + 31, y + 13, Colors.alpha(Colors.theme(0), 1f), true);

        // вкладки Visuals / HUD / Utilities
        int tx = x + 98;
        for (int i = 0; i < Config.Category.GROUPS.length; i++) {
            int index = i;
            String label = Config.Category.GROUPS[i];
            int tw = textRenderer.getWidth(label);
            Hit hit = new Hit(tx - 6, y + 6, tw + 12, 24, button -> {
                group = index;
                tab = firstOf(index);
                search = "";
                scroll = scrollTarget = 0;
            });
            hits.add(hit);
            boolean active = group == i;
            g.drawText(textRenderer, label, tx, y + 13, active ? 0xFFFFFFFF : hit.contains(mouseX, mouseY) ? 0xFFB8B8C8 : 0xFF6A6A7A, false);
            if (active) {
                Draw.gradient(g, tx, y + TOP - 4, tw, 2, 1, Colors.alpha(Colors.theme(0), 1f), Colors.alpha(Colors.theme(0.4f), 1f));
            }
            tx += tw + 12;
            if (i < Config.Category.GROUPS.length - 1) g.fill(tx - 6, y + 13, tx - 5, y + 21, 0x20FFFFFF);
        }

        // справа налево: слоты конфигов, редактор HUD, поиск
        int rx = x + w - 14;
        for (int i = 3; i >= 1; i--) {
            int slot = i, sx = rx - 16;
            Hit hit = new Hit(sx, y + 9, 16, 16, button -> {
                if (button == 1) {
                    Config.saveSlot(slot);
                    Notify.push("Сохранено в слот " + slot);
                } else {
                    Notify.push(Config.loadSlot(slot) ? "Загружен слот " + slot : "Слот " + slot + " пуст");
                }
            });
            hits.add(hit);
            Draw.rect(g, sx, y + 9, 16, 16, 5, hit.contains(mouseX, mouseY) ? 0xFF2A2A3C : 0xFF171722);
            g.drawText(textRenderer, Integer.toString(i), sx + 5, y + 13, 0xFFFFFFFF, false);
            rx = sx - 4;
        }
        String editLabel = "Редактор";
        int ew = textRenderer.getWidth(editLabel) + 14, ex = rx - ew;
        Hit edit = new Hit(ex, y + 9, ew, 16, button -> client.setScreen(new HudEditScreen()));
        hits.add(edit);
        Draw.rect(g, ex, y + 9, ew, 16, 5, edit.contains(mouseX, mouseY) ? 0xFF2A2A3C : 0xFF171722);
        g.drawText(textRenderer, editLabel, ex + 7, y + 13, 0xFFFFFFFF, false);

        int sw = Math.max(60, Math.min(130, ex - 8 - (tx + 4)));
        int sx = ex - 8 - sw;
        Draw.rect(g, sx, y + 9, sw, 16, 8, 0xFF12121B);
        Draw.border(g, sx, y + 9, sw, 16, 8, 0x14FFFFFF);
        String shown = search.isEmpty() ? "Поиск" : search + "_";
        g.drawText(textRenderer, textRenderer.trimToWidth(shown, sw - 14), sx + 8, y + 13,
                search.isEmpty() ? 0xFF5C5C6E : 0xFFFFFFFF, false);
    }

    private static Config.Category firstOf(int groupIndex) {
        for (Config.Category c : Config.Category.values()) if (c.group == groupIndex) return c;
        return Config.Category.TARGET;
    }

    private void dock(DrawContext g, int x, int y, int w, int h, int mouseX, int mouseY) {
        List<Config.Category> list = new ArrayList<>();
        for (Config.Category c : Config.Category.values()) if (c.group == group) list.add(c);
        int total = 12;
        for (Config.Category c : list) total += textRenderer.getWidth(c.title) + 18;
        total += (list.size() - 1) * 4;
        int dx = x + (w - total) / 2, dy = y + h - DOCK - 6;
        Draw.shadow(g, dx, dy, total, DOCK, 10, 10, 0x60000000);
        Draw.rect(g, dx, dy, total, DOCK, 10, 0xFF10101A);
        Draw.border(g, dx, dy, total, DOCK, 10, 0x1AFFFFFF);
        int bx = dx + 6;
        for (Config.Category c : list) {
            int bw = textRenderer.getWidth(c.title) + 18;
            Hit hit = new Hit(bx, dy + 4, bw, 22, button -> {
                tab = c;
                search = "";
                scroll = scrollTarget = 0;
            });
            hits.add(hit);
            boolean active = c == tab && search.isEmpty();
            if (active) {
                Draw.gradient(g, bx, dy + 4, bw, 22, 7, Colors.alpha(Colors.theme(0), 0.95f), Colors.alpha(Colors.theme(0.35f), 0.8f));
            } else if (hit.contains(mouseX, mouseY)) {
                Draw.rect(g, bx, dy + 4, bw, 22, 7, 0xFF1E1E2C);
            }
            g.drawText(textRenderer, c.title, bx + 9, dy + 4 + 7, active ? 0xFFFFFFFF : 0xFF9A9AAC, false);
            bx += bw + 4;
        }
    }

    private List<Config.Module> visible() {
        String query = search.toLowerCase(Locale.ROOT);
        return Config.MODULES.stream()
                .filter(m -> query.isEmpty() ? m.category == tab : m.name.toLowerCase(Locale.ROOT).contains(query))
                .toList();
    }

    private void content(DrawContext g, int x, int top, int w, int areaH, int mouseX, int mouseY, float dt) {
        int gap = 6, columnW = (w - gap) / 2;
        float[] heights = {0, 0};
        g.enableScissor(x - 2, top, x + w + 2, top + areaH);
        for (Config.Module m : visible()) {
            int column = heights[0] <= heights[1] ? 0 : 1;
            int cx = x + column * (columnW + gap);
            int cy = top + (int) (heights[column] - scroll);
            int cardH = CARD + (m.expanded ? m.settings.size() * SUB + 4 : 0);
            m.anim += ((m.enabled ? 1 : 0) - m.anim) * Math.min(1, dt * 15);
            if (cy + cardH > top && cy < top + areaH) card(g, m, cx, cy, columnW, cardH, top, areaH, mouseX, mouseY);
            heights[column] += cardH + 6;
        }
        g.disableScissor();
        maxScroll = Math.max(0, Math.max(heights[0], heights[1]) - areaH);
        scrollTarget = Math.min(scrollTarget, maxScroll);
    }

    /** Добавляет область только в пределах видимой части списка. */
    private void clipped(float x, float y, float w, float h, int top, int areaH, IntConsumer action) {
        float from = Math.max(y, top), to = Math.min(y + h, top + areaH);
        if (to > from) hits.add(new Hit(x, from, w, to - from, action));
    }

    private void card(DrawContext g, Config.Module m, int x, int y, int w, int h, int top, int areaH, int mouseX, int mouseY) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + CARD
                && mouseY >= top && mouseY < top + areaH;
        Draw.rect(g, x, y, w, h, 8, hover ? 0xFF181824 : 0xFF12121B);
        if (m.anim > 0.01f) {
            Draw.gradient(g, x, y, w, h, 8, Colors.alpha(Colors.theme(y * 0.002f), 0.16f * m.anim),
                    Colors.alpha(Colors.theme(y * 0.002f + 0.3f), 0.02f));
            Draw.border(g, x, y, w, h, 8, Colors.alpha(Colors.theme(y * 0.002f), 0.55f * m.anim));
        } else {
            Draw.border(g, x, y, w, h, 8, 0x10FFFFFF);
        }

        boolean tag = m.key > 0 || binding == m;
        g.drawText(textRenderer, textRenderer.trimToWidth(m.name, w - 80), x + 12, y + (tag ? 6 : 11),
                m.enabled ? 0xFFFFFFFF : 0xFF9A9AAC, false);
        if (binding == m) {
            g.drawText(textRenderer, "нажми клавишу...", x + 12, y + 17, 0xFFFFD060, false);
        } else if (m.key > 0) {
            String key = InputUtil.fromKeyCode(m.key, 0).getLocalizedText().getString();
            g.drawText(textRenderer, "[" + key + "]", x + 12, y + 17, 0xFF6A6A7A, false);
        }

        // «···» открывает настройки
        int dotsX = x + w - 62, dotsY = y + CARD / 2 - 1;
        int dotColor = m.expanded ? Colors.alpha(Colors.theme(0), 1f) : 0xFF8A8A9C;
        for (int i = 0; i < 3; i++) g.fill(dotsX + 6 + i * 5, dotsY, dotsX + 8 + i * 5, dotsY + 2, dotColor);
        clipped(dotsX, y, 26, CARD, top, areaH, button -> m.expanded = !m.expanded);

        // тумблер
        int sx = x + w - 38;
        Draw.rect(g, sx, y + 8, 28, 14, 7, 0xFF2A2A3A);
        if (m.anim > 0.01f) {
            Draw.gradient(g, sx, y + 8, 28, 14, 7, Colors.alpha(Colors.theme(0), m.anim), Colors.alpha(Colors.theme(0.35f), m.anim));
        }
        Draw.rect(g, sx + 2 + 14 * m.anim, y + 10, 10, 10, 5, 0xFFFFFFFF);

        clipped(x, y, w, CARD, top, areaH, button -> {
            if (button == 0) {
                m.enabled = !m.enabled;
                Notify.push(m.name + (m.enabled ? " включён" : " выключен"));
            } else if (button == 1) {
                m.expanded = !m.expanded;
            } else if (button == 2) {
                binding = m;
            }
        });

        if (!m.expanded) return;
        g.fill(x + 10, y + CARD - 1, x + w - 10, y + CARD, 0x14FFFFFF);
        int sy = y + CARD + 2;
        for (Config.Setting s : m.settings) {
            g.drawText(textRenderer, textRenderer.trimToWidth(s.name, w - 70), x + 12, sy + 2, 0xFFB8B8C8, false);
            String value = s.display();
            if (s.names == null) {
                g.drawText(textRenderer, value, x + w - 12 - textRenderer.getWidth(value), sy + 2, 0xFFFFFFFF, false);
                float k = (s.value - s.min) / (s.max - s.min);
                int trackX = x + 12, span = w - 24;
                Draw.rect(g, trackX, sy + 14, span, 3, 1.5f, 0xFF2A2A3C);
                Draw.gradient(g, trackX, sy + 14, Math.max(2, span * k), 3, 1.5f,
                        Colors.alpha(Colors.theme(0), 1f), Colors.alpha(Colors.theme(0.3f), 1f));
                Draw.rect(g, trackX + span * k - 3, sy + 12.5f, 6, 6, 3, 0xFFFFFFFF);
                clipped(x, sy, w, SUB, top, areaH, button -> {
                    dragging = s;
                    dragX = trackX;
                    dragWidth = span;
                });
            } else {
                String chip = "< " + value + " >";
                int cw = textRenderer.getWidth(chip);
                Draw.rect(g, x + 12, sy + 11, w - 24, 10, 4, 0xFF1C1C2A);
                g.drawText(textRenderer, chip, x + (w - cw) / 2, sy + 12, Colors.alpha(Colors.theme(0), 1f), false);
                clipped(x, sy, w, SUB, top, areaH, button -> s.cycle(button == 1 ? -1 : 1));
            }
            sy += SUB;
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (Hit hit : List.copyOf(hits)) {
            if (!hit.contains(mx, my)) continue;
            hit.action().accept(button);
            if (dragging != null) drag(mx);
            return true;
        }
        return false;
    }

    private void drag(double mx) {
        double k = Math.max(0, Math.min(1, (mx - dragX) / dragWidth));
        dragging.set((float) (dragging.min + (dragging.max - dragging.min) * k));
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (moving) {
            float[] p = Config.POSITIONS.getOrDefault("menu", new float[]{0, 0});
            Config.POSITIONS.put("menu", new float[]{p[0] + (float) (dx / width), p[1] + (float) (dy / height)});
            return true;
        }
        if (dragging == null) return false;
        drag(mx);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = null;
        moving = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget - vertical * 28));
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (binding != null) {
            // Esc или Delete снимают бинд
            binding.key = keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_DELETE ? 0 : keyCode;
            binding = null;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (binding != null || search.length() >= 24) return false;
        search += chr;
        scroll = scrollTarget = 0;
        return true;
    }

    @Override
    public void close() {
        Config.save();
        super.close();
    }

    @Override
    public boolean shouldPause() { return false; }
}
