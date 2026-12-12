package com.abdel.prism.render;

import com.abdel.prism.config.Config;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/** Пузыри и вспышки при ударе, граффити и подписи в мире. */
public final class Overlays {
    private static final class Bubble {
        final Vec3d pos;
        int age;
        Bubble(Vec3d pos) { this.pos = pos; }
    }

    private record Spray(Vec3d center, Vec3d u, Vec3d v, int shape, double size) {}

    private static final List<Bubble> BUBBLES = new ArrayList<>();
    private static final List<Spray> SPRAYS = new ArrayList<>();
    private static LivingEntity flashed;
    private static Object world;

    public static void hit(LivingEntity target) {
        flashed = target;
        if (Config.HITBUBBLE.enabled) BUBBLES.add(new Bubble(target.getPos().add(0, target.getHeight() * 0.6, 0)));
        if (BUBBLES.size() > 20) BUBBLES.remove(0);
    }

    public static void tick(MinecraftClient client) {
        if (client.world != world) {
            world = client.world;
            BUBBLES.clear();
            SPRAYS.clear();
            flashed = null;
        }
        BUBBLES.removeIf(b -> ++b.age > 14);
    }

    public static void spray(MinecraftClient client) {
        if (!Config.GRAFFITI.enabled) return;
        if (!(client.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        Vec3d normal = new Vec3d(hit.getSide().getOffsetX(), hit.getSide().getOffsetY(), hit.getSide().getOffsetZ());
        Vec3d u = normal.y == 0 ? normal.crossProduct(new Vec3d(0, 1, 0)) : new Vec3d(1, 0, 0);
        Vec3d v = u.crossProduct(normal);
        if (v.y < 0) v = v.multiply(-1);
        SPRAYS.add(new Spray(hit.getPos().add(normal.multiply(0.012)), u, v,
                Config.GRAFFITI.idx(0), Config.GRAFFITI.get(1)));
        if (SPRAYS.size() > 60) SPRAYS.remove(0);
    }

    public static void render(Mesh mesh, MinecraftClient client, float delta) {
        for (Bubble b : BUBBLES) {
            float k = Math.min(1f, (b.age + delta) / 15f);
            double r = (0.2 + 0.9 * k) * Config.HITBUBBLE.get(0);
            Vec3d prev = mesh.billboard(b.pos, r, 0);
            for (int i = 1; i <= 32; i++) {
                Vec3d next = mesh.billboard(b.pos, r, Math.PI * i / 16);
                int col = Colors.alpha(Colors.theme(i / 32f), 1 - k);
                mesh.line(prev, next, 0.07 * (1 - k) + 0.01, col, col);
                prev = next;
            }
            mesh.glow(b.pos, r, Colors.theme(0), 0.25f * (1 - k));
        }

        if (Config.HITCOLOR.enabled && flashed != null && !flashed.isRemoved() && flashed.hurtTime > 0
                && !flashed.isInvisible()) {
            int mode = Config.HITCOLOR.idx(0);
            int rgb = mode == 0 ? Colors.theme(0) : mode == 1 ? 0xFF2030 : mode == 2 ? 0xFFFFFF : 0xFFE030;
            Vec3d feet = flashed.getLerpedPos(delta);
            float alpha = Config.HITCOLOR.get(1) * flashed.hurtTime / 10f;
            for (int i = 0; i < 4; i++) {
                mesh.glow(feet.add(0, flashed.getHeight() * (i + 0.5) / 4, 0), flashed.getWidth() * 0.95, rgb, alpha);
            }
        }

        for (Spray s : SPRAYS) {
            int steps = s.shape() == 0 ? 10 : 32;
            Vec3d prev = null;
            for (int i = 0; i <= steps; i++) {
                double a = Math.PI * 2 * i / steps + Math.PI / 2;
                double x, y;
                if (s.shape() == 1) {
                    double t = Math.PI * 2 * i / steps;
                    x = Math.pow(Math.sin(t), 3);
                    y = (13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t)) / 16;
                } else {
                    double r = s.shape() == 0 && i % 2 == 1 ? 0.42 : 1;
                    x = Math.cos(a) * r;
                    y = Math.sin(a) * r;
                }
                Vec3d p = s.center().add(s.u().multiply(x * s.size())).add(s.v().multiply(y * s.size()));
                if (prev != null) {
                    int col = Colors.alpha(Colors.theme(i / (float) steps), 0.95f);
                    mesh.tri(s.center(), prev, p, Colors.alpha(Colors.theme(0), 0.25f),
                            Colors.alpha(Colors.theme(0), 0.25f), Colors.alpha(Colors.theme(0), 0.25f));
                    mesh.line(prev, p, 0.03, col, col);
                }
                prev = p;
            }
        }
    }

    /** Подписи рисуются отдельным обработчиком после основного меша. */
    public static void text(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return;
        MatrixStack matrices = context.matrixStack();
        VertexConsumerProvider consumers = context.consumers();
        if (matrices == null || consumers == null) return;
        float delta = context.tickCounter().getTickDelta(false);
        Camera camera = context.camera();

        if (Config.PHRASE.enabled && !client.options.getPerspective().isFirstPerson() && !client.player.isInvisible()) {
            String[] phrases = {Config.customText, "gg", "^_^", ">:)", "<3", "zzz", "o7"};
            double y = client.player.getHeight() * ModelFx.heightScale() + (Config.NAMETAG.enabled ? 0.85 : 0.55);
            label(client, matrices, consumers, camera, client.player.getLerpedPos(delta).add(0, y, 0),
                    phrases[Config.PHRASE.idx(0)], Colors.alpha(Colors.theme(0), 1f));
        }

        if (!Config.TNT.enabled) return;
        for (Entity entity : client.world.getEntities()) {
            if (!(entity instanceof TntEntity tnt) || tnt.squaredDistanceTo(client.player) > 32 * 32) continue;
            String time = String.format("%.1f", Math.max(0, tnt.getFuse() - delta) / 20f);
            label(client, matrices, consumers, camera, tnt.getLerpedPos(delta).add(0, 1.4, 0), time, 0xFFFF5050);
        }
    }

    private static void label(MinecraftClient client, MatrixStack matrices, VertexConsumerProvider consumers,
                              Camera camera, Vec3d pos, String text, int color) {
        Vec3d at = pos.subtract(camera.getPos());
        matrices.push();
        matrices.translate(at.x, at.y, at.z);
        matrices.multiply(camera.getRotation());
        matrices.scale(0.025f, -0.025f, 0.025f);
        client.textRenderer.draw(text, -client.textRenderer.getWidth(text) / 2f, 0, color, false,
                matrices.peek().getPositionMatrix(), consumers, TextRenderer.TextLayerType.NORMAL, 0x60000000,
                LightmapTextureManager.MAX_LIGHT_COORDINATE);
        matrices.pop();
    }
}
