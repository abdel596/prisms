package com.abdel.prism.render;

import com.abdel.prism.config.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Крылья, спутники, аура, следы, эффекты килла и следы снарядов. */
public final class Extras {
    private static final double TAU = Math.PI * 2;

    private static final class Mark {
        final Vec3d pos;
        final int life;
        int age;
        Mark(Vec3d pos, int life) { this.pos = pos; this.life = life; }
    }

    private static final List<Mark> KILLS = new ArrayList<>();
    private static final List<Mark> STEPS = new ArrayList<>();
    private static final List<Mark> WAVES = new ArrayList<>();
    private static final Map<Integer, Deque<Vec3d>> PROJECTILES = new HashMap<>();
    private static Object world;
    private static boolean wasOnGround = true, leftFoot;
    private static double fallSpeed, walked;

    public static void kill(Vec3d pos) {
        com.abdel.prism.hud.FunHud.onKill();
        if (Config.KILL.enabled) KILLS.add(new Mark(pos, 30));
    }

    public static void tick(MinecraftClient client) {
        if (client.world != world) {
            world = client.world;
            KILLS.clear(); STEPS.clear(); WAVES.clear(); PROJECTILES.clear();
        }
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || client.isPaused()) return;

        KILLS.removeIf(m -> ++m.age >= m.life);
        STEPS.removeIf(m -> ++m.age >= m.life);
        WAVES.removeIf(m -> ++m.age >= m.life);

        boolean onGround = player.isOnGround();
        if (Config.LANDING.enabled && onGround && !wasOnGround && fallSpeed < -0.55) {
            WAVES.add(new Mark(player.getPos().add(0, 0.03, 0), 22));
        }
        fallSpeed = player.getVelocity().y;
        wasOnGround = onGround;

        if (Config.STEPS.enabled && onGround) {
            walked += Math.hypot(player.getX() - player.prevX, player.getZ() - player.prevZ);
            if (walked > 0.9) {
                walked = 0;
                leftFoot = !leftFoot;
                double yaw = Math.toRadians(player.getYaw());
                double side = leftFoot ? 0.18 : -0.18;
                STEPS.add(new Mark(player.getPos().add(Math.cos(yaw) * side, 0.02, Math.sin(yaw) * side), 60));
            }
        }

