package com.abdel.prism.render;

import com.abdel.prism.config.Config;
import com.abdel.prism.feature.TargetTracker;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** Подсветка настоящих хитбоксов. С тестом глубины, через стены не видно. */
public final class Hitboxes {
    private static final int[][] FACES = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
    private static final int[][] EDGES = {{0,1},{2,3},{4,5},{6,7},{0,2},{1,3},{4,6},{5,7},{0,4},{1,5},{2,6},{3,7}};

    public static void render(Mesh mesh, MinecraftClient client, float delta) {
        if (!Config.HITBOX.enabled || client.world == null || client.player == null) return;
        if (Config.HITBOX.idx(0) == 0) {
            LivingEntity target = TargetTracker.target();
            if (target != null) box(mesh, target, delta);
            return;
        }
        double range = Config.HITBOX.get(3);
        for (Entity entity : client.world.getEntities()) {
            if (entity == client.player || !(entity instanceof LivingEntity) || entity.isInvisible()) continue;
            if (entity.squaredDistanceTo(client.player) <= range * range) box(mesh, entity, delta);
        }
    }

    private static void box(Mesh mesh, Entity entity, float delta) {
        Box b = entity.getBoundingBox().offset(entity.getLerpedPos(delta).subtract(entity.getPos()));
        Vec3d[] v = new Vec3d[8];
        for (int i = 0; i < 8; i++) {
            v[i] = new Vec3d((i & 1) == 0 ? b.minX : b.maxX, (i & 2) == 0 ? b.minY : b.maxY, (i & 4) == 0 ? b.minZ : b.maxZ);
        }
        int fill = Colors.alpha(Colors.theme(0), Config.HITBOX.get(2));
        for (int[] f : FACES) mesh.quad(v[f[0]], v[f[1]], v[f[2]], v[f[3]], fill, fill, fill, fill);
        double width = 0.016 * Config.HITBOX.get(1);
        for (int[] e : EDGES) {
            mesh.line(v[e[0]], v[e[1]], width,
                    Colors.alpha(Colors.theme(e[0] / 8f), 1f), Colors.alpha(Colors.theme(e[1] / 8f), 1f));
        }
    }
}
