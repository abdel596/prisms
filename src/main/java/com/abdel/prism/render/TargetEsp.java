package com.abdel.prism.render;

import com.abdel.prism.config.Config;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;

public final class TargetEsp {
    private static final double TAU = Math.PI * 2;

    /**
     * @param t    время анимации в секундах
     * @param fade появление и исчезновение 0..1
     */
    public static void draw(Mesh mesh, LivingEntity target, float tickDelta, double t, float fade) {
        Vec3d feet = target.getLerpedPos(tickDelta);
        double h = target.getHeight(), w = target.getWidth();
        double size = Config.ESP.get(1);
        double time = t * Config.ESP.get(2);
        int count = Config.ESP.idx(3);
        float glow = Config.ESP.get(4);
        float hurt = Math.min(1f, target.hurtTime / 10f);
        double radius = (w * 0.9 + 0.25) * (0.6 + 0.4 * size) * (1.6 - 0.6 * fade) - hurt * 0.12;
        Vec3d center = feet.add(0, h / 2, 0);
        Ctx c = new Ctx(mesh, feet, center, h, radius, size, time, count, glow, hurt, fade);

        switch (Config.ESP.idx(0)) {
            case 0 -> crystals(c);
            case 1 -> cubes(c);
            case 2 -> ghosts(c);
            case 3 -> ring(c);
            case 4 -> marker(c);
            case 5 -> atom(c);
            case 6 -> helix(c);
            case 7 -> stars(c);
            case 8 -> crown(c);
            case 9 -> pyramids(c);
            case 10 -> sphere(c);
            case 11 -> lightning(c);
            case 12 -> chains(c);
            case 13 -> butterflies(c);
            case 14 -> box(c);
            default -> swords(c);
        }
    }

    private record Ctx(Mesh mesh, Vec3d feet, Vec3d center, double h, double radius, double size,
                       double time, int count, float glow, float hurt, float fade) {
        int color(float offset) { return Colors.mix(Colors.theme(offset), 0xFF2040, hurt); }
        Vec3d orbit(double angle, double y, double r) {
            return feet.add(Math.cos(angle) * r, y, Math.sin(angle) * r);
        }
    }

    private static void crystals(Ctx c) {
        for (int i = 0; i < c.count; i++) {
            double a = c.time * 1.4 + TAU * i / c.count;
            double y = c.h * (0.5 + 0.35 * Math.sin(c.time * 2 + i * 1.7));
            Vec3d p = c.orbit(a, y, c.radius);
            int rgb = c.color(i / (float) c.count);
            c.mesh.glow(p, 0.28 * c.size, rgb, 0.35f * c.glow * c.fade);
            c.mesh.crystal(p, 0.07 * c.size, 0.16 * c.size, c.time * 3 + i, rgb, c.fade);
        }
    }

    private static void cubes(Ctx c) {
        for (int i = 0; i < c.count; i++) {
            double dir = i % 2 == 0 ? 1 : -1;
            double a = c.time * 1.2 * dir + TAU * i / c.count;
            double y = c.h * (i + 0.5) / c.count + Math.sin(c.time * 3 + i) * 0.1;
            Vec3d p = c.orbit(a, y, c.radius * (1 + 0.1 * Math.sin(c.time * 2 + i)));
            int rgb = c.color(i / (float) c.count);
            c.mesh.glow(p, 0.22 * c.size, rgb, 0.3f * c.glow * c.fade);
            c.mesh.cube(p, 0.07 * c.size, (float) (c.time * 2 + i), (float) (c.time * 1.5), rgb, c.fade);
        }
    }

    private static void ghosts(Ctx c) {
        int ghosts = Math.max(2, Math.min(5, c.count / 2));
        int length = 28;
        for (int g = 0; g < ghosts; g++) {
            for (int s = 0; s < length; s++) {
                double past = c.time * 2.6 - s * 0.07;
                double a = past + TAU * g / ghosts;
                double y = c.h / 2 + Math.sin(past * 0.9 + g * 2.1) * c.h * 0.42;
                float k = 1f - s / (float) length;
                c.mesh.glow(c.orbit(a, y, c.radius), 0.2 * c.size * k, c.color(g / (float) ghosts + s * 0.008f),
                        0.55f * k * c.fade * Math.max(0.2f, c.glow));
            }
        }
    }

