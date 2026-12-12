package com.abdel.prism.render;

import com.abdel.prism.config.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Косметика на своём персонаже. Видна только тебе. */
public final class Cosmetics {
    private static final double TAU = Math.PI * 2;

    public static void render(Mesh mesh, MinecraftClient client, float delta, double time, boolean firstPerson) {
        ClientPlayerEntity player = client.player;
        if (player == null || player.isInvisible()) return;
        Vec3d feet = player.getLerpedPos(delta);
        double k = ModelFx.heightScale();
        float body = MathHelper.lerpAngleDegrees(delta, player.prevBodyYaw, player.bodyYaw);

        if (Config.PET.enabled) pet(mesh, feet, body, time);
        if (Config.WEAPONSIZE.enabled && Config.WEAPONSIZE.idx(1) == 1 && !player.getMainHandStack().isEmpty() && !firstPerson) {
            Vec3d hand = feet.add(local(-0.4, 0.8, 0.35, body, 0).multiply(k));
            for (int i = 0; i < 6; i++) {
                double a = time * 4 + TAU * i / 6;
                mesh.glow(hand.add(Math.cos(a) * 0.2, Math.sin(a * 1.7) * 0.2, Math.sin(a) * 0.2), 0.07,
                        Colors.theme(i / 6f), 0.9f);
            }
        }
        if (Config.WEAPONTRAIL.enabled) weaponTrail(mesh, player, feet, body, delta, k);

        // остальное только от третьего лица, чтобы не перекрывать обзор
        if (firstPerson) return;
        float head = MathHelper.lerpAngleDegrees(delta, player.prevHeadYaw, player.headYaw);
        float pitch = MathHelper.lerp(delta, player.prevPitch, player.getPitch());
        Vec3d neck = feet.add(0, (player.isSneaking() ? 1.2 : 1.5) * k, 0);

        if (Config.HORNS.enabled) horns(mesh, neck, head, pitch, k);
        if (Config.EARS.enabled) ears(mesh, neck, head, pitch, k);
        if (Config.GLASSES.enabled) glasses(mesh, neck, head, pitch, k);
        if (Config.CAPE.enabled) cape(mesh, player, feet, body, time, k);
        if (Config.TAIL.enabled) tail(mesh, feet, body, time, k);
    }

    /** Точка в системе координат персонажа: x вбок, y вверх, z вперёд. */
    private static Vec3d local(double x, double y, double z, float yaw, float pitch) {
        return new Vec3d(x, y, z)
                .rotateX((float) Math.toRadians(-pitch))
                .rotateY((float) Math.toRadians(-yaw));
    }

    private static Vec3d onHead(Vec3d neck, double x, double y, double z, float yaw, float pitch, double k) {
        return neck.add(local(x, y, z, yaw, pitch).multiply(k));
    }

    private static void horns(Mesh mesh, Vec3d neck, float yaw, float pitch, double k) {
        double s = Config.HORNS.get(0);
        for (int side = -1; side <= 1; side += 2) {
            Vec3d prev = onHead(neck, side * 0.14, 0.46, 0.08, yaw, pitch, k);
            for (int i = 1; i <= 6; i++) {
                double t = i / 6.0;
                Vec3d next = onHead(neck, side * (0.14 + 0.16 * t * s), 0.46 + 0.28 * t * s,
                        0.08 + 0.12 * t * t * s, yaw, pitch, k);
                int col = Colors.alpha(Colors.theme((float) t * 0.4f), 0.95f);
                mesh.line(prev, next, 0.09 * (1 - t * 0.8) * k, col, col);
                prev = next;
            }
            mesh.glow(prev, 0.08, Colors.theme(0.4f), 0.8f);
        }
    }

    private static void ears(Mesh mesh, Vec3d neck, float yaw, float pitch, double k) {
        for (int side = -1; side <= 1; side += 2) {
            Vec3d a = onHead(neck, side * 0.07, 0.48, 0, yaw, pitch, k);
            Vec3d b = onHead(neck, side * 0.25, 0.46, 0, yaw, pitch, k);
            Vec3d tip = onHead(neck, side * 0.23, 0.70, 0, yaw, pitch, k);
            int rgb = Colors.theme(side * 0.15f);
            int solid = Colors.alpha(rgb, 0.95f), soft = Colors.alpha(rgb, 0.5f);
            mesh.tri(a, b, tip, soft, soft, solid);
            mesh.line(a, tip, 0.022 * k, solid, solid);
            mesh.line(b, tip, 0.022 * k, solid, solid);
        }
    }

    private static void glasses(Mesh mesh, Vec3d neck, float yaw, float pitch, double k) {
        for (int side = -1; side <= 1; side += 2) {
            Vec3d a = onHead(neck, side * 0.03, 0.30, 0.27, yaw, pitch, k);
            Vec3d b = onHead(neck, side * 0.21, 0.30, 0.27, yaw, pitch, k);
            Vec3d c = onHead(neck, side * 0.19, 0.21, 0.27, yaw, pitch, k);
            Vec3d d = onHead(neck, side * 0.05, 0.21, 0.27, yaw, pitch, k);
            int fill = Colors.alpha(Colors.theme(0), 0.45f), edge = Colors.alpha(Colors.theme(0.3f), 1f);
            mesh.quad(a, b, c, d, fill, fill, fill, fill);
            mesh.line(a, b, 0.018 * k, edge, edge);
            mesh.line(b, c, 0.018 * k, edge, edge);
            mesh.line(c, d, 0.018 * k, edge, edge);
            mesh.line(d, a, 0.018 * k, edge, edge);
            mesh.line(b, onHead(neck, side * 0.26, 0.29, 0.02, yaw, pitch, k), 0.015 * k, edge, edge);
        }
        int bridge = Colors.alpha(Colors.theme(0.3f), 1f);
        mesh.line(onHead(neck, -0.03, 0.29, 0.27, yaw, pitch, k), onHead(neck, 0.03, 0.29, 0.27, yaw, pitch, k),
                0.015 * k, bridge, bridge);
    }

