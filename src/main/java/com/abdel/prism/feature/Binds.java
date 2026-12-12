package com.abdel.prism.feature;

import com.abdel.prism.config.Config;
import com.abdel.prism.hud.Notify;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;

import java.util.HashSet;
import java.util.Set;

/** Клавиши модулей, назначенные в меню. */
public final class Binds {
    private static final Set<Config.Module> HELD = new HashSet<>();

    public static void tick(MinecraftClient client) {
        long window = client.getWindow().getHandle();
        for (Config.Module m : Config.MODULES) {
            if (m.key <= 0) continue;
            boolean down = InputUtil.isKeyPressed(window, m.key);
            if (down && HELD.add(m) && client.currentScreen == null) {
                m.enabled = !m.enabled;
                Notify.push(m.name + (m.enabled ? " включён" : " выключен"));
                Config.save();
            }
            if (!down) HELD.remove(m);
        }
    }
}