    private static void ring(Ctx c) {
        double phase = c.time * 2.2;
        double y = c.h * (0.5 - 0.5 * Math.cos(phase));
        double tail = -Math.sin(phase) * c.h * 0.28 * c.size;
        int segments = 48;
        for (int i = 0; i < segments; i++) {
            double a = TAU * i / segments, b = TAU * (i + 1) / segments;
            int c1 = c.color(i / (float) segments), c2 = c.color((i + 1) / (float) segments);
            Vec3d p1 = c.orbit(a, y, c.radius), p2 = c.orbit(b, y, c.radius);
            c.mesh.quad(p1, p2, p2.add(0, tail, 0), p1.add(0, tail, 0),
                    Colors.alpha(c1, 0.55f * c.fade), Colors.alpha(c2, 0.55f * c.fade),
                    Colors.alpha(c2, 0), Colors.alpha(c1, 0));
            c.mesh.line(p1, p2, 0.025 * c.size, Colors.alpha(c1, c.fade), Colors.alpha(c2, c.fade));
        }
    }

    private static void marker(Ctx c) {
        double r = 0.55 * c.size * (1 + 0.08 * Math.sin(c.time * 4)) * (2 - c.fade);
        double spin = Math.sin(c.time * 1.3) * Math.PI;
        c.mesh.glow(c.center, r * 1.4, c.color(0), 0.18f * c.glow * c.fade);
        for (int i = 0; i < 4; i++) {
            double a = spin + Math.PI / 2 * i + Math.PI / 4;
            Vec3d corner = c.mesh.billboard(c.center, r, a);
            int rgb = c.color(i / 4f);
            int solid = Colors.alpha(rgb, c.fade), soft = Colors.alpha(rgb, 0.1f * c.fade);
            c.mesh.line(corner, c.mesh.billboard(c.center, r * 0.78, a + 0.55), 0.045 * c.size, solid, soft);
            c.mesh.line(corner, c.mesh.billboard(c.center, r * 0.78, a - 0.55), 0.045 * c.size, solid, soft);
            c.mesh.glow(corner, 0.12 * c.size, rgb, 0.7f * c.glow * c.fade);
        }
    }

    private static void atom(Ctx c) {
        int segments = 48;
        double r = c.radius * 1.1;
        for (int ring = 0; ring < 3; ring++) {
            float tilt = (float) (0.9 * Math.sin(c.time * 0.5 + ring * 2) + (ring - 1) * 0.5);
            float yaw = (float) (c.time * 0.6 + TAU * ring / 3);
            int rgb = c.color(ring / 3f);
            Vec3d prev = c.center.add(new Vec3d(r, 0, 0).rotateZ(tilt).rotateY(yaw));
            for (int i = 1; i <= segments; i++) {
                double a = TAU * i / segments;
                Vec3d next = c.center.add(new Vec3d(Math.cos(a) * r, 0, Math.sin(a) * r).rotateZ(tilt).rotateY(yaw));
                int col = Colors.alpha(rgb, 0.45f * c.fade);
                c.mesh.line(prev, next, 0.015 * c.size, col, col);
                prev = next;
            }
            double e = c.time * 4 + ring * 2.1;
            Vec3d electron = c.center.add(new Vec3d(Math.cos(e) * r, 0, Math.sin(e) * r).rotateZ(tilt).rotateY(yaw));
            c.mesh.glow(electron, 0.2 * c.size, rgb, c.fade * Math.max(0.3f, c.glow * 0.8f));
            c.mesh.glow(electron, 0.07 * c.size, 0xFFFFFF, c.fade);
        }
    }

    private static void helix(Ctx c) {
        int points = 60;
        for (int strand = 0; strand < 2; strand++) {
            Vec3d prev = null;
            for (int i = 0; i <= points; i++) {
                double k = i / (double) points;
                double a = k * TAU * 2 + c.time * 2.5 + Math.PI * strand;
                Vec3d p = c.orbit(a, k * c.h, c.radius);
                float alpha = (float) Math.sin(k * Math.PI) * c.fade;
                int rgb = c.color((float) k + strand * 0.5f);
                if (prev != null) c.mesh.line(prev, p, 0.05 * c.size, Colors.alpha(rgb, alpha), Colors.alpha(rgb, alpha));
                if (i % 6 == 0) c.mesh.glow(p, 0.14 * c.size, rgb, 0.6f * alpha * c.glow);
                prev = p;
            }
        }
    }

    private static void stars(Ctx c) {
        for (int i = 0; i < c.count * 2; i++) {
            double a = c.time * (0.6 + (i % 3) * 0.35) + i * 2.399;
            double life = (c.time * 0.35 + i * 0.137) % 1.0;
            double y = life * (c.h + 0.5);
            float alpha = (float) Math.sin(life * Math.PI) * c.fade;
            Vec3d p = c.orbit(a, y, c.radius * (0.85 + 0.3 * ((i * 7) % 5) / 5.0));
            int rgb = c.color(i * 0.07f);
            c.mesh.glow(p, 0.18 * c.size, rgb, 0.35f * alpha * c.glow);
            c.mesh.star(p, 0.09 * c.size, c.time * 2 + i, rgb, alpha);
        }
    }