        if (!Config.PROJECTILES.enabled) { PROJECTILES.clear(); return; }
        Map<Integer, Deque<Vec3d>> alive = new HashMap<>();
        for (Entity entity : client.world.getEntities()) {
            if (!(entity instanceof ProjectileEntity)) continue;
            Deque<Vec3d> path = PROJECTILES.getOrDefault(entity.getId(), new ArrayDeque<>());
            if (entity.squaredDistanceTo(entity.prevX, entity.prevY, entity.prevZ) > 0.01) path.addFirst(entity.getPos());
            else path.pollLast();
            while (path.size() > Config.PROJECTILES.idx(0)) path.pollLast();
            alive.put(entity.getId(), path);
        }
        PROJECTILES.clear();
        PROJECTILES.putAll(alive);
    }

    public static void render(Mesh mesh, MinecraftClient client, float delta, double time, boolean firstPerson) {
        ClientPlayerEntity player = client.player;
        if (player == null) return;

        for (Mark m : KILLS) killEffect(mesh, m, delta, time);

        for (Mark m : WAVES) {
            float k = Math.min(1f, (m.age + delta) / m.life);
            for (int i = 0; i < 3; i++) {
                double r = 3.0 * k * (1 - i * 0.22);
                mesh.ring(m.pos.add(0, i * 0.02, 0), r, r * 0.25, 40, (1 - k) * (1 - i * 0.25f));
            }
        }

        for (Mark m : STEPS) {
            float a = 1 - (m.age + delta) / m.life;
            mesh.ring(m.pos, 0.14, 0.14, 14, a);
        }

        for (Deque<Vec3d> path : PROJECTILES.values()) {
            Vec3d prev = null;
            int i = 0, n = path.size();
            for (Vec3d p : path) {
                float a = 1 - i / (float) n;
                int rgb = Colors.theme(i * 0.03f);
                if (prev != null) mesh.line(prev, p, 0.09 * a, Colors.alpha(rgb, a), Colors.alpha(rgb, a * 0.7f));
                if (i == 0) mesh.glow(p, 0.3, rgb, 0.6f);
                prev = p;
                i++;
            }
        }

        if (player.isInvisible()) return;
        Vec3d feet = player.getLerpedPos(delta);

        // аура и спутники низко или в стороне, поэтому видны и от первого лица
        if (Config.AURA.enabled) {
            for (int i = 0; i < 28; i++) {
                double life = (time * 0.45 + i * 0.173) % 1.0;
                double a = i * 2.399 + time * 0.7;
                Vec3d p = feet.add(Math.cos(a) * 0.65, life * 1.9, Math.sin(a) * 0.65);
                float alpha = (float) Math.sin(life * Math.PI) * (firstPerson ? 0.35f : 0.8f);
                mesh.glow(p, 0.09, Colors.theme(i * 0.05f), alpha);
            }
        }
        if (Config.SATELLITES.enabled) {
            int count = Config.SATELLITES.idx(0);
            for (int i = 0; i < count; i++) {
                double a = time * 1.3 + TAU * i / count;
                Vec3d p = feet.add(Math.cos(a) * 1.15, 0.9 + Math.sin(time * 2 + i) * 0.35, Math.sin(a) * 1.15);
                int rgb = Colors.theme(i / (float) count);
                mesh.glow(p, 0.25, rgb, 0.5f);
                mesh.crystal(p, 0.06, 0.12, time * 3, rgb, 0.9f);
            }
        }
        if (Config.WINGS.enabled && !firstPerson) wings(mesh, player, feet, delta, time);
    }

    private static void wings(Mesh mesh, ClientPlayerEntity player, Vec3d feet, float delta, double time) {
        double size = Config.WINGS.get(0);
        double yaw = Math.toRadians(player.prevBodyYaw + (player.bodyYaw - player.prevBodyYaw) * delta);
        Vec3d back = new Vec3d(Math.sin(yaw), 0, -Math.cos(yaw));
        Vec3d right = new Vec3d(Math.cos(yaw), 0, Math.sin(yaw));
        Vec3d root = feet.add(0, (player.isSneaking() ? 1.05 : 1.3) * ModelFx.heightScale(), 0).add(back.multiply(0.2));
        double flap = 0.45 + 0.3 * Math.sin(time * 3 * Config.WINGS.get(1));
        double[][] shape = {{0.45, 0.55}, {0.95, 0.75}, {1.35, 0.55}, {1.2, 0.2}, {1.05, -0.15}, {0.75, -0.25}, {0.5, -0.55}};
        for (int side = -1; side <= 1; side += 2) {
            Vec3d out = right.multiply(side * Math.cos(flap)).add(back.multiply(Math.sin(flap)));
            Vec3d prev = null;
            for (int i = 0; i < shape.length; i++) {
                Vec3d p = root.add(out.multiply(shape[i][0] * size)).add(0, shape[i][1] * size, 0);
                int rgb = Colors.theme(i * 0.07f);
                int col = Colors.alpha(rgb, 0.95f);
                mesh.line(root, p, 0.018, Colors.alpha(rgb, 0.3f), Colors.alpha(rgb, 0.7f));
                if (prev != null) {
                    mesh.tri(root, prev, p, Colors.alpha(rgb, 0.12f), Colors.alpha(rgb, 0.45f), Colors.alpha(rgb, 0.45f));
                    mesh.line(prev, p, 0.035, col, col);
                }
                mesh.glow(p, 0.1, rgb, 0.5f);
                prev = p;
            }
        }
    }

    private static Vec3d heart(Mesh mesh, Vec3d c, double t) {
        double x = 16 * Math.pow(Math.sin(t), 3);
        double y = 13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t);
        return mesh.billboard(c, Math.hypot(x, y) * 0.011, Math.atan2(y, x));
    }

    private static void killEffect(Mesh mesh, Mark m, float delta, double time) {
        float k = Math.min(1f, (m.age + delta) / m.life);
        float a = 1 - k;
        int rgb = Colors.theme(0);
        switch (Config.KILL.idx(0)) {
            case 0 -> {
                for (int i = 0; i < 3; i++) {
                    mesh.line(m.pos, m.pos.add(0, 30, 0), (0.15 + i * 0.35) * (1 - k * 0.6),
                            Colors.alpha(i == 0 ? 0xFFFFFF : rgb, a / (i + 1)), Colors.alpha(rgb, 0));
                }
                mesh.ring(m.pos.add(0, 0.05, 0), 4 * k, 1.2 * k, 40, a);
            }
            case 1 -> {
                Vec3d center = m.pos.add(0, 1, 0);
                for (int i = 0; i < 80; i++) {
                    double y = 1 - 2.0 * (i + 0.5) / 80;
                    double ring = Math.sqrt(1 - y * y), angle = i * 2.399963;
                    Vec3d dir = new Vec3d(Math.cos(angle) * ring, y, Math.sin(angle) * ring);
                    double d = 3.5 * (1 - Math.pow(1 - k, 3));
                    Vec3d p = center.add(dir.multiply(d));
                    mesh.line(p, center.add(dir.multiply(d * 0.75)), 0.05 * a,
                            Colors.alpha(Colors.theme(i * 0.02f), a), Colors.alpha(rgb, 0));
                }
                mesh.glow(center, 1.5 * a, 0xFFFFFF, a);
            }
            case 2 -> {
                for (int i = 0; i < 24; i++) {
                    double s = i / 24.0;
                    double h = k * 4 - s * 1.2;
                    if (h < 0) continue;
                    Vec3d p = m.pos.add(Math.sin(h * 3 + time) * 0.35, h + 0.5, Math.cos(h * 3 + time) * 0.35);
                    mesh.glow(p, 0.35 * (1 - s), Colors.mix(0xFFFFFF, rgb, (float) s), a * (float) (1 - s));
                }
            }
            case 4 -> {
                for (int burst = 0; burst < 4; burst++) {
                    float start = burst * 0.15f;
                    float t = (k - start) / (1 - start);
                    if (t <= 0) continue;
                    Vec3d center = m.pos.add(Math.sin(burst * 2.4) * 1.2, 2.5 + burst * 0.7, Math.cos(burst * 2.4) * 1.2);
                    int col = Colors.theme(burst * 0.25f);
                    for (int i = 0; i < 36; i++) {
                        double y = 1 - 2.0 * (i + 0.5) / 36;
                        double ring = Math.sqrt(1 - y * y), angle = i * 2.399963;
                        Vec3d p = center.add(Math.cos(angle) * ring * t * 2, y * t * 2 - t * t, Math.sin(angle) * ring * t * 2);
                        mesh.glow(p, 0.12, col, 1 - t);
                    }
                }
            }
            case 5 -> {
                Vec3d center = m.pos.add(0, 1.2, 0);
                for (int i = 0; i < 70; i++) {
                    double d = (1 - (k * 1.5 + i * 0.037) % 1.0) * 2.5;
                    double angle = i * 2.399963 + (2.5 - d) * 2.5 + time * 3;
                    Vec3d p = center.add(Math.cos(angle) * d, Math.sin(i) * d * 0.15, Math.sin(angle) * d);
                    mesh.glow(p, 0.12, Colors.theme(i * 0.02f), a);
                }
                mesh.ring(center, 0.7, 0.4, 32, a);
            }
            case 6 -> {
                for (int i = 0; i < 12; i++) {
                    double angle = i * 2.399963;
                    Vec3d p = m.pos.add(Math.cos(angle) * 0.7, 0.5 + k * (2 + i % 4 * 0.5), Math.sin(angle) * 0.7);
                    int col = Colors.alpha(0xFF3D77, a);
                    Vec3d prev = heart(mesh, p, 0);
                    for (int s = 1; s <= 14; s++) {
                        Vec3d next = heart(mesh, p, TAU * s / 14);
                        mesh.tri(p, prev, next, col, col, col);
                        prev = next;
                    }
                }
            }
            default -> {
                Random random = new Random(m.age / 3 + (long) (m.pos.x * 100));
                Vec3d prev = m.pos;
                for (int i = 1; i <= 14; i++) {
                    Vec3d next = m.pos.add(random.nextGaussian() * 0.45, i * 1.6, random.nextGaussian() * 0.45);
                    mesh.line(prev, next, 0.14, Colors.alpha(0xFFFFFF, a), Colors.alpha(0xFFFFFF, a));
                    mesh.line(prev, next, 0.55, Colors.alpha(rgb, a * 0.35f), Colors.alpha(rgb, a * 0.35f));
                    prev = next;
                }
                mesh.glow(m.pos, 2.0 * a, rgb, a);
            }
        }
    }
}
