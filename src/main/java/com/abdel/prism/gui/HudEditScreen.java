package com.abdel.prism.gui;

import com.abdel.prism.config.Config;
import com.abdel.prism.hud.Draw;
import com.abdel.prism.hud.Hud;
import com.abdel.prism.render.Colors;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Перетаскивание элементов HUD мышкой. ПКМ возвращает позицию по умолчанию. */
public class HudEditScreen extends Screen {
    private Hud.Element held;
    private double offsetX, offsetY;

    public HudEditScreen() { super(Text.literal("HUD")); }

    @Override
    public void renderBackground(DrawContext g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0x50000000);
    }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        if (client.player == null) return;
        for (Hud.Element e : Hud.ELEMENTS) {
            if (!e.module().enabled) continue;
            e.draw(g, true);
            int x = e.x(width), y = e.y(height);
            int color = Colors.alpha(Colors.theme(0), e == held ? 1f : 0.5f);
            g.drawBorder(x - 1, y - 1, e.w() + 2, e.h() + 2, color);
        }
        g.drawCenteredTextWithShadow(textRenderer, "Тащи мышкой. ПКМ сбрасывает. Список по центру включает виджеты.",
                width / 2, height / 2 - 100, 0xFFFFFFFF);
        if (Config.CUSTOMTEXT.enabled) {
            g.drawCenteredTextWithShadow(textRenderer, "Печатай, чтобы изменить свой текст", width / 2,
                    height / 2 - 88, 0xFFFFD060);
        }
        for (int i = 0; i < Hud.ELEMENTS.size(); i++) {
            Config.Module m = Hud.ELEMENTS.get(i).module();
            int x = listX(i), y = listY(i);
            Draw.rect(g, x, y, 104, 13, 4, m.enabled ? Colors.alpha(Colors.theme(0), 0.75f) : 0xD0161621);
            g.drawText(textRenderer, textRenderer.trimToWidth(m.name, 98), x + 4, y + 3, 0xFFFFFFFF, false);
        }
    }

    private int listX(int i) { return width / 2 - 160 + (i % 3) * 108; }
    private int listY(int i) { return height / 2 - 72 + (i / 3) * 15; }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (!Config.CUSTOMTEXT.enabled || Config.customText.length() >= 32) return false;
        Config.customText += chr;
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE && Config.CUSTOMTEXT.enabled && !Config.customText.isEmpty()) {
            Config.customText = Config.customText.substring(0, Config.customText.length() - 1);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (int i = 0; i < Hud.ELEMENTS.size(); i++) {
            if (mx >= listX(i) && mx < listX(i) + 104 && my >= listY(i) && my < listY(i) + 13) {
                Config.Module m = Hud.ELEMENTS.get(i).module();
                m.enabled = !m.enabled;
                return true;
            }
        }
        for (int i = Hud.ELEMENTS.size() - 1; i >= 0; i--) {
            Hud.Element e = Hud.ELEMENTS.get(i);
            int x = e.x(width), y = e.y(height);
            if (!e.module().enabled || mx < x || mx > x + e.w() || my < y || my > y + e.h()) continue;
            if (button == 1) {
                Config.POSITIONS.remove(e.module().id);
            } else {
                held = e;
                offsetX = mx - x;
                offsetY = my - y;
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (held == null) return false;
        Config.POSITIONS.put(held.module().id,
                new float[]{(float) ((mx - offsetX) / width), (float) ((my - offsetY) / height)});
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        held = null;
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
