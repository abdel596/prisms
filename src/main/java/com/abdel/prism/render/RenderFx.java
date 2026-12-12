package com.abdel.prism.render;

import com.abdel.prism.config.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.ItemEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** Отдел «Рендер»: лучи над предметами и кольца на земле. Рисуется в общий светящийся проход. */
public final class RenderFx {
    public static void render(Mesh mesh, MinecraftClient client, float delta, double time, boolean firstPerson) {
        ClientPlayerEntity player = client.player;
        ClientWorld world = client.world;
        if (player == null || world == null) return;

        if (Config.ITEMBEAM.enabled) {
            double height = Config.ITEMBEAM.get(0), range = Config.ITEMBEAM.get(1);
            Box box = player.getBoundingBox().expand(range);
            for (ItemEntity item : world.getEntitiesByClass(ItemEntity.class, box, e -> true)) {
                Vec3d at = item.getLerpedPos(delta);
                int rgb = Colors.theme((item.getId() % 10) * 0.07f);
                double pulse = 0.75 + 0.25 * Math.sin(time * 3 + item.getId());
                mesh.line(at.add(0, 0.05, 0), at.add(0, height, 0), 0.05, Colors.alpha(rgb, (float) (0.8 * pulse)), Colors.alpha(rgb, 0f));
                mesh.glow(at.add(0, 0.2, 0), 0.3, rgb, (float) (0.4 * pulse));
                mesh.ring(at.add(0, 0.03, 0), 0.34, 0.07, 20, 0.5f);
            }
        }

        if (Config.FOOTRING.enabled && !player.isInvisible()) {
            double r = Config.FOOTRING.get(0);
            Vec3d feet = player.getLerpedPos(delta);
            mesh.ring(feet.add(0, 0.03, 0), r, 0.12, 48, 0.7f);
        }

        if (Config.PLAYERRING.enabled) {
            double range = Config.PLAYERRING.get(0);
            for (AbstractClientPlayerEntity other : world.getPlayers()) {
                if (other == player || other.isInvisible() || player.distanceTo(other) > range) continue;
                mesh.ring(other.getLerpedPos(delta).add(0, 0.03, 0), 0.6, 0.1, 28, 0.6f);
            }
        }
    }
}
