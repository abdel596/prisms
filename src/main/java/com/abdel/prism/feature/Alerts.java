package com.abdel.prism.feature;

import com.abdel.prism.config.Config;
import com.abdel.prism.hud.Notify;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;

import java.util.HashSet;
import java.util.Set;

/** Короткие оповещения: эффект закончился, броня почти сломана. Только текст на экране. */
public final class Alerts {
    private static final Set<String> EFFECTS = new HashSet<>();
    private static final boolean[] WARNED = new boolean[4];
    private static Object world;

    public static void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) return;
        if (client.world != world) {
            world = client.world;
            EFFECTS.clear();
            java.util.Arrays.fill(WARNED, false);
            for (StatusEffectInstance e : player.getStatusEffects()) EFFECTS.add(e.getEffectType().value().getName().getString());
            return;
        }
        if (!Config.ALERTS.enabled) return;

        Set<String> now = new HashSet<>();
        for (StatusEffectInstance e : player.getStatusEffects()) now.add(e.getEffectType().value().getName().getString());
        for (String name : EFFECTS) if (!now.contains(name)) Notify.push("Закончилось: " + name);
        EFFECTS.clear();
        EFFECTS.addAll(now);

        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        float threshold = Config.ALERTS.get(0);
        for (int i = 0; i < slots.length; i++) {
            ItemStack stack = player.getEquippedStack(slots[i]);
            if (stack.isEmpty() || !stack.isDamageable()) { WARNED[i] = false; continue; }
            float left = 100f - stack.getDamage() * 100f / stack.getMaxDamage();
            if (left <= threshold && !WARNED[i]) {
                WARNED[i] = true;
                Notify.push(stack.getName().getString() + ": " + Math.round(left) + "%");
            } else if (left > threshold + 5) {
                WARNED[i] = false;
            }
        }
    }
}
