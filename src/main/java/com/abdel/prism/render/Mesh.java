package com.abdel.prism.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Свой рендер: все фигуры собираются в один буфер треугольников и уходят одним draw call.
 * Координаты на входе мировые, камера вычитается здесь.
 */
public final class Mesh {
    private final Matrix4f matrix;
    private final Vec3d cam;
    private final Vector3f right, up;
    private final BufferBuilder buffer;

    public Mesh(Matrix4f matrix, Camera camera) {
        this.matrix = matrix;
        this.cam = camera.getPos();
        this.right = new Vector3f(1, 0, 0).rotate(camera.getRotation());
        this.up = new Vector3f(0, 1, 0).rotate(camera.getRotation());
        this.buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
    }

    public Vec3d cam() { return cam; }

    private void vertex(Vec3d p, int argb) {
        buffer.vertex(matrix, (float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z)).color(argb);
    }

    public void tri(Vec3d a, Vec3d b, Vec3d c, int ca, int cb, int cc) {
        vertex(a, ca); vertex(b, cb); vertex(c, cc);
    }

    public void quad(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int ca, int cb, int cc, int cd) {
        tri(a, b, c, ca, cb, cc);
        tri(a, c, d, ca, cc, cd);
    }

    /** Линия-лента, всегда повёрнутая к камере. */
    public void line(Vec3d a, Vec3d b, double width, int ca, int cb) {
        Vec3d side = b.subtract(a).crossProduct(a.subtract(cam));
        if (side.lengthSquared() < 1.0e-10) return;
        side = side.normalize().multiply(width / 2);
        quad(a.add(side), b.add(side), b.subtract(side), a.subtract(side), ca, cb, cb, ca);
    }

    /** Мягкое круглое свечение, смотрит на камеру. */
    public void glow(Vec3d c, double radius, int rgb, float alpha) {
        if (alpha <= 0.003f) return;
        int inner = Colors.alpha(rgb, alpha);
        int outer = Colors.alpha(rgb, 0);
        int segments = 12;
        Vec3d prev = billboard(c, radius, 0);
        for (int i = 1; i <= segments; i++) {
            Vec3d next = billboard(c, radius, Math.PI * 2 * i / segments);
            tri(c, prev, next, inner, outer, outer);
            prev = next;
        }
    }

    /** Точка на круге в плоскости экрана. */
    public Vec3d billboard(Vec3d c, double radius, double angle) {
        double x = Math.cos(angle) * radius, y = Math.sin(angle) * radius;
        return c.add(right.x * x + up.x * y, right.y * x + up.y * y, right.z * x + up.z * y);
    }

    /** Горизонтальное кольцо с затуханием внутрь. */
    public void ring(Vec3d c, double radius, double thickness, int segments, float alpha) {
        for (int i = 0; i < segments; i++) {
            double a = Math.PI * 2 * i / segments, b = Math.PI * 2 * (i + 1) / segments;
            int c1 = Colors.theme(i / (float) segments), c2 = Colors.theme((i + 1) / (float) segments);
            Vec3d o1 = c.add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
            Vec3d o2 = c.add(Math.cos(b) * radius, 0, Math.sin(b) * radius);
            double in = radius - thickness;
            Vec3d i1 = c.add(Math.cos(a) * in, 0, Math.sin(a) * in);
            Vec3d i2 = c.add(Math.cos(b) * in, 0, Math.sin(b) * in);
            quad(o1, o2, i2, i1, Colors.alpha(c1, alpha), Colors.alpha(c2, alpha), Colors.alpha(c2, 0), Colors.alpha(c1, 0));
        }
    }

