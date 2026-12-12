package com.abdel.prism.feature;

import com.abdel.prism.config.Config;
import com.abdel.prism.hud.Notify;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Мелкие удобства. Ничего не делает за игрока в бою. */
public final class Utilities {
    private static final int VISION_TICKS = 520;
    private static final Map<String, Integer> ITEMS = new HashMap<>();
    private static final Map<UUID, Integer> POPS = new HashMap<>();
    private static boolean sprinting, bright, itemsReady;
    private static Object world;

    public static int pop(UUID id) { return POPS.merge(id, 1, Integer::sum); }

    public static void tick(MinecraftClient client) {
        if (client.world != world) {
            world = client.world;
            POPS.clear();
            itemsReady = false;
        }
        ClientPlayerEntity player = client.player;
        if (player == null) return;

        if (Config.SPRINT.enabled) {
            client.options.sprintKey.setPressed(true);
            sprinting = true;
        } else if (sprinting) {
            client.options.sprintKey.setPressed(false);
            sprinting = false;
        }

        if (Config.RESPAWN.enabled && client.currentScreen instanceof DeathScreen) {
            player.requestRespawn();
            client.setScreen(null);
        }

        fullbright(player);
        pickups(client, player);
    }

    /** Ночное зрение только на клиенте. Настоящее зелье не перетираем и не снимаем. */
    private static void fullbright(ClientPlayerEntity player) {
        StatusEffectInstance current = player.getStatusEffect(StatusEffects.NIGHT_VISION);
        boolean ours = current == null || (bright && current.getDuration() <= VISION_TICKS && !current.shouldShowIcon());
        if (Config.FULLBRIGHT.enabled && ours) {
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, VISION_TICKS, 0, false, false, false));
            bright = true;
        } else if (!Config.FULLBRIGHT.enabled && bright) {
            if (current != null && ours) player.removeStatusEffect(StatusEffects.NIGHT_VISION);
            bright = false;
        }
    }

    private static void pickups(MinecraftClient client, ClientPlayerEntity player) {
        // при открытом контейнере предметы двигаются руками, это не подбор
        if (client.currentScreen != null) {
            itemsReady = false;
            return;
        }
        Map<String, Integer> now = new HashMap<>();
        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (!stack.isEmpty()) now.merge(stack.getItem().getName().getString(), stack.getCount(), Integer::sum);
        }
        if (Config.PICKUP.enabled && itemsReady) {
            now.forEach((name, count) -> {
                int gained = count - ITEMS.getOrDefault(name, 0);
                if (gained > 0) Notify.push("+" + gained + " " + name);
            });
        }
        ITEMS.clear();
        ITEMS.putAll(now);
        itemsReady = true;
    }
}
