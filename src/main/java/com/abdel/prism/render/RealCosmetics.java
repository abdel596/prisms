package com.abdel.prism.render;

import com.abdel.prism.config.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * Реалистичная косметика: настоящие поверхности с освещением вместо светящихся линий.
 * Плащ и хвост считаются физикой (верле), поэтому развеваются и цепляются за движение.
 * Видно только тебе и только от третьего лица.
 */
public final class RealCosmetics {
    private static final double TAU = Math.PI * 2;

    // ткань плаща: CW точек по ширине, CH по длине
    private static final int CW = 9, CH = 13;
    private static final Vec3d[] CP = new Vec3d[CW * CH], CQ = new Vec3d[CW * CH];
    private static boolean capeReady;

    // хвост: цепочка точек
    private static final int TN = 11;
    private static final Vec3d[] TP = new Vec3d[TN], TQ = new Vec3d[TN];
    private static boolean tailReady;

    private static long lastNs;
    private static float smoothLight = 1f;

    public static boolean any() {
        return Config.RCAPE.enabled || Config.RWINGS.enabled || Config.RTAIL.enabled || Config.REARS.enabled
                || Config.RHORNS.enabled || Config.CROWN.enabled || Config.HALO3D.enabled;
    }

    /** Преобразование из системы координат персонажа в мир. */
    private record Frame(Vec3d feet, float yaw, double k) {
        Vec3d pt(double x, double y, double z) {
            return feet.add(new Vec3d(x, y, z).rotateY((float) Math.toRadians(-yaw)).multiply(k));
        }
        Vec3d pt(Vec3d v) { return pt(v.x, v.y, v.z); }
        Vec3d dir(double x, double y, double z) {
            return new Vec3d(x, y, z).rotateY((float) Math.toRadians(-yaw)).normalize();
        }
        Vec3d dir(Vec3d v) { return dir(v.x, v.y, v.z); }
        Vec3d toLocal(Vec3d world) {
            return world.subtract(feet).rotateY((float) Math.toRadians(yaw)).multiply(1 / k);
        }
    }