    /** Октаэдр (кристалл), вращается вокруг своей оси. */
    public void crystal(Vec3d c, double w, double h, double spin, int rgb, float alpha) {
        Vec3d top = c.add(0, h, 0), bottom = c.add(0, -h, 0);
        Vec3d[] mid = new Vec3d[4];
        for (int i = 0; i < 4; i++) {
            double a = spin + Math.PI / 2 * i;
            mid[i] = c.add(Math.cos(a) * w, 0, Math.sin(a) * w);
        }
        for (int i = 0; i < 4; i++) {
            Vec3d a = mid[i], b = mid[(i + 1) % 4];
            float shade = 0.25f + 0.15f * i;
            int face = Colors.alpha(rgb, alpha * shade);
            int light = Colors.alpha(Colors.mix(rgb, 0xFFFFFF, 0.5f), alpha * shade);
            tri(top, a, b, light, face, face);
            tri(bottom, a, b, face, face, face);
            int edge = Colors.alpha(rgb, alpha);
            line(a, b, w * 0.08, edge, edge);
            line(a, top, w * 0.08, edge, edge);
            line(a, bottom, w * 0.08, edge, edge);
        }
    }

    /** Куб, крутящийся по двум осям. */
    public void cube(Vec3d c, double half, float yaw, float pitch, int rgb, float alpha) {
        Vec3d[] v = new Vec3d[8];
        for (int i = 0; i < 8; i++) {
            Vec3d p = new Vec3d((i & 1) == 0 ? -half : half, (i & 2) == 0 ? -half : half, (i & 4) == 0 ? -half : half);
            v[i] = c.add(p.rotateX(pitch).rotateY(yaw));
        }
        int[][] faces = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
        int fill = Colors.alpha(rgb, alpha * 0.22f);
        for (int[] f : faces) quad(v[f[0]], v[f[1]], v[f[2]], v[f[3]], fill, fill, fill, fill);
        int[][] edges = {{0,1},{2,3},{4,5},{6,7},{0,2},{1,3},{4,6},{5,7},{0,4},{1,5},{2,6},{3,7}};
        int edge = Colors.alpha(rgb, alpha);
        for (int[] e : edges) line(v[e[0]], v[e[1]], half * 0.16, edge, edge);
    }

    /** Пирамида остриём в сторону tip. */
    public void pyramid(Vec3d base, Vec3d tip, double size, double spin, int rgb, float alpha) {
        Vec3d axis = tip.subtract(base).normalize();
        Vec3d u = axis.crossProduct(new Vec3d(0, 1, 0));
        u = u.lengthSquared() < 1.0e-6 ? new Vec3d(1, 0, 0) : u.normalize();
        Vec3d w = axis.crossProduct(u);
        Vec3d[] p = new Vec3d[3];
        for (int i = 0; i < 3; i++) {
            double a = spin + Math.PI * 2 / 3 * i;
            p[i] = base.add(u.multiply(Math.cos(a) * size)).add(w.multiply(Math.sin(a) * size));
        }
        int edge = Colors.alpha(rgb, alpha);
        for (int i = 0; i < 3; i++) {
            Vec3d a = p[i], b = p[(i + 1) % 3];
            int face = Colors.alpha(rgb, alpha * (0.2f + 0.15f * i));
            tri(tip, a, b, edge, face, face);
            line(a, b, size * 0.1, edge, edge);
            line(a, tip, size * 0.1, edge, edge);
        }
    }

    /** Плоская звезда лицом к камере. */
    public void star(Vec3d c, double radius, double spin, int rgb, float alpha) {
        int core = Colors.alpha(0xFFFFFF, alpha);
        int edge = Colors.alpha(rgb, alpha * 0.8f);
        for (int i = 0; i < 10; i++) {
            double a = spin + Math.PI / 5 * i, b = spin + Math.PI / 5 * (i + 1);
            tri(c, billboard(c, i % 2 == 0 ? radius : radius * 0.42, a),
                    billboard(c, i % 2 == 0 ? radius * 0.42 : radius, b), core, edge, edge);
        }
    }

    public void draw() { draw(true); }

    public void draw(boolean additive) {
        BuiltBuffer built = buffer.endNullable();
        if (built == null) return;
        RenderSystem.enableBlend();
        if (additive) RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        else RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        BufferRenderer.drawWithGlobalProgram(built);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    /** Непрозрачный проход: обычное смешивание и запись глубины, для освещённых моделей. */
    public void drawOpaque() {
        BuiltBuffer built = buffer.endNullable();
        if (built == null) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        BufferRenderer.drawWithGlobalProgram(built);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }
}
