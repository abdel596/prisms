package com.abdel.prism.render;

import com.abdel.prism.config.Config;
import com.abdel.prism.feature.TargetTracker;
import com.abdel.prism.feature.TpsMeter;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public final class WorldFx {
    private static final Random RANDOM = new Random();
    private static final List<Particle> AMBIENT = new ArrayList<>();
    private static final List<Particle> BURSTS = new ArrayList<>();
    private static final List<Circle> CIRCLES = new ArrayList<>();
    private static final Deque<Vec3d> TRAIL = new ArrayDeque<>();
    private static boolean wasOnGround = true;
    private static int ambientType = -1;
    private static long lastFrame = System.nanoTime();
    private static double clock;
    private static Object lastWorld;

    private static final class Particle {
        Vec3d pos, prev, velocity;
        int age, life;
        float seed;
        Particle(Vec3d pos, Vec3d velocity, int life) {
            this.pos = this.prev = pos; this.velocity = velocity; this.life = life; this.seed = RANDOM.nextFloat();
        }
        Vec3d lerp(float d) { return prev.lerp(pos, d); }
        float fade() { return (float) Math.sin(Math.PI * Math.min(1f, age / (float) life)); }
    }

    private static final class Circle {
        final Vec3d pos;
        int age;
        Circle(Vec3d pos) { this.pos = pos; }
    }

    public static void hitBurst(LivingEntity target) {
        if (!Config.HIT.enabled) return;
        Vec3d from = target.getPos().add(0, target.getHeight() * 0.6, 0);
        for (int i = 0; i < Config.HIT.idx(0); i++) {
            Vec3d v = new Vec3d(RANDOM.nextGaussian(), RANDOM.nextGaussian() + 0.6, RANDOM.nextGaussian()).multiply(0.09);
            BURSTS.add(new Particle(from, v, 18 + RANDOM.nextInt(14)));
        }
        while (BURSTS.size() > 400) BURSTS.remove(0);
    }

    public static void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (client.world != lastWorld) {
            lastWorld = client.world;
            AMBIENT.clear(); BURSTS.clear(); CIRCLES.clear(); TRAIL.clear();
        }
        if (player == null || client.world == null || client.isPaused()) return;

        tickAmbient(player);

        for (Iterator<Particle> it = BURSTS.iterator(); it.hasNext(); ) {
            Particle p = it.next();
            p.prev = p.pos;
            p.pos = p.pos.add(p.velocity);
            p.velocity = p.velocity.multiply(0.88).add(0, -0.006, 0);
            if (++p.age >= p.life) it.remove();
        }
        CIRCLES.removeIf(c -> ++c.age > 20);

        boolean onGround = player.isOnGround();
        if (Config.JUMP.enabled && wasOnGround && !onGround && player.getVelocity().y > 0.1) {
            CIRCLES.add(new Circle(new Vec3d(player.getX(), player.prevY + 0.02, player.getZ())));
        }
        wasOnGround = onGround;

        if (Config.TRAIL.enabled && player.squaredDistanceTo(player.prevX, player.prevY, player.prevZ) > 0.001) {
            TRAIL.addFirst(player.getPos());
        } else {
            TRAIL.pollLast();
        }
        while (TRAIL.size() > Config.TRAIL.idx(0)) TRAIL.pollLast();
    }

    private static void tickAmbient(ClientPlayerEntity player) {
        if (!Config.AMBIENCE.enabled) { AMBIENT.clear(); return; }
        int type = Config.AMBIENCE.idx(0);
        if (type != ambientType) { AMBIENT.clear(); ambientType = type; }
        int wanted = (int) (Config.AMBIENCE.idx(1) * Quality.factor());
        double radius = Config.AMBIENCE.get(2);

        // постепенно добираем, чтобы частицы не появлялись все разом
        for (int i = 0; i < 8 && AMBIENT.size() < wanted; i++) {
            Vec3d at = player.getPos().add((RANDOM.nextDouble() * 2 - 1) * radius,
                    RANDOM.nextDouble() * 10 - 2, (RANDOM.nextDouble() * 2 - 1) * radius);
            Vec3d velocity = switch (type) {
                case 1 -> new Vec3d(0, -0.05 - RANDOM.nextDouble() * 0.03, 0);
                case 2 -> new Vec3d(0.025, -0.03, 0.01);
                case 3 -> new Vec3d(0, 0.025 + RANDOM.nextDouble() * 0.03, 0);
                case 4 -> Vec3d.ZERO;
                case 5 -> new Vec3d(0, 0.035, 0);
                case 6 -> new Vec3d(0, -0.18 - RANDOM.nextDouble() * 0.1, 0);
                case 7 -> new Vec3d(0.02, -0.04, -0.015);
                case 8 -> new Vec3d(0, 0.02, 0);
                default -> new Vec3d(RANDOM.nextGaussian(), RANDOM.nextGaussian() * 0.5, RANDOM.nextGaussian()).multiply(0.012);
            };
            if (type == 4) at = at.add(0, 8, 0);
            AMBIENT.add(new Particle(at, velocity, 80 + RANDOM.nextInt(120)));
        }

        for (Iterator<Particle> it = AMBIENT.iterator(); it.hasNext(); ) {
            Particle p = it.next();
            p.prev = p.pos;
            double sway = Math.sin(p.age * 0.08 + p.seed * 20) * (type == 4 ? 0 : 0.012);
            p.pos = p.pos.add(p.velocity).add(sway, 0, Math.cos(p.age * 0.06 + p.seed * 9) * (type == 4 ? 0 : 0.012));
            boolean far = p.pos.squaredDistanceTo(player.getPos()) > radius * radius * 3;
            if (++p.age >= p.life || far) it.remove();
        }
        while (AMBIENT.size() > wanted) AMBIENT.remove(AMBIENT.size() - 1);
    }

    public static void render(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || context.matrixStack() == null) return;

        float delta = context.tickCounter().getTickDelta(false);
        long now = System.nanoTime();
        double speed = Config.TPS_SYNC.enabled ? TpsMeter.tps() / 20.0 : 1.0;
        clock += Math.min(0.1, (now - lastFrame) / 1.0e9) * speed;
        lastFrame = now;

        // небо идёт отдельными проходами до остальных эффектов
        Sky.render(context.matrixStack().peek().getPositionMatrix(), context.camera(), clock);
        // мокрый пол: сначала тёмная плёнка отдельным проходом
        if (WetFloor.active()) {
            Mesh wet = new Mesh(context.matrixStack().peek().getPositionMatrix(), context.camera());
            WetFloor.dark(wet, client);
            wet.draw(false);
        }
        Mesh mesh = new Mesh(context.matrixStack().peek().getPositionMatrix(), context.camera());
        if (WetFloor.active()) WetFloor.shine(mesh, client, clock);
        boolean firstPerson = client.options.getPerspective().isFirstPerson();

        LivingEntity target = TargetTracker.target();
        if (Config.ESP.enabled && target != null) {
            TargetEsp.draw(mesh, target, delta, clock, TargetTracker.fade(delta));
        }
        ambient(mesh, delta);
        bursts(mesh, delta);
        circles(mesh, delta);
        if (Config.BLOCK.enabled) block(mesh, client);
        if (Config.TRAIL.enabled) trail(mesh, player, delta);

        if (!firstPerson && !player.isInvisible()) {
            Vec3d feet = player.getLerpedPos(delta);
            if (Config.HAT.enabled) hat(mesh, feet.add(0, player.getHeight() * ModelFx.heightScale() + 0.12, 0));
            if (Config.HALO.enabled) {
                Vec3d c = feet.add(0, player.getHeight() * ModelFx.heightScale() + 0.35 + Math.sin(clock * 2) * 0.03, 0);
                mesh.ring(c, 0.36, 0.1, 40, 0.9f);
                mesh.ring(c, 0.46, 0.1, 40, 0.3f);
            }
        }
        RenderFx.render(mesh, client, delta, clock, firstPerson);
        Extras.render(mesh, client, delta, clock, firstPerson);
        Cosmetics.render(mesh, client, delta, clock, firstPerson);
        Hitboxes.render(mesh, client, delta);
        Overlays.render(mesh, client, delta);
        mesh.draw();

        // освещённые модели рисуются отдельным непрозрачным проходом уже после свечения
        if (RealCosmetics.any()) {
            Mesh solid = new Mesh(context.matrixStack().peek().getPositionMatrix(), context.camera());
            RealCosmetics.render(solid, client, delta, clock, firstPerson);
            solid.drawOpaque();
        }
    }

    private static void ambient(Mesh mesh, float delta) {
        if (!Config.AMBIENCE.enabled) return;
        double size = Config.AMBIENCE.get(3);
        for (Particle p : AMBIENT) {
            Vec3d at = p.lerp(delta);
            float a = p.fade();
            switch (ambientType) {
                case 1 -> mesh.glow(at, 0.06 * size, 0xEAF6FF, 0.9f * a);
                case 2 -> {
                    double spin = clock * 2 + p.seed * 10;
                    Vec3d u = mesh.billboard(at, 0.09 * size, spin);
                    Vec3d v = mesh.billboard(at, 0.045 * size, spin + 1.7);
                    Vec3d w = mesh.billboard(at, 0.09 * size, spin + Math.PI);
                    Vec3d x = mesh.billboard(at, 0.045 * size, spin - 1.4);
                    int pink = Colors.alpha(0xFF8FC0, 0.85f * a), white = Colors.alpha(0xFFE3EF, 0.85f * a);
                    mesh.quad(u, v, w, x, white, pink, pink, pink);
                }
                case 3 -> {
                    mesh.glow(at, 0.12 * size, 0xFF6A1A, 0.8f * a);
                    mesh.glow(at, 0.035 * size, 0xFFE08A, a);
                }
                case 4 -> {
                    float twinkle = 0.5f + 0.5f * (float) Math.sin(clock * 3 + p.seed * 30);
                    mesh.star(at, 0.08 * size, 0, Colors.theme(p.seed), a * twinkle);
                }
                case 5 -> {
                    double r = (0.05 + p.seed * 0.08) * size;
                    Vec3d prev = mesh.billboard(at, r, 0);
                    for (int i = 1; i <= 12; i++) {
                        Vec3d next = mesh.billboard(at, r, Math.PI * i / 6);
                        mesh.line(prev, next, r * 0.14, Colors.alpha(0x9FE8FF, 0.8f * a), Colors.alpha(0x9FE8FF, 0.8f * a));
                        prev = next;
                    }
                    mesh.glow(mesh.billboard(at, r * 0.5, 2.2), r * 0.35, 0xFFFFFF, a);
                }
                case 6 -> mesh.line(at, at.add(0, 0.6 * size, 0), 0.025 * size,
                        Colors.alpha(0xC8FFD0, a), Colors.alpha(0x00FF55, 0));
                case 7 -> {
                    double spin = clock * 1.5 + p.seed * 10;
                    int leaf = Colors.alpha(Colors.mix(0xFF7A18, 0xC9D12B, p.seed), 0.85f * a);
                    mesh.quad(mesh.billboard(at, 0.11 * size, spin), mesh.billboard(at, 0.05 * size, spin + 1.57),
                            mesh.billboard(at, 0.11 * size, spin + Math.PI), mesh.billboard(at, 0.05 * size, spin - 1.57),
                            leaf, leaf, leaf, leaf);
                }
                case 8 -> {
                    int heart = Colors.alpha(0xFF3D77, 0.85f * a);
                    Vec3d prev = heartPoint(mesh, at, 0.006 * size, 0);
                    for (int i = 1; i <= 16; i++) {
                        Vec3d next = heartPoint(mesh, at, 0.006 * size, Math.PI * 2 * i / 16);
                        mesh.tri(at, prev, next, heart, heart, heart);
                        prev = next;
                    }
                }
                default -> {
                    float blink = 0.55f + 0.45f * (float) Math.sin(clock * 4 + p.seed * 25);
                    int rgb = Colors.theme(p.seed);
                    mesh.glow(at, 0.2 * size, rgb, 0.5f * a * blink);
                    mesh.glow(at, 0.04 * size, 0xFFFFFF, a * blink);
                }
            }
        }
    }

    private static Vec3d heartPoint(Mesh mesh, Vec3d c, double scale, double t) {
        double x = 16 * Math.pow(Math.sin(t), 3);
        double y = 13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t);
        return mesh.billboard(c, Math.hypot(x, y) * scale, Math.atan2(y, x));
    }

    private static void bursts(Mesh mesh, float delta) {
        double size = Config.HIT.get(1);
        for (Particle p : BURSTS) {
            Vec3d at = p.lerp(delta);
            float a = 1f - p.age / (float) p.life;
            int rgb = Colors.theme(p.seed);
            mesh.glow(at, 0.13 * size, rgb, a);
            mesh.line(at, at.subtract(p.velocity.multiply(2.5)), 0.025 * size, Colors.alpha(rgb, a), Colors.alpha(rgb, 0));
        }
    }

    private static void circles(Mesh mesh, float delta) {
        for (Circle c : CIRCLES) {
            float k = Math.min(1f, (c.age + delta) / 20f);
            double radius = Config.JUMP.get(0) * (1 - Math.pow(1 - k, 3));
            mesh.ring(c.pos, radius, radius * 0.45, 48, 1f - k);
        }
    }

    private static void trail(Mesh mesh, ClientPlayerEntity player, float delta) {
        if (TRAIL.size() < 2) return;
        Vec3d prev = player.getLerpedPos(delta);
        int i = 0, n = TRAIL.size();
        Iterator<Vec3d> it = TRAIL.iterator();
        it.next(); // самая новая точка впереди интерполированной позиции
        while (it.hasNext()) {
            Vec3d next = it.next();
            int c1 = Colors.theme(i * 0.02f), c2 = Colors.theme((i + 1) * 0.02f);
            float a1 = 0.55f * (1f - i / (float) n), a2 = 0.55f * (1f - (i + 1) / (float) n);
            mesh.quad(prev.add(0, 0.1, 0), next.add(0, 0.1, 0), next.add(0, 0.9, 0), prev.add(0, 0.9, 0),
                    Colors.alpha(c1, a1 * 0.2f), Colors.alpha(c2, a2 * 0.2f), Colors.alpha(c2, a2), Colors.alpha(c1, a1));
            prev = next;
            i++;
        }
    }

    private static void hat(Mesh mesh, Vec3d base) {
        double r = Config.HAT.get(0);
        Vec3d tip = base.add(0, r * 0.55, 0);
        int segments = 48;
        for (int i = 0; i < segments; i++) {
            double a = Math.PI * 2 * i / segments, b = Math.PI * 2 * (i + 1) / segments;
            Vec3d p = base.add(Math.cos(a) * r, 0, Math.sin(a) * r);
            Vec3d q = base.add(Math.cos(b) * r, 0, Math.sin(b) * r);
            int c1 = Colors.theme(i / (float) segments), c2 = Colors.theme((i + 1) / (float) segments);
            mesh.tri(tip, p, q, Colors.alpha(c1, 0.75f), Colors.alpha(c1, 0.3f), Colors.alpha(c2, 0.3f));
            mesh.line(p, q, 0.018, Colors.alpha(c1, 1f), Colors.alpha(c2, 1f));
        }
    }

    private static void block(Mesh mesh, MinecraftClient client) {
        if (!(client.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = hit.getBlockPos();
        VoxelShape shape = client.world.getBlockState(pos).getOutlineShape(client.world, pos);
        if (shape.isEmpty()) return;
        Box b = shape.getBoundingBox().offset(pos).expand(0.003);
        Vec3d[] v = new Vec3d[8];
        for (int i = 0; i < 8; i++) {
            v[i] = new Vec3d((i & 1) == 0 ? b.minX : b.maxX, (i & 2) == 0 ? b.minY : b.maxY, (i & 4) == 0 ? b.minZ : b.maxZ);
        }
        int[][] faces = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
        int fill = Colors.alpha(Colors.theme(0), Config.BLOCK.get(1));
        for (int[] f : faces) mesh.quad(v[f[0]], v[f[1]], v[f[2]], v[f[3]], fill, fill, fill, fill);
        int[][] edges = {{0,1},{2,3},{4,5},{6,7},{0,2},{1,3},{4,6},{5,7},{0,4},{1,5},{2,6},{3,7}};
        double width = 0.012 * Config.BLOCK.get(0);
        for (int[] e : edges) {
            mesh.line(v[e[0]], v[e[1]], width,
                    Colors.alpha(Colors.theme(e[0] / 8f), 1f), Colors.alpha(Colors.theme(e[1] / 8f), 1f));
        }
    }
}