    private static void cape(Mesh mesh, ClientPlayerEntity player, Vec3d feet, float yaw, double time, double k) {
        double speed = Math.min(1.0, Math.hypot(player.getX() - player.prevX, player.getZ() - player.prevZ) * 4);
        double top = player.isSneaking() ? 1.15 : 1.42;
        double length = 0.95 * Config.CAPE.get(0);
        int rows = 12;
        Vec3d prevL = null, prevR = null;
        for (int i = 0; i <= rows; i++) {
            double t = i / (double) rows;
            double wave = Math.sin(time * (3 + speed * 6) - t * 5) * 0.05 * t * (0.4 + speed);
            double z = -0.16 - t * (0.08 + 0.55 * speed) + wave;
            double y = top - t * length * (1 - 0.35 * speed);
            Vec3d l = feet.add(local(-0.26 - 0.06 * t, y, z, yaw, 0).multiply(k));
            Vec3d r = feet.add(local(0.26 + 0.06 * t, y, z, yaw, 0).multiply(k));
            if (prevL != null) {
                int c1 = Colors.alpha(Colors.theme((float) t * 0.5f), 0.7f);
                mesh.quad(prevL, prevR, r, l, c1, c1, c1, c1);
                int edge = Colors.alpha(Colors.theme((float) t), 1f);
                mesh.line(prevL, l, 0.02, edge, edge);
                mesh.line(prevR, r, 0.02, edge, edge);
                if (i == rows) mesh.line(l, r, 0.03, edge, edge);
            }
            prevL = l;
            prevR = r;
        }
    }

    private static void tail(Mesh mesh, Vec3d feet, float yaw, double time, double k) {
        Vec3d prev = feet.add(local(0, 0.75, -0.15, yaw, 0).multiply(k));
        for (int i = 1; i <= 14; i++) {
            double t = i / 14.0;
            Vec3d next = feet.add(local(Math.sin(time * 2.5 - t * 3) * 0.25 * t,
                    0.75 - 0.4 * Math.sin(t * Math.PI) + 0.35 * t * t, -0.15 - 0.75 * t, yaw, 0).multiply(k));
            int col = Colors.alpha(Colors.theme((float) t * 0.5f), 0.95f);
            mesh.line(prev, next, (0.12 - 0.08 * t) * k, col, col);
            prev = next;
        }
        mesh.glow(prev, 0.14, Colors.theme(0.5f), 0.9f);
    }

    private static void pet(Mesh mesh, Vec3d feet, float yaw, double time) {
        Vec3d at = feet.add(local(0.85, 1.55 + Math.sin(time * 2.4) * 0.12, -0.3, yaw, 0));
        int rgb = Colors.theme(0.2f);
        mesh.glow(at, 0.4, rgb, 0.35f);
        switch (Config.PET.idx(0)) {
            case 0 -> mesh.crystal(at, 0.13, 0.22, time * 2, rgb, 1f);
            case 1 -> mesh.cube(at, 0.13, (float) (time * 1.5), (float) time, rgb, 1f);
            case 2 -> mesh.star(at, 0.2, time * 1.5, rgb, 1f);
            default -> {
                mesh.glow(at, 0.22, 0xFFFFFF, 0.9f);
                for (int i = 1; i < 10; i++) {
                    mesh.glow(at.add(Math.sin(time * 5 - i * 0.6) * 0.05, -i * 0.045, 0), 0.18 * (1 - i / 10.0), rgb, 0.6f);
                }
                for (int side = -1; side <= 1; side += 2) {
                    mesh.glow(mesh.billboard(at, 0.075, side < 0 ? 2.7 : 0.45), 0.035, 0x40C0FF, 1f);
                }
            }
        }
    }

    /** Дуга за оружием во время взмаха. */
    private static void weaponTrail(Mesh mesh, ClientPlayerEntity player, Vec3d feet, float yaw, float delta, double k) {
        float swing = player.getHandSwingProgress(delta);
        if (swing <= 0.01f || player.getMainHandStack().isEmpty()) return;
        double size = Config.WEAPONTRAIL.get(0);
        int steps = 18;
        Vec3d prevIn = null, prevOut = null;
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps * Math.min(1.0, swing * 1.4);
            double a = -1.3 + t * 2.6;
            double y = 1.45 - t * 0.7;
            Vec3d in = feet.add(local(Math.sin(a) * 0.75 * size, y, Math.cos(a) * 0.75 * size, yaw, 0).multiply(k));
            Vec3d out = feet.add(local(Math.sin(a) * 1.4 * size, y + 0.1, Math.cos(a) * 1.4 * size, yaw, 0).multiply(k));
            if (prevIn != null) {
                float alpha = (float) (i / (double) steps) * (1 - swing * 0.6f);
                int rgb = Colors.theme(i * 0.03f);
                mesh.quad(prevIn, prevOut, out, in, Colors.alpha(rgb, 0), Colors.alpha(rgb, alpha),
                        Colors.alpha(rgb, alpha), Colors.alpha(rgb, 0));
                mesh.line(prevOut, out, 0.03, Colors.alpha(0xFFFFFF, alpha), Colors.alpha(0xFFFFFF, alpha));
            }
            prevIn = in;
            prevOut = out;
        }
    }
}