    public static void render(Mesh solid, MinecraftClient client, float delta, double time, boolean firstPerson) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || player.isInvisible() || firstPerson) {
            capeReady = false;
            tailReady = false;
            return;
        }
        if (!Config.RCAPE.enabled) capeReady = false;
        if (!Config.RTAIL.enabled) tailReady = false;

        long now = System.nanoTime();
        double dt = lastNs == 0 ? 0.016 : Math.min(0.05, (now - lastNs) / 1.0e9);
        lastNs = now;

        // яркость от света в мире, чтобы ночью и в пещерах косметика темнела
        float level = client.world.getLightLevel(player.getBlockPos()) / 15f;
        smoothLight += (level - smoothLight) * 0.08f;
        float bright = 0.38f + 0.62f * smoothLight;
        float ambient = 0.62f - 0.42f * Config.LOOK.get(1);
        float spec = Config.LOOK.enabled ? Config.LOOK.get(0) : 0f;
        Lit lit = new Lit(solid, bright, ambient, spec);

        Vec3d feet = player.getLerpedPos(delta);
        double k = ModelFx.heightScale();
        float body = MathHelper.lerpAngleDegrees(delta, player.prevBodyYaw, player.bodyYaw);
        float head = MathHelper.lerpAngleDegrees(delta, player.prevHeadYaw, player.headYaw);
        float pitch = MathHelper.lerp(delta, player.prevPitch, player.getPitch());
        Frame bodyFrame = new Frame(feet, body, k);
        Vec3d neck = feet.add(0, (player.isSneaking() ? 1.2 : 1.5) * k, 0);

        if (Config.RCAPE.enabled) cape(lit, player, bodyFrame, dt, time);
        if (Config.RWINGS.enabled) wings(lit, player, bodyFrame, time);
        if (Config.RTAIL.enabled) tail(lit, player, bodyFrame, dt, time);
        if (Config.REARS.enabled) ears(lit, neck, head, pitch, k, time);
        if (Config.RHORNS.enabled) horns(lit, neck, head, pitch, k);
        if (Config.CROWN.enabled) crown(lit, neck, head, pitch, k);
        if (Config.HALO3D.enabled) halo(lit, feet, player, k, time);
    }

    // ------------------------------------------------------------------ вспомогательное

    private static Vec3d onHead(Vec3d neck, double x, double y, double z, float yaw, float pitch, double k) {
        return neck.add(new Vec3d(x, y, z)
                .rotateX((float) Math.toRadians(-pitch))
                .rotateY((float) Math.toRadians(-yaw)).multiply(k));
    }

    private static int shade(int rgb, float darken) { return Colors.mix(rgb, 0x000000, Math.max(0f, Math.min(1f, darken))); }

    private static int bright(int rgb, float lighten) { return Colors.mix(rgb, 0xFFFFFF, Math.max(0f, Math.min(1f, lighten))); }

    // ------------------------------------------------------------------ плащ

    private static int[] capeColors() {
        // внешняя сторона, подкладка, кайма
        return switch (Config.RCAPE.idx(0)) {
            case 0 -> new int[]{0x9B1C31, 0xE8D9B0, 0xE2B33C};
            case 1 -> new int[]{0x1B1B24, 0x4B1A6B, 0x8A5CFF};
            case 2 -> new int[]{shade(Colors.theme(0), 0.45f), shade(Colors.theme(0.4f), 0.55f), bright(Colors.theme(0.2f), 0.2f)};
            case 3 -> new int[]{0x1E4F9C, 0xDCE9FF, 0xC9D6E8};
            default -> new int[]{0x14684A, 0xCDEBD8, 0xE2B33C};
        };
    }

    private static double top(ClientPlayerEntity p) { return p.isSneaking() ? 1.17 : 1.42; }

    private static void resetCape(Frame f, ClientPlayerEntity p, double restV) {
        double top = top(p);
        for (int r = 0; r < CH; r++) {
            for (int c = 0; c < CW; c++) {
                double x = (-0.25 + 0.5 * c / (CW - 1)) * (1 + 0.3 * r / (CH - 1));
                Vec3d at = f.pt(x, top - r * restV / f.k(), -0.17 - 0.012 * r);
                CP[r * CW + c] = at;
                CQ[r * CW + c] = at;
            }
        }
        capeReady = true;
    }

    private static void cape(Lit lit, ClientPlayerEntity p, Frame f, double dt, double time) {
        double k = f.k();
        double length = 0.95 * Config.RCAPE.get(1);
        double restV = k * length / (CH - 1);
        double phys = Config.RCAPE.get(2);
        double top = top(p);

        Vec3d[] pins = new Vec3d[CW];
        for (int c = 0; c < CW; c++) pins[c] = f.pt(-0.25 + 0.5 * c / (CW - 1), top, -0.16);

        if (!capeReady || CP[0] == null || CP[0].squaredDistanceTo(pins[0]) > 16) resetCape(f, p, restV);

        int steps = Math.max(1, (int) Math.ceil(dt / (1.0 / 90)));
        double h = dt / steps;
        Vec3d wind = new Vec3d(Math.sin(time * 1.3) * 0.7, 0, Math.cos(time * 0.9) * 0.7).multiply(phys);
        double damping = Math.pow(0.985, h * 90);
        for (int s = 0; s < steps; s++) {
            for (int i = CW; i < CW * CH; i++) {
                Vec3d pos = CP[i], vel = pos.subtract(CQ[i]).multiply(damping);
                Vec3d acc = new Vec3d(wind.x, -16.0 * phys, wind.z);
                CQ[i] = pos;
                CP[i] = pos.add(vel).add(acc.multiply(h * h));
            }
            for (int iter = 0; iter < 5; iter++) {
                for (int c = 0; c < CW; c++) { CP[c] = pins[c]; CQ[c] = pins[c]; }
                for (int r = 0; r < CH; r++) {
                    double restH = k * 0.5 / (CW - 1) * (1 + 0.3 * r / (CH - 1));
                    for (int c = 0; c < CW; c++) {
                        int i = r * CW + c;
                        if (c < CW - 1) link(i, i + 1, restH);
                        if (r < CH - 1) link(i, i + CW, restV);
                    }
                }
                collide(f, p);
            }
        }

        // нормали в вершинах — среднее по соседним клеткам
        Vec3d[] normal = new Vec3d[CW * CH];
        for (int i = 0; i < normal.length; i++) normal[i] = Vec3d.ZERO;
        for (int r = 0; r < CH - 1; r++) {
            for (int c = 0; c < CW - 1; c++) {
                int i = r * CW + c;
                Vec3d n = CP[i + 1].subtract(CP[i]).crossProduct(CP[i + CW].subtract(CP[i]));
                normal[i] = normal[i].add(n);
                normal[i + 1] = normal[i + 1].add(n);
                normal[i + CW] = normal[i + CW].add(n);
                normal[i + CW + 1] = normal[i + CW + 1].add(n);
            }
        }
        Vec3d out = f.dir(0, 0, -1);
        for (int i = 0; i < normal.length; i++) {
            Vec3d n = normal[i].normalize();
            normal[i] = n.dotProduct(out) < 0 ? n.multiply(-1) : n;
        }

        int[] col = capeColors();
        boolean trim = Config.RCAPE.idx(3) == 1;
        float gloss = Config.RCAPE.idx(0) == 1 ? 0.35f : 0.8f;
        Vec3d cam = lit.mesh().cam();
        for (int r = 0; r < CH - 1; r++) {
            for (int c = 0; c < CW - 1; c++) {
                int i = r * CW + c;
                Vec3d center = CP[i].add(CP[i + 1]).add(CP[i + CW]).add(CP[i + CW + 1]).multiply(0.25);
                Vec3d cellNormal = normal[i].add(normal[i + 1]).add(normal[i + CW]).add(normal[i + CW + 1]);
                boolean outer = cellNormal.dotProduct(cam.subtract(center)) > 0;
                int base = outer ? col[0] : col[1];
                if (trim && (r >= CH - 2 || c == 0 || c == CW - 2)) base = col[2];
                // складки: вертикальные полосы тёмного и светлого
                float fold = 0.07f * (float) Math.sin((c + 0.5) / (CW - 1) * Math.PI * 4 + r * 0.12);
                int cell = fold > 0 ? bright(base, fold) : shade(base, -fold);
                lit.smooth(CP[i], CP[i + 1], CP[i + CW + 1], CP[i + CW],
                        normal[i], normal[i + 1], normal[i + CW + 1], normal[i + CW],
                        cell, cell, cell, cell, 1f, gloss);
            }
        }
        if (trim) {
            int gold = bright(col[2], 0.15f);
            Mesh mesh = lit.mesh();
            for (int c = 0; c < CW - 1; c++) {
                mesh.line(CP[(CH - 1) * CW + c], CP[(CH - 1) * CW + c + 1], 0.022, gold, gold);
            }
            for (int r = 0; r < CH - 1; r++) {
                mesh.line(CP[r * CW], CP[(r + 1) * CW], 0.02, gold, gold);
                mesh.line(CP[r * CW + CW - 1], CP[(r + 1) * CW + CW - 1], 0.02, gold, gold);
            }
        }
        // застёжки на плечах
        int clasp = bright(col[2], 0.1f);
        lit.sphere(pins[0].add(f.dir(0, 0.2, 0).multiply(0.02)), 0.045 * k, clasp, 1f);
        lit.sphere(pins[CW - 1].add(f.dir(0, 0.2, 0).multiply(0.02)), 0.045 * k, clasp, 1f);
    }

    private static void link(int a, int b, double rest) {
        Vec3d d = CP[b].subtract(CP[a]);
        double dist = d.length();
        if (dist < 1.0e-6) return;
        double diff = (dist - rest) / dist;
        boolean pa = a < CW, pb = b < CW;
        double wa = pa ? 0 : 1, wb = pb ? 0 : 1;
        if (wa + wb == 0) return;
        CP[a] = CP[a].add(d.multiply(diff * wa / (wa + wb)));
        CP[b] = CP[b].subtract(d.multiply(diff * wb / (wa + wb)));
    }

    /** Ткань не проходит сквозь тело и пол. */
    private static void collide(Frame f, ClientPlayerEntity p) {
        for (int i = CW; i < CW * CH; i++) {
            Vec3d loc = f.toLocal(CP[i]);
            boolean pushed = false;
            if (Math.abs(loc.x) < 0.33 && loc.y > 0.05 && loc.y < 1.55 && loc.z > -0.17 && loc.z < 0.3) {
                loc = new Vec3d(loc.x, loc.y, -0.17);
                pushed = true;
            }
            if (loc.y < 0.03) {
                loc = new Vec3d(loc.x, 0.03, loc.z);
                pushed = true;
            }
            if (pushed) CP[i] = f.pt(loc);
        }
    }

    // ------------------------------------------------------------------ крылья

    private static void feather(Lit lit, Vec3d root, Vec3d dir, Vec3d side, Vec3d bulge, double len, double width,
                                int rgbRoot, int rgbTip, double droop, float gloss) {
        int segs = 4;
        Vec3d[] spine = new Vec3d[segs + 1];
        double[] half = new double[segs + 1];
        for (int i = 0; i <= segs; i++) {
            double t = i / (double) segs;
            spine[i] = root.add(dir.multiply(len * t)).add(0, -droop * len * t * t, 0).add(bulge.multiply(Math.sin(Math.PI * t)));
            half[i] = width * Math.sin(Math.PI * (0.12 + 0.88 * t));
        }
        for (int i = 0; i < segs; i++) {
            Vec3d l0 = spine[i].add(side.multiply(half[i])), l1 = spine[i + 1].add(side.multiply(half[i + 1]));
            Vec3d r0 = spine[i].subtract(side.multiply(half[i])), r1 = spine[i + 1].subtract(side.multiply(half[i + 1]));
            int c = Colors.mix(rgbRoot, rgbTip, (i + 0.5f) / segs);
            lit.quad(l0, l1, spine[i + 1], spine[i], c, 1f, gloss);
            lit.quad(spine[i], spine[i + 1], r1, r0, shade(c, 0.07f), 1f, gloss);
        }
    }

    private static void wings(Lit lit, ClientPlayerEntity p, Frame f, double time) {
        int kind = Config.RWINGS.idx(0);
        double size = Config.RWINGS.get(1), flapMul = Config.RWINGS.get(2);
        boolean air = !p.isOnGround() && !p.isTouchingWater();
        double flap = (air ? Math.sin(time * 9 * Math.max(0.3, flapMul)) * 0.9 : Math.sin(time * 1.6) * 0.12) * (flapMul > 0 ? 1 : 0);
        double base = Math.toRadians(34 + 10 * flap * (air ? 1.4 : 1)) + 0.04;
        double top = p.isSneaking() ? 1.12 : 1.36;
        float saved = lit.emissive;
        if (kind == 2 || kind == 3) lit.emissive = 0.45f;
        Vec3d bulge = f.dir(0, 0, -1).multiply(0.014 * size);
        for (int s = -1; s <= 1; s += 2) {
            Vec3d anchor = new Vec3d(s * 0.12, top, -0.17);
            double phi = base;
            Vec3d arm = new Vec3d(s * Math.sin(phi), Math.cos(phi), -0.28).normalize();
            Vec3d wrist = anchor.add(arm.multiply(0.62 * size));
            double phi2 = phi + 0.55 - 0.5 * flap;
            Vec3d fore = new Vec3d(s * Math.sin(phi2), Math.cos(phi2), -0.22).normalize();

            if (kind == 1) {
                demonWing(lit, f, s, anchor, wrist, phi2, size, time, air ? flap : 0);
                continue;
            }
            int[] palette = kind == 0 ? new int[]{0xE4E9F8, 0xFFFFFF, 0xC4D6FF}
                    : kind == 2 ? new int[]{0xFF4A12, 0xFFD34D, 0xFF8A1E}
                    : new int[]{Colors.theme(0), Colors.theme(0.4f), Colors.theme(0.2f)};
            float gloss = kind == 3 ? 1f : 0.35f;

            // второстепенные перья вдоль плеча
            for (int i = 0; i < 7; i++) {
                double u = (i + 0.5) / 7;
                double ang = phi + Math.PI / 2 + Math.toRadians(40 - 45 * u);
                Vec3d d = new Vec3d(s * Math.sin(ang), Math.cos(ang), -0.06).normalize();
                Vec3d root = anchor.add(arm.multiply(0.62 * size * u)).add(0, 0, -0.004 * i - 0.01);
                featherWorld(lit, f, root, d, (0.50 + 0.28 * u) * size, 0.075 * size, palette[0], palette[2], 0.35, gloss, bulge);
            }
            // маховые перья вдоль предплечья
            for (int i = 0; i < 8; i++) {
                double u = (i + 0.4) / 8;
                double ang = phi2 + Math.PI / 2 + Math.toRadians(14 - 24 * u);
                Vec3d d = new Vec3d(s * Math.sin(ang), Math.cos(ang), -0.05).normalize();
                Vec3d root = wrist.add(fore.multiply(0.70 * size * u)).add(0, 0, -0.004 * i - 0.01);
                featherWorld(lit, f, root, d, (0.92 - 0.45 * u) * size, 0.065 * size, palette[0], palette[1], 0.18, gloss, bulge);
            }
            // кроющие перья сверху, короткие
            for (int i = 0; i < 6; i++) {
                double u = (i + 0.5) / 6;
                double ang = phi + Math.PI / 2 + Math.toRadians(30 - 35 * u);
                Vec3d d = new Vec3d(s * Math.sin(ang), Math.cos(ang), -0.05).normalize();
                Vec3d root = anchor.add(arm.multiply(0.62 * size * u)).add(0, 0, -0.03);
                featherWorld(lit, f, root, d, 0.26 * size, 0.05 * size, palette[1], palette[0], 0.2, gloss, bulge);
            }
            for (int i = 0; i < 5; i++) {
                double u = (i + 0.5) / 5;
                double ang = phi2 + Math.PI / 2 + Math.toRadians(8 - 14 * u);
                Vec3d d = new Vec3d(s * Math.sin(ang), Math.cos(ang), -0.05).normalize();
                Vec3d root = wrist.add(fore.multiply(0.70 * size * u)).add(0, 0, -0.03);
                featherWorld(lit, f, root, d, 0.30 * size, 0.045 * size, palette[1], palette[0], 0.15, gloss, bulge);
            }
            lit.sphere(f.pt(wrist), 0.03 * f.k() * size, bright(palette[2], 0.2f), 0.8f);
        }
        lit.emissive = saved;
    }

    private static void featherWorld(Lit lit, Frame f, Vec3d rootLocal, Vec3d dirLocal, double len, double width,
                                     int rgbRoot, int rgbTip, double droop, float gloss, Vec3d bulge) {
        Vec3d dir = f.dir(dirLocal);
        // ширина пера лежит в плоскости крыла: перпендикулярно и перу, и оси «вперёд»
        Vec3d side = dir.crossProduct(f.dir(0, 0, 1)).normalize();
        feather(lit, f.pt(rootLocal), dir, side, bulge, len * f.k(), width * f.k(), rgbRoot, rgbTip, droop, gloss);
    }

    /** Кожистое крыло: кости и перепонка с зубчатым краем. */
    private static void demonWing(Lit lit, Frame f, int s, Vec3d anchor, Vec3d wrist, double phi2, double size,
                                  double time, double flap) {
        int fingers = 4;
        Vec3d[] tips = new Vec3d[fingers];
        for (int i = 0; i < fingers; i++) {
            double ang = phi2 + Math.toRadians(-8 + i * 26) + flap * 0.15;
            double len = (0.95 - i * 0.12) * size;
            Vec3d d = new Vec3d(s * Math.sin(ang), Math.cos(ang), -0.2 - 0.05 * i).normalize();
            tips[i] = wrist.add(d.multiply(len));
        }
        int membrane = 0x5A0F22, bone = 0x241418;
        Vec3d A = f.pt(anchor), W = f.pt(wrist);
        Vec3d back = f.dir(0, 0, -1).multiply(0.01);
        for (int i = 0; i < fingers - 1; i++) {
            Vec3d t0 = f.pt(tips[i]), t1 = f.pt(tips[i + 1]);
            Vec3d mid = t0.add(t1).multiply(0.5).add(A.subtract(t0.add(t1).multiply(0.5)).multiply(0.22));
            lit.tri(A, t0, mid, Colors.mix(membrane, 0xA0203A, 0.3f), 1f, 0.2f);
            lit.tri(A, mid, t1, membrane, 1f, 0.2f);
            lit.tri(W, t0, mid, Colors.mix(membrane, 0xA0203A, 0.5f), 1f, 0.2f);
            lit.tri(W, mid, t1, Colors.mix(membrane, 0xA0203A, 0.2f), 1f, 0.2f);
        }
        // кости
        List<Vec3d> main = new ArrayList<>();
        main.add(A.add(back));
        main.add(W.add(back));
        lit.tube(main, new double[]{0.034 * f.k(), 0.026 * f.k()}, new int[]{bone, bone}, 6, 0.4f);
        for (int i = 0; i < fingers; i++) {
            List<Vec3d> finger = new ArrayList<>();
            finger.add(W.add(back));
            finger.add(W.add(f.pt(tips[i]).subtract(W).multiply(0.5)).add(back));
            finger.add(f.pt(tips[i]).add(back));
            lit.tube(finger, new double[]{0.022 * f.k(), 0.016 * f.k(), 0.006 * f.k()}, new int[]{bone, bone, 0x6A5A5A}, 5, 0.4f);
        }
    }

    // ------------------------------------------------------------------ хвост

    private static void tail(Lit lit, ClientPlayerEntity p, Frame f, double dt, double time) {
        double size = Config.RTAIL.get(1), k = f.k();
        boolean cat = Config.RTAIL.idx(0) == 2;
        double rest = 0.085 * size * (cat ? 1.1 : 1.0);
        Vec3d root = f.pt(0, p.isSneaking() ? 0.72 : 0.80, -0.14);

        if (!tailReady || TP[0] == null || TP[0].squaredDistanceTo(root) > 16) {
            for (int i = 0; i < TN; i++) {
                Vec3d at = f.pt(0, 0.8 + 0.1 * i, -0.15 - 0.07 * i);
                TP[i] = at;
                TQ[i] = at;
            }
            tailReady = true;
        }
        int steps = Math.max(1, (int) Math.ceil(dt / (1.0 / 90)));
        double h = dt / steps;
        for (int s = 0; s < steps; s++) {
            for (int i = 1; i < TN; i++) {
                double t = i / (double) (TN - 1);
                Vec3d pos = TP[i], vel = pos.subtract(TQ[i]).multiply(Math.pow(0.97, h * 90));
                // форма хвоста: назад и вверх, с лёгким покачиванием
                Vec3d wanted = f.pt(Math.sin(time * 1.8 - t * 3) * 0.10 * t * size,
                        0.80 + (cat ? 0.75 : 0.30) * Math.sin(Math.PI * t * 0.85) * size + 0.02,
                        -0.15 - 0.80 * t * size * (cat ? 0.5 : 1));
                Vec3d pull = wanted.subtract(pos).multiply(0.12 * (1 - 0.5 * t));
                TQ[i] = pos;
                TP[i] = pos.add(vel).add(pull).add(0, -3.0 * h * h, 0);
            }
            for (int iter = 0; iter < 4; iter++) {
                TP[0] = root;
                TQ[0] = root;
                for (int i = 0; i < TN - 1; i++) {
                    Vec3d d = TP[i + 1].subtract(TP[i]);
                    double dist = d.length();
                    if (dist < 1.0e-6) continue;
                    double diff = (dist - rest * k) / dist;
                    double wa = i == 0 ? 0 : 1, wb = 1;
                    TP[i] = TP[i].add(d.multiply(diff * wa / (wa + wb)));
                    TP[i + 1] = TP[i + 1].subtract(d.multiply(diff * wb / (wa + wb)));
                }
                for (int i = 1; i < TN; i++) {
                    Vec3d loc = f.toLocal(TP[i]);
                    if (Math.abs(loc.x) < 0.30 && loc.y > 0.05 && loc.y < 1.55 && loc.z > -0.17 && loc.z < 0.3) {
                        TP[i] = f.pt(loc.x, loc.y, -0.17);
                    }
                }
            }
        }

        List<Vec3d> pts = new ArrayList<>();
        double[] radius = new double[TN];
        int[] rgb = new int[TN];
        int kind = Config.RTAIL.idx(0);
        for (int i = 0; i < TN; i++) {
            double t = i / (double) (TN - 1);
            pts.add(TP[i]);
            double fluff = kind == 2 ? 0.45 : 1.0;
            radius[i] = k * size * fluff * (0.04 + 0.085 * Math.sin(Math.PI * (0.18 + 0.66 * t)));
            int base;
            switch (kind) {
                case 0 -> base = t > 0.72 ? Colors.mix(0xE2641B, 0xFFF3E0, Math.min(1f, (float) ((t - 0.72) * 6))) : 0xE2641B;
                case 1 -> base = t > 0.75 ? Colors.mix(0x8B8F98, 0xD9DCE3, Math.min(1f, (float) ((t - 0.75) * 5))) : Colors.mix(0x6E727C, 0x8B8F98, (float) t);
                case 2 -> base = i % 3 == 2 ? 0x25252C : 0x4A4A56;
                default -> base = Colors.theme((float) t * 0.5f);
            }
            float jitter = 0.05f * (float) Math.sin(i * 7.3);
            rgb[i] = jitter > 0 ? bright(base, jitter) : shade(base, -jitter);
        }
        lit.tube(pts, radius, rgb, 8, 0.15f);
    }

    // ------------------------------------------------------------------ голова

    private static void ears(Lit lit, Vec3d neck, float yaw, float pitch, double k, double time) {
        double size = Config.REARS.get(1);
        int kind = Config.REARS.idx(0);
        int outer = switch (kind) {
            case 0 -> 0x2E2E36;
            case 1 -> 0xE2641B;
            case 2 -> 0x8B8F98;
            default -> Colors.theme(0.2f);
        };
        int inner = kind == 1 ? 0xFFE3C4 : 0xE89AB0;
        for (int side = -1; side <= 1; side += 2) {
            double twitch = side > 0 ? Math.pow(Math.max(0, Math.sin(time * 1.3)), 24) * 0.25 : 0;
            double x = side * 0.15;
            Vec3d b0 = onHead(neck, x - 0.085 * size, 0.49, -0.03 * size, yaw, pitch, k);
            Vec3d b1 = onHead(neck, x + 0.085 * size, 0.49, -0.03 * size, yaw, pitch, k);
            Vec3d b2 = onHead(neck, x + 0.085 * size, 0.49, 0.08 * size, yaw, pitch, k);
            Vec3d b3 = onHead(neck, x - 0.085 * size, 0.49, 0.08 * size, yaw, pitch, k);
            Vec3d tip = onHead(neck, x + side * (0.03 + twitch) * size, 0.49 + 0.20 * size, 0.02 * size, yaw, pitch, k);
            lit.tri(b0, b1, tip, outer, 1f, 0.15f);
            lit.tri(b1, b2, tip, shade(outer, 0.08f), 1f, 0.15f);
            lit.tri(b2, b3, tip, outer, 1f, 0.15f);
            lit.tri(b3, b0, tip, shade(outer, 0.12f), 1f, 0.15f);
            // внутренняя часть спереди
            Vec3d i0 = onHead(neck, x - 0.055 * size, 0.50, 0.085 * size, yaw, pitch, k);
            Vec3d i1 = onHead(neck, x + 0.055 * size, 0.50, 0.085 * size, yaw, pitch, k);
            Vec3d itip = onHead(neck, x + side * (0.03 + twitch) * size, 0.49 + 0.15 * size, 0.07 * size, yaw, pitch, k);
            lit.tri(i0, i1, itip, inner, 1f, 0.1f);
        }
    }

    private static void horns(Lit lit, Vec3d neck, float yaw, float pitch, double k) {
        double size = Config.RHORNS.get(1);
        int[] bone = switch (Config.RHORNS.idx(0)) {
            case 0 -> new int[]{0x6B5543, 0xE9DFC9};
            case 1 -> new int[]{0x101018, 0x3A3250};
            case 2 -> new int[]{0xA87A1C, 0xFFE27A};
            default -> new int[]{Colors.theme(0), Colors.theme(0.4f)};
        };
        for (int side = -1; side <= 1; side += 2) {
            List<Vec3d> pts = new ArrayList<>();
            int n = 8;
            double[] radius = new double[n];
            int[] rgb = new int[n];
            for (int i = 0; i < n; i++) {
                double t = i / (double) (n - 1);
                pts.add(onHead(neck, side * (0.13 + 0.17 * t - 0.04 * t * t) * size + side * 0.02 * (1 - size) ,
                        0.49 + 0.30 * Math.pow(t, 0.9) * size, 0.05 - 0.14 * t * t * size, yaw, pitch, k));
                radius[i] = k * size * (0.048 * (1 - t) + 0.006);
                float ridge = (i % 2 == 0) ? 0f : 0.07f;
                rgb[i] = shade(Colors.mix(bone[0], bone[1], (float) t), ridge);
            }
            lit.tube(pts, radius, rgb, 7, 0.55f);
        }
    }

    private static void crown(Lit lit, Vec3d neck, float yaw, float pitch, double k) {
        int metal = switch (Config.CROWN.idx(0)) {
            case 0 -> 0xE8B93A;
            case 1 -> 0xCBD2DC;
            default -> Colors.theme(0.1f);
        };
        int segs = 16;
        double r = 0.275;
        for (int i = 0; i < segs; i++) {
            double a0 = TAU * i / segs, a1 = TAU * (i + 1) / segs;
            Vec3d b0 = onHead(neck, Math.cos(a0) * r, 0.47, Math.sin(a0) * r, yaw, pitch, k);
            Vec3d b1 = onHead(neck, Math.cos(a1) * r, 0.47, Math.sin(a1) * r, yaw, pitch, k);
            Vec3d t1 = onHead(neck, Math.cos(a1) * r, 0.545, Math.sin(a1) * r, yaw, pitch, k);
            Vec3d t0 = onHead(neck, Math.cos(a0) * r, 0.545, Math.sin(a0) * r, yaw, pitch, k);
            lit.quad(b0, b1, t1, t0, metal, 1f, 1f);
            if (i % 2 == 0) {
                double am = a1;
                double height = i % 4 == 0 ? 0.15 : 0.10;
                Vec3d peak = onHead(neck, Math.cos(am) * r, 0.545 + height, Math.sin(am) * r, yaw, pitch, k);
                Vec3d s0 = onHead(neck, Math.cos(a0) * r, 0.545, Math.sin(a0) * r, yaw, pitch, k);
                Vec3d s1 = onHead(neck, Math.cos(a1 + (a1 - a0)) * r, 0.545, Math.sin(a1 + (a1 - a0)) * r, yaw, pitch, k);
                lit.tri(s0, s1, peak, bright(metal, 0.1f), 1f, 1f);
                if (i % 4 == 0) lit.sphere(peak.add(0, 0.01 * k, 0), 0.016 * k, i == 0 ? 0xE0203A : 0x3AA8FF, 1f);
            }
        }
    }

    private static void halo(Lit lit, Vec3d feet, ClientPlayerEntity p, double k, double time) {
        double lift = Config.HALO3D.get(0);
        Vec3d c = feet.add(0, p.getHeight() * k + lift + Math.sin(time * 2) * 0.025, 0);
        int n = 28;
        List<Vec3d> ring = new ArrayList<>();
        double[] radius = new double[n + 1];
        int[] rgb = new int[n + 1];
        for (int i = 0; i <= n; i++) {
            double a = TAU * i / n;
            ring.add(c.add(Math.cos(a) * 0.3 * k, 0, Math.sin(a) * 0.3 * k));
            radius[i] = 0.022 * k;
            rgb[i] = 0xFFD76A;
        }
        float saved = lit.emissive;
        lit.emissive = 0.85f;
        lit.tube(ring, radius, rgb, 6, 0.6f);
        lit.emissive = saved;
    }
}
