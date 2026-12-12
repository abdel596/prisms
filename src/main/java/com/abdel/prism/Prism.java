package com.abdel.prism;

import com.abdel.prism.config.Config;
import com.abdel.prism.feature.Alerts;
import com.abdel.prism.feature.Binds;
import com.abdel.prism.feature.Utilities;
import com.abdel.prism.render.Overlays;
import com.abdel.prism.feature.HitSounds;
import com.abdel.prism.feature.Zoom;
import com.abdel.prism.render.Extras;
import com.abdel.prism.render.Quality;
import com.abdel.prism.feature.Booster;
import com.abdel.prism.feature.TargetTracker;
import com.abdel.prism.gui.MenuScreen;
import com.abdel.prism.gui.PrismTitleScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import com.abdel.prism.hud.Hud;
import com.abdel.prism.render.WorldFx;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.ActionResult;
import org.lwjgl.glfw.GLFW;

public class Prism implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Config.load();
        KeyBinding menu = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Prism menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "Prism Visuals"));

        Zoom.key = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Prism zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, "Prism Visuals"));

        KeyBinding graffiti = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Prism graffiti", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "Prism Visuals"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menu.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new MenuScreen());
            }
            Booster.tick(client);
            TargetTracker.tick(client);
            WorldFx.tick(client);
            Extras.tick(client);
            Binds.tick(client);
            Utilities.tick(client);
            Alerts.tick(client);
            com.abdel.prism.render.WetFloor.tick(client);
            Overlays.tick(client);
            while (graffiti.wasPressed()) Overlays.spray(client);
            if (Config.TITLE.enabled && !PrismTitleScreen.skipped && client.currentScreen instanceof TitleScreen) {
                client.setScreen(new PrismTitleScreen());
            }
            Quality.tick(client);
        });

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient && entity instanceof LivingEntity living) {
                TargetTracker.attacked(living);
                WorldFx.hitBurst(living);
                HitSounds.play();
                Overlays.hit(living);
            }
            return ActionResult.PASS;
        });

        WorldRenderEvents.AFTER_TRANSLUCENT.register(WorldFx::render);
        WorldRenderEvents.AFTER_TRANSLUCENT.register(Overlays::text);
        HudRenderCallback.EVENT.register(Hud::render);
    }
}