    private static void crown(Ctx c) {
        int spikes = Math.max(5, c.count);
        double r = c.radius * 0.65;
        double y = c.h + 0.3 + Math.sin(c.time * 2) * 0.06;
        for (int i = 0; i < spikes; i++) {
            double a = c.time + TAU * i / spikes, b = c.time + TAU * (i + 1) / spikes;
            Vec3d low1 = c.orbit(a, y, r), low2 = c.orbit(b, y, r);
            Vec3d peak = c.orbit((a + b) / 2, y + 0.28 * c.size, r * 1.1);
            int rgb = c.color(i / (float) spikes);
            int solid = Colors.alpha(rgb, c.fade), soft = Colors.alpha(rgb, 0.25f * c.fade);
            c.mesh.tri(low1, low2, peak, soft, soft, solid);
            c.mesh.line(low1, low2, 0.03, solid, solid);
            c.mesh.line(low1, peak, 0.02, solid, solid);
            c.mesh.line(peak, low2, 0.02, solid, solid);
            c.mesh.glow(peak, 0.1 * c.size, rgb, 0.8f * c.glow * c.fade);
        }
        c.mesh.ring(c.feet.add(0, 0.03, 0), c.radius, c.radius * 0.5, 40, 0.6f * c.fade);
    }

    private static void pyramids(Ctx c) {
        for (int i = 0; i < c.count; i++) {
            double a = c.time * 1.1 + TAU * i / c.count;
            double y = c.h / 2 + (i % 2 == 0 ? 1 : -1) * c.h * 0.22;
            double pulse = c.radius * (1.25 + 0.18 * Math.sin(c.time * 4 + i));
            Vec3d base = c.orbit(a, y, pulse);
            Vec3d tip = c.orbit(a, y, pulse - 0.3 * c.size);
            int rgb = c.color(i / (float) c.count);
            c.mesh.glow(base, 0.2 * c.size, rgb, 0.3f * c.glow * c.fade);
            c.mesh.pyramid(base, tip, 0.09 * c.size, c.time * 3, rgb, c.fade);
        }
    }

    private static void sphere(Ctx c) {
        int points = 90;
        double r = Math.max(c.h * 0.6, c.radius) * c.size;
        for (int i = 0; i < points; i++) {
            double y = 1 - 2.0 * (i + 0.5) / points;
            double ring = Math.sqrt(1 - y * y);
            double a = i * 2.399963 + c.time;
            Vec3d p = c.center.add(Math.cos(a) * ring * r, y * r, Math.sin(a) * ring * r);
            float wave = 0.5f + 0.5f * (float) Math.sin(c.time * 4 + y * 5);
            c.mesh.glow(p, 0.05 + 0.05 * wave, c.color((float) y * 0.5f), c.fade * (0.35f + 0.65f * wave));
        }
    }

    private static void lightning(Ctx c) {
        long frame = (long) (c.time * 14);
        for (int bolt = 0; bolt < c.count; bolt++) {
            java.util.Random random = new java.util.Random(frame * 31 + bolt);
            double a = random.nextDouble() * TAU;
            Vec3d prev = c.orbit(a, random.nextDouble() * c.h, c.radius);
            int rgb = c.color(bolt / (float) c.count);
            for (int s = 0; s < 6; s++) {
                a += random.nextGaussian() * 0.35;
                Vec3d next = c.orbit(a, Math.max(0, Math.min(c.h, prev.y - c.feet.y + random.nextGaussian() * 0.3)),
                        c.radius + random.nextGaussian() * 0.12);
                int col = Colors.alpha(rgb, c.fade);
                c.mesh.line(prev, next, 0.03 * c.size, col, col);
                c.mesh.glow(next, 0.12 * c.size, rgb, 0.3f * c.glow * c.fade);
                prev = next;
            }
        }
    }

    private static void chains(Ctx c) {
        int links = 22;
        for (int chain = 0; chain < 2; chain++) {
            double tilt = chain == 0 ? 0.3 : -0.3;
            for (int i = 0; i < links; i++) {
                double a = TAU * i / links + c.time * (chain == 0 ? 1.2 : -1.2);
                Vec3d p = c.orbit(a, c.h / 2 + Math.sin(a - c.time * (chain == 0 ? 1.2 : -1.2)) * tilt * c.h, c.radius);
                Vec3d along = new Vec3d(-Math.sin(a), 0, Math.cos(a)).multiply(0.08 * c.size);
                Vec3d across = i % 2 == 0 ? new Vec3d(0, 0.05 * c.size, 0)
                        : new Vec3d(Math.cos(a), 0, Math.sin(a)).multiply(0.05 * c.size);
                int col = Colors.alpha(c.color(i / (float) links), c.fade);
                Vec3d f = p.add(along), l = p.add(across), b = p.subtract(along), r = p.subtract(across);
                c.mesh.line(f, l, 0.018, col, col);
                c.mesh.line(l, b, 0.018, col, col);
                c.mesh.line(b, r, 0.018, col, col);
                c.mesh.line(r, f, 0.018, col, col);
            }
        }
    }

