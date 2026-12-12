package com.abdel.prism.render;

import com.abdel.prism.config.Config;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * Мокрый пол: вокруг игрока поверхности темнеют и блестят, появляются лужи.
 * Высоты пола ищутся раз в несколько тиков, а рисуется всё за два прохода: затемнение и блики.
 */
public final class WetFloor {
    private static final int MAX = 16, SIZE = MAX * 2 + 1;
    private static final int[] TOP = new int[SIZE * SIZE];
    private static final int NONE = Integer.MIN_VALUE;
    private static int originX, originZ, radius;
    private static int ticks;
    private static boolean ready;

    public static boolean active() { return Config.WETFLOOR.enabled; }

    public static void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        ClientWorld world = client.world;
        if (!Config.WETFLOOR.enabled || player == null || world == null) { ready = false; return; }
        if (ticks++ % 4 != 0 && ready) return;

        radius = Math.round(Config.WETFLOOR.get(1));
        originX = player.getBlockX() - radius;
        originZ = player.getBlockZ() - radius;
        int py = player.getBlockY();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int span = radius * 2 + 1;
        for (int dx = 0; dx < span; dx++) {
            for (int dz = 0; dz < span; dz++) {
                int found = NONE;
                for (int dy = 1; dy >= -3; dy--) {
                    pos.set(originX + dx, py + dy, originZ + dz);
                    BlockState state = world.getBlockState(pos);
                    if (!state.isSideSolidFullSquare(world, pos, Direction.UP)) continue;
                    pos.set(originX + dx, py + dy + 1, originZ + dz);
                    if (world.getBlockState(pos).isAir()) found = py + dy + 1;
                    break;
                }
                TOP[dx * SIZE + dz] = found;
            }
        }
        ready = true;
    }

    private static double puddle(int x, int z) {
        double n = Math.sin(x * 0.37 + 1.3) * Math.sin(z * 0.41 + 0.7) + Math.sin((x + z) * 0.23) * 0.6;
        double k = (n - 0.25) / 0.5;
        return Math.max(0, Math.min(1, k));
    }

    /** Тёмная плёнка: пол выглядит влажным. Рисуется обычным смешиванием. */
    public static void dark(Mesh mesh, MinecraftClient client) {
        if (!ready || client.player == null) return;
        double strength = Config.WETFLOOR.get(0), puddles = Config.WETFLOOR.get(2);
        Vec3d at = client.player.getPos();
        int span = radius * 2 + 1;
        for (int dx = 0; dx < span; dx++) {
            for (int dz = 0; dz < span; dz++) {
                int y = TOP[dx * SIZE + dz];
                if (y == NONE) continue;
                int x = originX + dx, z = originZ + dz;
                double dist = Math.hypot(x + 0.5 - at.x, z + 0.5 - at.z) / radius;
                if (dist >= 1) continue;
                float fade = (float) (1 - dist * dist);
                float alpha = (float) ((0.12 + 0.22 * puddle(x, z) * puddles) * strength) * fade;
                int c = Colors.alpha(0x0A1224, alpha);
                Vec3d a = new Vec3d(x, y + 0.004, z), b = new Vec3d(x + 1, y + 0.004, z);
                Vec3d cc = new Vec3d(x + 1, y + 0.004, z + 1), d = new Vec3d(x, y + 0.004, z + 1);
                mesh.quad(a, b, cc, d, c, c, c, c);
            }
        }
    }

    /** Блики: отражение неба, сильнее под скользящим углом и в лужах. Рисуется светящимся проходом. */
    public static void shine(Mesh mesh, MinecraftClient client, double time) {
        if (!ready || client.player == null || client.world == null) return;
        double strength = Config.WETFLOOR.get(0), puddles = Config.WETFLOOR.get(2);
        Vec3d eye = client.gameRenderer.getCamera().getPos();
        boolean day = client.world.getTimeOfDay() % 24000L < 12500L;
        int rgb = switch (Config.WETFLOOR.idx(3)) {
            case 0 -> day ? 0xA8D0FF : 0x4A5CA8;
            case 1 -> Colors.theme(0);
            default -> 0xDDE6F0;
        };
        int span = radius * 2 + 1;
        for (int dx = 0; dx < span; dx++) {
            for (int dz = 0; dz < span; dz++) {
                int y = TOP[dx * SIZE + dz];
                if (y == NONE) continue;
                int x = originX + dx, z = originZ + dz;
                double horizontal = Math.hypot(x + 0.5 - eye.x, z + 0.5 - eye.z);
                double dist = Math.hypot(x + 0.5 - client.player.getX(), z + 0.5 - client.player.getZ()) / radius;
                if (dist >= 1) continue;
                // угол взгляда на пол: чем более скользящий, тем сильнее отражение
                double cos = Math.abs(eye.y - y) / Math.max(0.01, Math.sqrt(horizontal * horizontal + (eye.y - y) * (eye.y - y)));
                double fresnel = 0.2 + 0.8 * Math.pow(1 - Math.min(1, cos), 2);
                double puddle = puddle(x, z);
                double ripple = 0.65 + 0.35 * Math.sin(x * 1.7 + z * 1.3 + time * 1.5) * Math.sin(x * 0.9 - z * 1.1 + time * 0.8);
                float alpha = (float) ((0.03 + 0.20 * puddle * puddles) * fresnel * ripple * strength * (1 - dist * dist));
                if (alpha <= 0.004f) continue;
                int c = Colors.alpha(rgb, alpha);
                Vec3d a = new Vec3d(x, y + 0.006, z), b = new Vec3d(x + 1, y + 0.006, z);
                Vec3d cc = new Vec3d(x + 1, y + 0.006, z + 1), d = new Vec3d(x, y + 0.006, z + 1);
                mesh.quad(a, b, cc, d, c, c, c, c);
            }
        }
    }
}
