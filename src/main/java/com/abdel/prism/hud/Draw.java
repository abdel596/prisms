package com.abdel.prism.hud;

import com.abdel.prism.config.Config;
import com.abdel.prism.render.Colors;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;

/** Свой 2D-рендер: скруглённые прямоугольники, градиенты и мягкие тени. */
public final class Draw {
    private static final int STEPS = 6;

    /** Контур скруглённого прямоугольника, расширенный на grow пикселей. */
    private static float[][] outline(float x, float y, float w, float h, float r, float grow) {
        r = Math.min(r, Math.min(w, h) / 2);
        float[][] points = new float[4 * (STEPS + 1)][2];
        float[][] centers = {{x + w - r, y + h - r}, {x + r, y + h - r}, {x + r, y + r}, {x + w - r, y + r}};
        for (int corner = 0; corner < 4; corner++) {
            for (int s = 0; s <= STEPS; s++) {
                double a = Math.PI / 2 * (corner + s / (double) STEPS);
                int i = corner * (STEPS + 1) + s;
                points[i][0] = centers[corner][0] + (float) Math.cos(a) * (r + grow);
                points[i][1] = centers[corner][1] + (float) Math.sin(a) * (r + grow);
            }
        }
        return points;
    }

    public static void rect(DrawContext g, float x, float y, float w, float h, float r, int color) {
        gradient(g, x, y, w, h, r, color, color);
    }

    /** Заливка с горизонтальным градиентом. Цвета в формате ARGB. */
    public static void gradient(DrawContext g, float x, float y, float w, float h, float r, int left, int right) {
        if (w <= 0 || h <= 0) return;
        float[][] p = outline(x, y, w, h, r, 0);
        BufferBuilder buffer = begin(g);
        Matrix4f m = g.getMatrices().peek().getPositionMatrix();
        for (int i = 0; i < p.length; i++) {
            float[] a = p[i], b = p[(i + 1) % p.length];
            vertex(buffer, m, x + w / 2, y + h / 2, at(x + w / 2, x, w, left, right));
            vertex(buffer, m, a[0], a[1], at(a[0], x, w, left, right));
            vertex(buffer, m, b[0], b[1], at(b[0], x, w, left, right));
        }
        end(buffer);
    }

    public static void shadow(DrawContext g, float x, float y, float w, float h, float r, float spread, int color) {
        float[][] in = outline(x, y, w, h, r, 0), out = outline(x, y, w, h, r, spread);
        BufferBuilder buffer = begin(g);
        Matrix4f m = g.getMatrices().peek().getPositionMatrix();
        int clear = color & 0x00FFFFFF;
        for (int i = 0; i < in.length; i++) {
            int j = (i + 1) % in.length;
            vertex(buffer, m, in[i][0], in[i][1], color);
            vertex(buffer, m, out[i][0], out[i][1], clear);
            vertex(buffer, m, out[j][0], out[j][1], clear);
            vertex(buffer, m, in[i][0], in[i][1], color);
            vertex(buffer, m, out[j][0], out[j][1], clear);
            vertex(buffer, m, in[j][0], in[j][1], color);
        }
        end(buffer);
    }

    /** Тонкая обводка скруглённого прямоугольника (внутрь на 1 пиксель). */
    public static void border(DrawContext g, float x, float y, float w, float h, float r, int color) {
        if (w <= 0 || h <= 0) return;
        float[][] in = outline(x, y, w, h, r, -1), out = outline(x, y, w, h, r, 0);
        BufferBuilder buffer = begin(g);
        Matrix4f m = g.getMatrices().peek().getPositionMatrix();
        for (int i = 0; i < in.length; i++) {
            int j = (i + 1) % in.length;
            vertex(buffer, m, in[i][0], in[i][1], color);
            vertex(buffer, m, out[i][0], out[i][1], color);
            vertex(buffer, m, out[j][0], out[j][1], color);
            vertex(buffer, m, in[i][0], in[i][1], color);
            vertex(buffer, m, out[j][0], out[j][1], color);
            vertex(buffer, m, in[j][0], in[j][1], color);
        }
        end(buffer);
    }

    /** Полоса прогресса: тёмная дорожка и градиентная заливка. k от 0 до 1. */
    public static void bar(DrawContext g, float x, float y, float w, float h, float k, int left, int right) {
        rect(g, x, y, w, h, h / 2, 0xB0181822);
        k = Math.max(0f, Math.min(1f, k));
        if (k > 0.001f) gradient(g, x, y, Math.max(h, w * k), h, h / 2, left, right);
    }

    /** Маленькая плашка-метка (например, ник). */
    public static void chip(DrawContext g, float x, float y, float w, float h, int fill, int line) {
        rect(g, x, y, w, h, Math.min(3f, h / 2), fill);
        border(g, x, y, w, h, Math.min(3f, h / 2), line);
    }

    /** Стандартная панель HUD. Вид задаёт модуль «Стиль HUD»: Pulse, Классика или Минимал. */
    public static void panel(DrawContext g, float x, float y, float w, float h) {
        int style = Config.HUDSTYLE.idx(0);
        float alpha = Config.HUDSTYLE.get(1), radius = Config.HUDSTYLE.get(2), glow = Config.HUDSTYLE.get(3);
        switch (style) {
            case 0 -> {
                if (glow > 0.01f) shadow(g, x, y, w, h, radius, 10, Colors.alpha(Colors.theme(0), 0.15f * glow));
                shadow(g, x, y, w, h, radius, 5, 0x38000000);
                rect(g, x, y, w, h, radius, Colors.alpha(0x0C0C14, alpha));
                border(g, x, y, w, h, radius, 0x18FFFFFF);
                gradient(g, x + radius, y + h - 1.5f, Math.max(1, w - radius * 2), 1.5f, 0.7f,
                        Colors.alpha(Colors.theme(0), 0.9f), Colors.alpha(Colors.theme(0.35f), 0.05f));
            }
            case 1 -> {
                shadow(g, x, y, w, h, 5, 6, 0x50000000);
                rect(g, x, y, w, h, 5, 0xC80E0E16);
                gradient(g, x + 5, y, w - 10, 1, 0.5f, Colors.alpha(Colors.theme(0), 1f), Colors.alpha(Colors.theme(0.35f), 1f));
            }
            default -> {
                rect(g, x, y, w, h, Math.min(radius, 3f), Colors.alpha(0x0A0A10, alpha * 0.85f));
                rect(g, x, y + 1, 1.5f, h - 2, 0.7f, Colors.alpha(Colors.theme(0), 1f));
            }
        }
    }

    private static int at(float px, float x, float w, int left, int right) {
        if (left == right) return left;
        float k = Math.max(0, Math.min(1, (px - x) / w));
        int alpha = (int) ((left >>> 24) + ((right >>> 24) - (left >>> 24)) * k);
        return (alpha << 24) | Colors.mix(left, right, k);
    }

    private static BufferBuilder begin(DrawContext g) {
        g.draw();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        return Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
    }

    private static void vertex(BufferBuilder buffer, Matrix4f m, float x, float y, int color) {
        buffer.vertex(m, x, y, 0).color(color);
    }

    private static void end(BufferBuilder buffer) {
        BuiltBuffer built = buffer.endNullable();
        if (built != null) BufferRenderer.drawWithGlobalProgram(built);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }
}