    private static void butterflies(Ctx c) {
        for (int i = 0; i < c.count; i++) {
            double a = c.time * 0.9 + TAU * i / c.count;
            double y = c.h * (0.5 + 0.45 * Math.sin(c.time * 1.3 + i * 2.2));
            Vec3d p = c.orbit(a, y, c.radius * 1.1);
            Vec3d out = new Vec3d(Math.cos(a), 0, Math.sin(a));
            Vec3d forward = new Vec3d(-Math.sin(a), 0, Math.cos(a));
            double flap = Math.sin(c.time * 14 + i) * 0.9;
            double s = 0.16 * c.size;
            int rgb = c.color(i / (float) c.count);
            int solid = Colors.alpha(rgb, c.fade), soft = Colors.alpha(rgb, 0.3f * c.fade);
            for (int side = -1; side <= 1; side += 2) {
                Vec3d wing = out.multiply(side * Math.cos(flap) * s).add(0, Math.sin(flap) * s, 0);
                Vec3d front = p.add(wing).add(forward.multiply(s * 0.7));
                Vec3d back = p.add(wing.multiply(0.7)).subtract(forward.multiply(s * 0.7));
                c.mesh.tri(p, front, back, soft, solid, soft);
                c.mesh.line(p, front, 0.012, solid, solid);
            }
            c.mesh.glow(p, 0.15 * c.size, rgb, 0.4f * c.glow * c.fade);
        }
    }

    private static void box(Ctx c) {
        double r = c.radius * 0.8;
        float yaw = (float) c.time;
        for (int corner = 0; corner < 8; corner++) {
            double sx = (corner & 1) == 0 ? -1 : 1, sz = (corner & 4) == 0 ? -1 : 1;
            boolean top = (corner & 2) != 0;
            Vec3d p = c.feet.add(new Vec3d(sx * r, top ? c.h + 0.1 : 0, sz * r).rotateY(yaw));
            int col = Colors.alpha(c.color(corner / 8f), c.fade);
            Vec3d x = c.feet.add(new Vec3d(sx * r * 0.45, top ? c.h + 0.1 : 0, sz * r).rotateY(yaw));
            Vec3d z = c.feet.add(new Vec3d(sx * r, top ? c.h + 0.1 : 0, sz * r * 0.45).rotateY(yaw));
            c.mesh.line(p, x, 0.035 * c.size, col, col);
            c.mesh.line(p, z, 0.035 * c.size, col, col);
            c.mesh.line(p, p.add(0, (top ? -1 : 1) * c.h * 0.25, 0), 0.035 * c.size, col, col);
            c.mesh.glow(p, 0.1 * c.size, c.color(corner / 8f), 0.6f * c.glow * c.fade);
        }
    }

    private static void swords(Ctx c) {
        for (int i = 0; i < c.count; i++) {
            double a = c.time * 1.5 + TAU * i / c.count;
            double y = c.h + 0.35 + Math.sin(c.time * 3 + i) * 0.08;
            Vec3d hilt = c.orbit(a, y, c.radius * 0.9);
            Vec3d tip = hilt.add(0, -0.55 * c.size, 0);
            Vec3d side = new Vec3d(-Math.sin(a), 0, Math.cos(a)).multiply(0.055 * c.size);
            int rgb = c.color(i / (float) c.count);
            int solid = Colors.alpha(rgb, c.fade), soft = Colors.alpha(rgb, 0.35f * c.fade);
            c.mesh.tri(hilt.add(side), hilt.subtract(side), tip, soft, soft, solid);
            c.mesh.line(hilt.add(side), tip, 0.012, solid, solid);
            c.mesh.line(hilt.subtract(side), tip, 0.012, solid, solid);
            c.mesh.line(hilt.add(side.multiply(2.4)), hilt.subtract(side.multiply(2.4)), 0.03 * c.size, solid, solid);
            c.mesh.line(hilt, hilt.add(0, 0.16 * c.size, 0), 0.025 * c.size, solid, solid);
            c.mesh.glow(tip, 0.1 * c.size, rgb, 0.7f * c.glow * c.fade);
        }
    }
}
