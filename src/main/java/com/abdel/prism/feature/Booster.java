package com.abdel.prism.feature;

import com.abdel.prism.config.Config;
import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;

/** Снижает настройки игры на время буста и возвращает их после выключения. */
public final class Booster {
    public static void tick(MinecraftClient client) {
        GameOptions o = client.options;
        if (Config.BOOST.enabled) {
            if (Config.boostBackup == null) {
                JsonObject b = new JsonObject();
                b.addProperty("view", o.getViewDistance().getValue());
                b.addProperty("clouds", o.getCloudRenderMode().getValue().name());
                b.addProperty("shadows", o.getEntityShadows().getValue());
                b.addProperty("blend", o.getBiomeBlendRadius().getValue());
                Config.boostBackup = b;
                Config.save();
            }
            // меню открыто: ждём, пока ползунок отпустят, чтобы не перезагружать чанки каждый тик
            if (client.currentScreen != null) return;
            int view = Config.BOOST.idx(0);
            if (o.getViewDistance().getValue() != view) o.getViewDistance().setValue(view);
            if (o.getCloudRenderMode().getValue() != CloudRenderMode.OFF) o.getCloudRenderMode().setValue(CloudRenderMode.OFF);
            if (o.getEntityShadows().getValue()) o.getEntityShadows().setValue(false);
            if (o.getBiomeBlendRadius().getValue() != 0) o.getBiomeBlendRadius().setValue(0);
        } else if (Config.boostBackup != null) {
            JsonObject b = Config.boostBackup;
            o.getViewDistance().setValue(b.get("view").getAsInt());
            o.getCloudRenderMode().setValue(CloudRenderMode.valueOf(b.get("clouds").getAsString()));
            o.getEntityShadows().setValue(b.get("shadows").getAsBoolean());
            o.getBiomeBlendRadius().setValue(b.get("blend").getAsInt());
            Config.boostBackup = null;
            Config.save();
        }
    }
}
