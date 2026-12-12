package com.abdel.prism.render;

import com.abdel.prism.config.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.Random;

/**
 * Космическое небо. Всё рисуется на сфере вокруг камеры дальше загруженных чанков,
 * поэтому блоки закрывают его по тесту глубины.
 */
public final class Sky {
    private static final double TAU = Math.PI * 2;
    private static final int MAX_STARS = 1500, MAX_CLOUDS = 14, PUFFS = 34;
    private static final Vec3d[] STARS = new Vec3d[MAX_STARS];
    private static final float[] STAR_SEED = new float[MAX_STARS];
    private static final Vec3d[][] CLOUDS = new Vec3d[MAX_CLOUDS][PUFFS];
    private static final float[][] CLOUD_SEED = new float[MAX_CLOUDS][PUFFS];
    private static final int[][] NEBULA_COLORS = {
            {0xB14CFF, 0xFF4FA3}, {0x19E6A0, 0x1976FF}, {0xFF6A00, 0xFF1E4D}, {0x3A2BFF, 0x00B8FF}
    };

    private static final int[][] SKIES = {
            {0xFF7A3D, 0x2A1B5C}, {0x0E3A4A, 0x02040F}, {0xFF2E88, 0x10104A},
            {0x7A0B1E, 0x08000A}, {0xFFB3D1, 0x7A5BC7}, {0x35C9E8, 0x06306B}
    };

    static {
        Random r = new Random(1337);
        for (int i = 0; i < MAX_STARS; i++) {
            STARS[i] = direction(r.nextDouble() * TAU, Math.asin(r.nextDouble() * 1.1 - 0.1));
            STAR_SEED[i] = r.nextFloat();
        }
        for (int c = 0; c < MAX_CLOUDS; c++) {
            double yaw = r.nextDouble() * TAU, pitch = 0.2 + r.nextDouble() * 0.9;
            for (int p = 0; p < PUFFS; p++) {
                CLOUDS[c][p] = direction(yaw + r.nextGaussian() * 0.22, pitch + r.nextGaussian() * 0.09);
                CLOUD_SEED[c][p] = r.nextFloat();
            }
        }
    }

    private static Vec3d direction(double yaw, double pitch) {
        return new Vec3d(Math.cos(pitch) * Math.cos(yaw), Math.sin(pitch), Math.cos(pitch) * Math.sin(yaw));
    }

