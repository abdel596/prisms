package com.abdel.prism.render;

import com.abdel.prism.config.Config;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

/** Меняет только то, как модель нарисована. Хитбокс и позиция не трогаются. */
public final class ModelFx {
    private static float time() { return System.currentTimeMillis() % 1_000_000L / 1000f; }

    /** Во сколько раз выше стала модель, чтобы косметика сидела на месте. */
    public static float heightScale() {
        if (!Config.MODEL.enabled) return 1f;
        float s = Config.MODEL.get(1);
        return switch (Config.MODEL.idx(0)) {
            case 0 -> 1f - 0.4f * Math.min(1.5f, s);
            case 1 -> 1f + 0.5f * s;
            default -> 1f;
        };
    }

    public static void player(MatrixStack matrices) {
        float s = Config.MODEL.get(1);
        switch (Config.MODEL.idx(0)) {
            case 0, 1 -> {
                float k = heightScale();
                matrices.scale(k, k, k);
            }
            case 2 -> matrices.scale(1 + 0.6f * s, 1, 1 + 0.6f * s);
            case 3 -> matrices.scale(1 - 0.3f * Math.min(2f, s), 1, 1 - 0.3f * Math.min(2f, s));
            case 4 -> matrices.scale(1, 1, 0.1f);
            case 5 -> flip(matrices, 1.8f);
            case 6 -> matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(time() * 360 * s % 360));
            default -> jelly(matrices, s);
        }
    }

    public static void mob(MatrixStack matrices, float height) {
        switch (Config.MOBS.idx(0)) {
            case 0 -> flip(matrices, height);
            case 1 -> matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(time() * 360 % 360));
            case 2 -> jelly(matrices, 1f);
            default -> matrices.scale(1.2f, 0.25f, 1.2f);
        }
    }

    private static void flip(MatrixStack matrices, float height) {
        matrices.translate(0, height, 0);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180));
    }

    private static void jelly(MatrixStack matrices, float power) {
        float wave = (float) Math.sin(time() * 7) * 0.18f * power;
        matrices.scale(1 - wave * 0.6f, 1 + wave, 1 - wave * 0.6f);
    }
}