    public static void render(Matrix4f matrix, Camera camera, double time) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.player.isSubmergedInWater()) return;
        boolean any = Config.SKYTYPE.enabled || Config.DARKSKY.enabled || Config.NEBULA.enabled || Config.STARFIELD.enabled
                || Config.AURORA.enabled || Config.METEORS.enabled || Config.GALAXY.enabled || Config.PLANET.enabled;
        if (!any) return;

        // радиус считаем от дальности, которую реально разрешил сервер, иначе сфера уходит за дальнюю плоскость
        // и в центре экрана остаётся пустой круг
        double radius = Math.max(48, client.options.getClampedViewDistance() * 16 * 1.5);
        Vec3d cam = camera.getPos();

        if (Config.SKYTYPE.enabled || Config.DARKSKY.enabled) {
            Mesh dome = new Mesh(matrix, camera);
            if (Config.SKYTYPE.enabled) {
                int mode = Config.SKYTYPE.idx(0);
                int horizon = mode < SKIES.length ? SKIES[mode][0] : Colors.theme(0);
                int zenith = mode < SKIES.length ? SKIES[mode][1] : Colors.mix(Colors.theme(0.5f), 0x000000, 0.7f);
                dome(dome, cam, radius * 1.05, Config.SKYTYPE.get(1), horizon, zenith);
            } else {
                dome(dome, cam, radius * 1.05, Config.DARKSKY.get(0), 0x0B0720, 0x010104);
            }
            dome.draw(false);
        }

        Mesh mesh = new Mesh(matrix, camera);
        if (Config.STARFIELD.enabled) stars(mesh, cam, radius, time);
        if (Config.NEBULA.enabled) nebula(mesh, cam, radius, time);
        if (Config.GALAXY.enabled) galaxy(mesh, cam, radius, time);
        if (Config.PLANET.enabled) planet(mesh, cam, radius);
        if (Config.AURORA.enabled) aurora(mesh, cam, radius, time);
        if (Config.METEORS.enabled) meteors(mesh, cam, radius, time);
        mesh.draw();
    }

    private static void dome(Mesh mesh, Vec3d cam, double r, float alpha, int horizon, int zenith) {
        int rings = 12, segments = 24;
        for (int i = 0; i < rings; i++) {
            double p1 = -0.5 + (Math.PI / 2 + 0.5) * i / rings;
            double p2 = -0.5 + (Math.PI / 2 + 0.5) * (i + 1) / rings;
            int c1 = Colors.alpha(Colors.mix(horizon, zenith, i / (float) rings), alpha);
            int c2 = Colors.alpha(Colors.mix(horizon, zenith, (i + 1) / (float) rings), alpha);
            for (int s = 0; s < segments; s++) {
                double a = TAU * s / segments, b = TAU * (s + 1) / segments;
                mesh.quad(cam.add(direction(a, p1).multiply(r)), cam.add(direction(b, p1).multiply(r)),
                        cam.add(direction(b, p2).multiply(r)), cam.add(direction(a, p2).multiply(r)), c1, c1, c2, c2);
            }
        }
    }

    private static void stars(Mesh mesh, Vec3d cam, double r, double time) {
        int count = (int) (Config.STARFIELD.idx(0) * Quality.factor());
        double size = r * 0.0022 * Config.STARFIELD.get(1);
        for (int i = 0; i < Math.min(count, MAX_STARS); i++) {
            float seed = STAR_SEED[i];
            float twinkle = 0.55f + 0.45f * (float) Math.sin(time * (1 + seed * 3) + seed * 40);
            Vec3d p = cam.add(STARS[i].rotateY((float) (time * 0.004)).multiply(r));
            double s = size * (0.5 + seed * seed * 1.8);
            int col = Colors.alpha(Colors.mix(0xFFFFFF, Colors.theme(seed), seed * 0.6f), twinkle);
            mesh.quad(mesh.billboard(p, s, 0), mesh.billboard(p, s, Math.PI / 2),
                    mesh.billboard(p, s, Math.PI), mesh.billboard(p, s, -Math.PI / 2), col, col, col, col);
        }
    }

    private static void nebula(Mesh mesh, Vec3d cam, double r, double time) {
        int style = Config.NEBULA.idx(0);
        float brightness = Config.NEBULA.get(1);
        int clouds = Config.NEBULA.idx(2);
        float spin = (float) (time * 0.01 * Config.NEBULA.get(3));
        int puffs = (int) (PUFFS * Quality.factor());
        for (int c = 0; c < clouds; c++) {
            for (int p = 0; p < puffs; p++) {
                float seed = CLOUD_SEED[c][p];
                int rgb = style == 0 ? Colors.theme(c * 0.13f + seed * 0.3f)
                        : Colors.mix(NEBULA_COLORS[style - 1][0], NEBULA_COLORS[style - 1][1], (c % 3) / 3f + seed * 0.3f);
                float pulse = 0.8f + 0.2f * (float) Math.sin(time * 0.5 + seed * 20);
                mesh.glow(cam.add(CLOUDS[c][p].rotateY(spin).multiply(r)), r * (0.06 + 0.12 * seed), rgb,
                        0.075f * brightness * pulse);
            }
        }
    }

    private static void galaxy(Mesh mesh, Vec3d cam, double r, double time) {
        Vec3d center = direction(1.2, 0.85);
        Vec3d u = center.crossProduct(new Vec3d(0, 1, 0)).normalize();
        Vec3d v = center.crossProduct(u);
        double scale = 0.35 * Config.GALAXY.get(0);
        for (int arm = 0; arm < 3; arm++) {
            for (int i = 0; i < 90; i++) {
                double k = i / 90.0;
                double a = TAU * arm / 3 + k * 4.2 - time * 0.05 + Math.sin(i * 12.9898) * 0.18;
                double d = k * scale;
                Vec3d dir = center.add(u.multiply(Math.cos(a) * d)).add(v.multiply(Math.sin(a) * d * 0.6)).normalize();
                mesh.glow(cam.add(dir.multiply(r)), r * (0.004 + 0.012 * (1 - k)), Colors.theme((float) k),
                        (float) (0.9 - 0.65 * k));
            }
        }
        mesh.glow(cam.add(center.multiply(r)), r * 0.07 * Config.GALAXY.get(0), 0xFFF1D0, 0.8f);
    }

    private static void planet(Mesh mesh, Vec3d cam, double r) {
        Vec3d center = cam.add(direction(-2.2, 0.55).multiply(r));
        double size = r * 0.07 * Config.PLANET.get(0);
        mesh.glow(center, size * 2.2, Colors.theme(0), 0.35f);
        int core = Colors.alpha(Colors.theme(0.5f), 0.55f), rim = Colors.alpha(Colors.theme(0), 0.8f);
        for (int i = 0; i < 40; i++) {
            mesh.tri(mesh.billboard(center, size * 0.35, 2.3), mesh.billboard(center, size, TAU * i / 40),
                    mesh.billboard(center, size, TAU * (i + 1) / 40), core, rim, rim);
        }
        for (int band = 0; band < 3; band++) {
            double rr = size * (1.5 + band * 0.2);
            Vec3d prev = null;
            for (int i = 0; i <= 60; i++) {
                double a = TAU * i / 60;
                Vec3d p = center.add(new Vec3d(Math.cos(a) * rr, 0, Math.sin(a) * rr).rotateZ(0.4f).rotateX(0.25f));
                int col = Colors.alpha(Colors.theme(band * 0.2f), 0.7f - band * 0.18f);
                if (prev != null) mesh.line(prev, p, size * 0.09, col, col);
                prev = p;
            }
        }
    }

    private static void aurora(Mesh mesh, Vec3d cam, double r, double time) {
        float brightness = Config.AURORA.get(0);
        int bands = Config.AURORA.idx(1), segments = 64;
        for (int band = 0; band < bands; band++) {
            Vec3d prevLow = null, prevHigh = null;
            float prevAlpha = 0;
            for (int i = 0; i <= segments; i++) {
                double yaw = TAU * i / segments;
                double wave = Math.sin(yaw * 3 + time * 0.35 + band * 2) * 0.08 + Math.sin(yaw * 7 - time * 0.6) * 0.035;
                double base = 0.22 + band * 0.14 + wave;
                double height = 0.2 + 0.1 * Math.sin(yaw * 5 + time + band);
                Vec3d low = cam.add(direction(yaw + band, base).multiply(r));
                Vec3d high = cam.add(direction(yaw + band, base + height).multiply(r));
                float alpha = brightness * (float) Math.max(0, 0.25 + 0.35 * Math.sin(yaw * 2 + time * 0.2 + band * 3));
                if (prevLow != null) {
                    int rgb = Colors.theme(band * 0.2f + i / (float) segments);
                    mesh.quad(prevLow, low, high, prevHigh, Colors.alpha(rgb, prevAlpha), Colors.alpha(rgb, alpha),
                            Colors.alpha(rgb, 0), Colors.alpha(rgb, 0));
                }
                prevLow = low;
                prevHigh = high;
                prevAlpha = alpha;
            }
        }
    }

    private static void meteors(Mesh mesh, Vec3d cam, double r, double time) {
        int count = Config.METEORS.idx(0);
        for (int i = 0; i < count; i++) {
            double cycle = time / 3.5 + i * 0.371;
            double life = (cycle - Math.floor(cycle)) * 2.5;
            if (life > 1) continue;
            Random random = new Random((long) Math.floor(cycle) * 131 + i);
            double yaw = random.nextDouble() * TAU, pitch = 0.5 + random.nextDouble() * 0.6;
            double dy = random.nextDouble() - 0.5;
            Vec3d head = cam.add(direction(yaw + dy * life, pitch - 0.45 * life).multiply(r));
            double back = life - 0.12;
            Vec3d tail = cam.add(direction(yaw + dy * back, pitch - 0.45 * back).multiply(r));
            float alpha = (float) Math.sin(life * Math.PI);
            mesh.line(head, tail, r * 0.004, Colors.alpha(0xFFFFFF, alpha), Colors.alpha(Colors.theme(0), 0));
            mesh.glow(head, r * 0.012, Colors.theme(0), alpha);
        }
    }
}
