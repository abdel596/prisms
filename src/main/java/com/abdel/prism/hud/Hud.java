package com.abdel.prism.hud;

import com.abdel.prism.config.Config;
import com.abdel.prism.feature.TargetTracker;
import com.abdel.prism.feature.TpsMeter;
import com.abdel.prism.render.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.MathHelper;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.List;

public final class Hud {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final Deque<Long> LEFT = new ArrayDeque<>(), RIGHT = new ArrayDeque<>();
    private static final long STARTED = System.currentTimeMillis();
    private static final int[] FPS = new int[60];
    private static int fpsIndex;
    private static long lastSample;
    private static boolean leftDown, rightDown;
    private static float shownHealth, shownSelf;
    private static final int[] PING = new int[50];
    private static int pingIndex;
    private static long lastPing, hitAt;
    private static int lastHits;
    private static final Map<String, Integer> EFFECT_MAX = new HashMap<>();

    /** Рисует элемент в точке (x, y). При preview показывает пример, даже если данных нет. */
    private interface Painter {
        void paint(DrawContext g, MinecraftClient mc, int x, int y, boolean preview);
    }

    /** Перетаскиваемый элемент. Позиция по умолчанию задана долями экрана. */
    public record Element(Config.Module module, int w, int h, float dx, float dy, Painter painter) {
        public int x(int screen) {
            float[] p = Config.POSITIONS.get(module.id);
            return Math.max(0, Math.min(screen - w, (int) ((p == null ? dx : p[0]) * screen)));
        }
        public int y(int screen) {
            float[] p = Config.POSITIONS.get(module.id);
            return Math.max(0, Math.min(screen - h, (int) ((p == null ? dy : p[1]) * screen)));
        }
        public void draw(DrawContext g, boolean preview) {
            MinecraftClient mc = MinecraftClient.getInstance();
            painter.paint(g, mc, x(g.getScaledWindowWidth()), y(g.getScaledWindowHeight()), preview);
        }
    }

    public static final List<Element> ELEMENTS = new ArrayList<>();

    static {
        ELEMENTS.add(new Element(Config.WATERMARK, 150, 18, 0.01f, 0.01f, Hud::watermark));
        ELEMENTS.add(new Element(Config.INFO, 170, 18, 0.01f, 0.09f, Hud::info));
        ELEMENTS.add(new Element(Config.CLOCK, 112, 32, 0.01f, 0.17f, Hud::clock));
        ELEMENTS.add(new Element(Config.SPEED, 80, 18, 0.01f, 0.29f, Hud::speed));
        ELEMENTS.add(new Element(Config.SESSION, 112, 32, 0.01f, 0.37f, Hud::session));
        ELEMENTS.add(new Element(Config.EFFECTS, 128, 44, 0.01f, 0.49f, Hud::effects));
        ELEMENTS.add(new Element(Config.KEYS, 64, 86, 0.01f, 0.68f, Hud::keys));
        ELEMENTS.add(new Element(Config.COMPASS, 160, 18, 0.34f, 0.02f, Hud::compass));
        ELEMENTS.add(new Element(Config.TARGET_HUD, 150, 46, 0.54f, 0.57f, Hud::target));
        ELEMENTS.add(new Element(Config.ARMOR, 96, 30, 0.70f, 0.89f, Hud::armor));
        ELEMENTS.add(new Element(Config.COUNTERS, 48, 20, 0.22f, 0.91f, Hud::counters));
        ELEMENTS.add(new Element(Config.INVENTORY, 170, 62, 0.64f, 0.62f, Hud::inventory));
        ELEMENTS.add(new Element(Config.GRAPH, 128, 40, 0.72f, 0.74f, Hud::graph));
        ELEMENTS.add(new Element(Config.COMBO, 70, 18, 0.44f, 0.40f, Hud::combo));
        ELEMENTS.add(new Element(Config.BIGCLOCK, 110, 36, 0.44f, 0.10f, Hud::bigClock));
        ELEMENTS.add(new Element(Config.CUSTOMTEXT, 100, 18, 0.44f, 0.20f, Hud::customText));
        ELEMENTS.add(new Element(Config.HITCOUNT, 80, 18, 0.80f, 0.35f, Hud::hitCount));
        ELEMENTS.add(new Element(Config.COOLDOWNS, 120, 20, 0.54f, 0.72f, Hud::cooldowns));
        ELEMENTS.add(new Element(Config.WORLDINFO, 110, 34, 0.80f, 0.45f, Hud::worldInfo));
        ELEMENTS.add(new Element(Config.STATUS, 118, 52, 0.01f, 0.80f, Hud::status));
        ELEMENTS.add(new Element(Config.HOLDITEM, 120, 26, 0.70f, 0.80f, Hud::holdItem));
        ELEMENTS.add(new Element(Config.NEARBY, 128, 74, 0.82f, 0.10f, Hud::nearby));
        ELEMENTS.add(new Element(Config.KEYLIST, 110, 62, 0.82f, 0.30f, Hud::keyList));
        ELEMENTS.add(new Element(Config.BIOME, 120, 32, 0.34f, 0.09f, Hud::biome));
        ELEMENTS.add(new Element(Config.PINGGRAPH, 100, 36, 0.82f, 0.62f, Hud::pingGraph));
        ELEMENTS.add(new Element(Config.SERVER, 150, 18, 0.01f, 0.93f, Hud::server));
    }

    public static void render(DrawContext g, RenderTickCounter counter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        int w = g.getScaledWindowWidth(), h = g.getScaledWindowHeight();

        sample(mc);
        if (Config.TINT.enabled) tint(g, w, h);
        FunHud.render(g, w, h);
        com.abdel.prism.render.ScreenFx.render(g, w, h);
        if (Config.SPEEDLINES.enabled) speedLines(g, mc, w, h);
        if (Config.LOWHP.enabled && mc.player.getHealth() <= Config.LOWHP.get(0) && mc.player.isAlive()) {
            float pulse = 0.35f + 0.2f * (float) Math.sin(System.currentTimeMillis() % 100_000L / 160.0);
            int red = Colors.alpha(0xFF0020, pulse);
            g.fillGradient(0, 0, w, h / 4, red, 0x00FF0020);
            g.fillGradient(0, h - h / 4, w, h, 0x00FF0020, red);
        }
        if (Config.CROSS.enabled && mc.options.getPerspective().isFirstPerson()) customCross(g, w / 2, h / 2);
        for (Element e : ELEMENTS) if (e.module().enabled) e.draw(g, false);
        if (Config.LIST.enabled) moduleList(g, mc.textRenderer, w);
        if (Config.CROSSHAIR.enabled && mc.options.getPerspective().isFirstPerson()) crosshair(g, w / 2, h / 2);
        if (Config.HITMARKER.enabled) hitMarker(g, w / 2, h / 2);
        Notify.render(g, mc.textRenderer, w, h);
    }

    private static void sample(MinecraftClient mc) {
        long now = System.currentTimeMillis();
        boolean l = mc.options.attackKey.isPressed(), r = mc.options.useKey.isPressed();
        if (l && !leftDown) LEFT.add(now);
        if (r && !rightDown) RIGHT.add(now);
        leftDown = l;
        rightDown = r;
        while (!LEFT.isEmpty() && now - LEFT.peek() > 1000) LEFT.poll();
        while (!RIGHT.isEmpty() && now - RIGHT.peek() > 1000) RIGHT.poll();
        if (now - lastSample > 200) {
            lastSample = now;
            FPS[fpsIndex] = mc.getCurrentFps();
            fpsIndex = (fpsIndex + 1) % FPS.length;
        }
        if (now - lastPing > 1000) {
            lastPing = now;
            PING[pingIndex] = ping(mc);
            pingIndex = (pingIndex + 1) % PING.length;
        }
        if (TargetTracker.hits() != lastHits) {
            lastHits = TargetTracker.hits();
            hitAt = now;
        }
    }

    private static void line(DrawContext g, MinecraftClient mc, String text, int x, int y) {
        Draw.panel(g, x, y, mc.textRenderer.getWidth(text) + 14, 18);
        g.drawText(mc.textRenderer, text, x + 7, y + 5, 0xFFFFFFFF, true);
    }

    private static final int MUTED = 0xFF8C8CA0;

    private static String roman(int n) {
        String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n >= 0 && n < r.length ? r[n] : Integer.toString(n);
    }

    private static int ping(MinecraftClient mc) {
        PlayerListEntry entry = mc.getNetworkHandler() == null || mc.player == null ? null
                : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return entry == null ? 0 : entry.getLatency();
    }

    /** Голова игрока (скин) или буква для мобов. */
    private static void head(DrawContext g, MinecraftClient mc, LivingEntity entity, int x, int y, int size) {
        if (entity instanceof AbstractClientPlayerEntity player) {
            PlayerSkinDrawer.draw(g, player.getSkinTextures(), x, y, size);
        } else {
            Draw.rect(g, x, y, size, size, 4, 0xFF20202C);
            String letter = entity.getName().getString();
            letter = letter.isEmpty() ? "?" : letter.substring(0, 1).toUpperCase();
            g.drawText(mc.textRenderer, letter, x + (size - mc.textRenderer.getWidth(letter)) / 2,
                    y + (size - 8) / 2, 0xFFFFFFFF, true);
        }
        Draw.border(g, x - 1, y - 1, size + 2, size + 2, 3, Colors.alpha(Colors.theme(0), 0.8f));
    }

    /** Строка «подпись значение · подпись значение» в одной панели. */
    private static void stats(DrawContext g, MinecraftClient mc, int x, int y, String... kv) {
        TextRenderer font = mc.textRenderer;
        int width = 10;
        for (int i = 0; i < kv.length; i += 2) width += font.getWidth(kv[i]) + 4 + font.getWidth(kv[i + 1]) + 10;
        Draw.panel(g, x, y, width, 18);
        int cx = x + 8;
        for (int i = 0; i < kv.length; i += 2) {
            g.drawText(font, kv[i], cx, y + 5, MUTED, false);
            cx += font.getWidth(kv[i]) + 4;
            g.drawText(font, kv[i + 1], cx, y + 5, 0xFFFFFFFF, true);
            cx += font.getWidth(kv[i + 1]) + 5;
            if (i + 2 < kv.length) {
                g.fill(cx, y + 6, cx + 1, y + 12, 0x28FFFFFF);
                cx += 6;
            }
        }
    }

    private static void watermark(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        TextRenderer font = mc.textRenderer;
        String name = "Prism", sub = "visuals", user = mc.player.getName().getString();
        int width = 8 + 10 + 6 + font.getWidth(name) + 4 + font.getWidth(sub) + 10 + font.getWidth(user) + 8;
        Draw.panel(g, x, y, width, 18);
        Draw.gradient(g, x + 7, y + 4, 10, 10, 3, Colors.alpha(Colors.theme(0), 1f), Colors.alpha(Colors.theme(0.45f), 1f));
        int cx = x + 23;
        for (int i = 0; i < name.length(); i++) {
            String ch = String.valueOf(name.charAt(i));
            g.drawText(font, ch, cx, y + 5, Colors.alpha(Colors.theme(i * 0.05f), 1f), true);
            cx += font.getWidth(ch);
        }
        g.drawText(font, sub, cx + 4, y + 5, MUTED, false);
        cx += 4 + font.getWidth(sub) + 5;
        g.fill(cx, y + 5, cx + 1, y + 13, 0x28FFFFFF);
        g.drawText(font, user, cx + 6, y + 5, 0xFFFFFFFF, true);
    }

    private static void info(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        stats(g, mc, x, y, "FPS", Integer.toString(mc.getCurrentFps()),
                "TPS", String.format("%.1f", TpsMeter.tps()), "PING", ping(mc) + " ms");
    }

    private static void clock(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        ClientPlayerEntity p = mc.player;
        Draw.panel(g, x, y, 112, 32);
        g.drawText(mc.textRenderer, LocalTime.now().format(TIME), x + 8, y + 6, Colors.alpha(Colors.theme(0), 1f), true);
        String position = Config.STREAMER.enabled ? "XYZ скрыто" : String.format("%d %d %d  %s",
                p.getBlockX(), p.getBlockY(), p.getBlockZ(), p.getHorizontalFacing().asString());
        g.drawText(mc.textRenderer, position, x + 8, y + 18, MUTED, false);
    }

    private static void speed(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        ClientPlayerEntity p = mc.player;
        double bps = Math.hypot(p.getX() - p.prevX, p.getZ() - p.prevZ) * 20;
        stats(g, mc, x, y, "SPD", String.format("%.2f b/s", bps));
    }

    private static void session(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        long s = (System.currentTimeMillis() - STARTED) / 1000;
        Runtime rt = Runtime.getRuntime();
        Draw.panel(g, x, y, 112, 32);
        g.drawText(mc.textRenderer, String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60), x + 8, y + 6,
                0xFFFFFFFF, true);
        String kills = "киллы " + TargetTracker.kills();
        g.drawText(mc.textRenderer, kills, x + 104 - mc.textRenderer.getWidth(kills), y + 6, Colors.alpha(Colors.theme(0), 1f), true);
        g.drawText(mc.textRenderer, "RAM " + (rt.totalMemory() - rt.freeMemory()) / 1048576 + " MB", x + 8, y + 18, MUTED, false);
    }

    private static void effects(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        Set<String> alive = new HashSet<>();
        for (StatusEffectInstance effect : mc.player.getStatusEffects()) {
            String base = effect.getEffectType().value().getName().getString();
            alive.add(base);
            int total = EFFECT_MAX.merge(base, effect.getDuration(), Math::max);
            float left = effect.isInfinite() ? 1f : Math.max(0f, Math.min(1f, effect.getDuration() / (float) Math.max(1, total)));
            int seconds = effect.getDuration() / 20;
            String time = effect.isInfinite() ? "∞" : String.format("%d:%02d", seconds / 60, seconds % 60);
            boolean good = effect.getEffectType().value().getCategory() == StatusEffectCategory.BENEFICIAL;
            int c1 = good ? Colors.alpha(Colors.theme(0), 1f) : 0xFFFF4060;
            int c2 = good ? Colors.alpha(Colors.theme(0.4f), 1f) : 0xFFFF9050;
            Draw.panel(g, x, y, 128, 20);
            String title = base + (effect.getAmplifier() > 0 ? " " + roman(effect.getAmplifier() + 1) : "");
            g.drawText(mc.textRenderer, mc.textRenderer.trimToWidth(title, 80), x + 7, y + 4, 0xFFFFFFFF, true);
            g.drawText(mc.textRenderer, time, x + 121 - mc.textRenderer.getWidth(time), y + 4, MUTED, false);
            Draw.bar(g, x + 7, y + 13, 114, 2, left, c1, c2);
            y += 23;
        }
        EFFECT_MAX.keySet().retainAll(alive);
        if (preview && mc.player.getStatusEffects().isEmpty()) line(g, mc, "Эффекты", x, y);
    }

    private static void keys(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        key(g, mc, "W", mc.options.forwardKey, x + 22, y, 20);
        key(g, mc, "A", mc.options.leftKey, x, y + 22, 20);
        key(g, mc, "S", mc.options.backKey, x + 22, y + 22, 20);
        key(g, mc, "D", mc.options.rightKey, x + 44, y + 22, 20);
        key(g, mc, "L " + LEFT.size(), mc.options.attackKey, x, y + 44, 31);
        key(g, mc, "R " + RIGHT.size(), mc.options.useKey, x + 33, y + 44, 31);
        key(g, mc, "SPACE", mc.options.jumpKey, x, y + 66, 64);
    }

    private static void key(DrawContext g, MinecraftClient mc, String text, KeyBinding bind, int x, int y, int w) {
        if (bind.isPressed()) {
            Draw.gradient(g, x, y, w, 20, 5, Colors.alpha(Colors.theme(x * 0.005f), 0.9f),
                    Colors.alpha(Colors.theme(x * 0.005f + 0.3f), 0.65f));
        } else {
            Draw.rect(g, x, y, w, 20, 5, 0xC80C0C14);
            Draw.border(g, x, y, w, 20, 5, 0x1CFFFFFF);
        }
        g.drawText(mc.textRenderer, text, x + (w - mc.textRenderer.getWidth(text)) / 2, y + 6, 0xFFFFFFFF, true);
    }

    private static void compass(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        Draw.panel(g, x, y, 160, 18);
        float yaw = MathHelper.wrapDegrees(mc.player.getYaw());
        String[] names = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        for (int i = 0; i < 24; i++) {
            float offset = MathHelper.wrapDegrees(i * 15 - yaw);
            if (Math.abs(offset) > 70) continue;
            int px = x + 80 + (int) offset;
            if (i % 3 == 0) {
                String name = names[i / 3];
                g.drawText(mc.textRenderer, name, px - mc.textRenderer.getWidth(name) / 2, y + 6, 0xFFFFFFFF, true);
            } else {
                g.fill(px, y + 7, px + 1, y + 12, 0x90FFFFFF);
            }
        }
        Draw.rect(g, x + 79, y + 14, 2, 4, 1, Colors.alpha(Colors.theme(0), 1f));
    }

    private static void target(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        LivingEntity target = TargetTracker.target();
        if (target == null && preview) target = mc.player;
        if (target == null) { shownHealth = 0; return; }
        float health = target.getHealth(), max = Math.max(1f, target.getMaxHealth());
        shownHealth += (health - shownHealth) * 0.12f;
        Draw.panel(g, x, y, 150, 46);
        head(g, mc, target, x + 7, y + 7, 26);
        g.drawText(mc.textRenderer, mc.textRenderer.trimToWidth(target.getName().getString(), 100), x + 40, y + 7,
                0xFFFFFFFF, true);
        String distance = String.format("%.1fм", mc.player.distanceTo(target));
        g.drawText(mc.textRenderer, distance, x + 143 - mc.textRenderer.getWidth(distance), y + 7, MUTED, false);
        g.drawText(mc.textRenderer, String.format("%.1f HP", health), x + 40, y + 19, Colors.alpha(Colors.theme(0), 1f), true);
        if (target.getAbsorptionAmount() > 0) {
            String gold = String.format("+%.0f", target.getAbsorptionAmount());
            g.drawText(mc.textRenderer, gold, x + 143 - mc.textRenderer.getWidth(gold), y + 19, 0xFFFFD060, true);
        }
        Draw.bar(g, x + 40, y + 32, 103, 5, shownHealth / max, Colors.alpha(Colors.theme(0), 1f), Colors.alpha(Colors.theme(0.4f), 1f));
    }

    private static void armor(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (EquipmentSlot slot : slots) {
            ItemStack stack = mc.player.getEquippedStack(slot);
            if (stack.isEmpty() && !preview) continue;
            Draw.rect(g, x, y, 22, 30, 5, 0xC80C0C14);
            Draw.border(g, x, y, 22, 30, 5, 0x1CFFFFFF);
            if (!stack.isEmpty()) {
                g.drawItem(stack, x + 3, y + 3);
                if (stack.isDamageable()) {
                    float k = 1f - stack.getDamage() / (float) stack.getMaxDamage();
                    int color = 0xFF000000 | Colors.mix(0xFF4040, 0x50FF70, k);
                    Draw.bar(g, x + 3, y + 23, 16, 3, k, color, color);
                }
            }
            x += 24;
        }
    }

    private static void counters(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        Item[] items = {Items.TOTEM_OF_UNDYING, Items.GOLDEN_APPLE};
        for (Item item : items) {
            int count = 0;
            for (int i = 0; i < mc.player.getInventory().size(); i++) {
                ItemStack stack = mc.player.getInventory().getStack(i);
                if (stack.isOf(item)) count += stack.getCount();
            }
            if (count == 0 && !preview) continue;
            Draw.rect(g, x, y, 22, 20, 5, 0xC80C0C14);
            Draw.border(g, x, y, 22, 20, 5, 0x1CFFFFFF);
            g.drawItem(new ItemStack(item), x + 3, y + 2);
            g.getMatrices().push();
            g.getMatrices().translate(0, 0, 200);
            g.drawText(mc.textRenderer, Integer.toString(count), x + 13, y + 12, 0xFFFFFFFF, true);
            g.getMatrices().pop();
            x += 25;
        }
    }

    private static void inventory(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        Draw.panel(g, x, y, 170, 62);
        for (int i = 0; i < 27; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i + 9);
            int sx = x + 4 + (i % 9) * 18, sy = y + 5 + (i / 9) * 18;
            g.fill(sx, sy, sx + 16, sy + 16, 0x30FFFFFF);
            if (stack.isEmpty()) continue;
            g.drawItem(stack, sx, sy);
            g.drawStackOverlay(mc.textRenderer, stack, sx, sy);
        }
    }

    private static void graph(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        Draw.panel(g, x, y, 128, 40);
        int max = 1;
        for (int v : FPS) max = Math.max(max, v);
        for (int i = 0; i < FPS.length; i++) {
            int v = FPS[(fpsIndex + i) % FPS.length];
            int bar = v * 25 / max;
            g.fill(x + 4 + i * 2, y + 37 - bar, x + 5 + i * 2, y + 37, Colors.alpha(Colors.theme(i * 0.01f), 1f));
        }
        g.drawText(mc.textRenderer, "FPS max " + max, x + 4, y + 3, 0xFFB8B8C8, true);
    }

    private static void combo(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        int combo = TargetTracker.combo();
        if (combo < 2 && !preview) return;
        line(g, mc, "КОМБО x" + Math.max(combo, preview ? 5 : 0), x, y);
    }

    private static void bigClock(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        String text = LocalTime.now().format(TIME);
        float scale = Config.BIGCLOCK.get(0);
        g.getMatrices().push();
        g.getMatrices().translate(x, y, 0);
        g.getMatrices().scale(scale, scale, 1);
        g.drawText(mc.textRenderer, text, 0, 0, Colors.alpha(Colors.theme(0), 1f), true);
        g.getMatrices().pop();
    }

    private static void customText(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        if (!Config.customText.isEmpty()) line(g, mc, Config.customText, x, y);
    }

    private static void worldInfo(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        if (mc.world == null) return;
        Draw.panel(g, x, y, 110, 32);
        g.drawText(mc.textRenderer, "День " + mc.world.getTime() / 24000L, x + 8, y + 6, 0xFFFFFFFF, true);
        g.drawText(mc.textRenderer, "Свет " + mc.world.getLightLevel(mc.player.getBlockPos()), x + 8, y + 18, MUTED, false);
    }

    private static void hitCount(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        line(g, mc, "Удары: " + TargetTracker.hits(), x, y);
    }

    private static void cooldowns(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        List<Item> seen = new ArrayList<>();
        for (int i = 0; i < mc.player.getInventory().size() && seen.size() < 5; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty() || seen.contains(stack.getItem())) continue;
            float left = mc.player.getItemCooldownManager().getCooldownProgress(stack, 0);
            if (left <= 0) continue;
            int sx = x + seen.size() * 24;
            seen.add(stack.getItem());
            Draw.rect(g, sx, y, 22, 20, 4, 0xB00E0E16);
            g.drawItem(stack, sx + 3, y + 1);
            Draw.rect(g, sx + 2, y + 17, 18 * left, 2, 1, Colors.alpha(Colors.theme(0), 1f));
        }
        if (preview && seen.isEmpty()) line(g, mc, "Перезарядки", x, y);
    }

    private static void status(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        ClientPlayerEntity p = mc.player;
        float max = Math.max(1f, p.getMaxHealth());
        shownSelf += (p.getHealth() - shownSelf) * 0.15f;
        Draw.panel(g, x, y, 118, 52);
        head(g, mc, p, x + 7, y + 7, 24);
        String name = mc.textRenderer.trimToWidth(p.getName().getString(), 66);
        int nameW = mc.textRenderer.getWidth(name);
        Draw.chip(g, x + 36, y + 6, nameW + 8, 12, 0x60FF3050, 0x50FF6080);
        g.drawText(mc.textRenderer, name, x + 40, y + 8, 0xFFFFD8DE, false);
        g.drawText(mc.textRenderer, String.format("%.0fhp", p.getHealth()), x + 37, y + 21, Colors.alpha(Colors.theme(0), 1f), true);
        if (p.getAbsorptionAmount() > 0) {
            g.drawText(mc.textRenderer, String.format("+%.0f", p.getAbsorptionAmount()), x + 72, y + 21, 0xFFFFD060, true);
        }
        Draw.bar(g, x + 7, y + 37, 104, 4, shownSelf / max, Colors.alpha(Colors.theme(0), 1f), Colors.alpha(Colors.theme(0.4f), 1f));
        Draw.bar(g, x + 7, y + 44, 104, 2, p.getHungerManager().getFoodLevel() / 20f, 0xFFD08A3C, 0xFFF0B060);
    }

    private static void holdItem(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        ItemStack stack = mc.player.getMainHandStack();
        if (stack.isEmpty()) {
            if (!preview) return;
            stack = new ItemStack(Items.DIAMOND_SWORD);
        }
        Draw.panel(g, x, y, 120, 26);
        g.drawItem(stack, x + 5, y + 5);
        g.drawText(mc.textRenderer, mc.textRenderer.trimToWidth(stack.getName().getString(), 88), x + 26, y + 5, 0xFFFFFFFF, true);
        String second = stack.isDamageable()
                ? String.format("прочность %d%%", 100 - stack.getDamage() * 100 / stack.getMaxDamage())
                : "x" + stack.getCount();
        g.drawText(mc.textRenderer, second, x + 26, y + 15, MUTED, false);
    }

    private static void nearby(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        if (mc.world == null) return;
        float range = Config.NEARBY.get(0);
        int limit = Math.round(Config.NEARBY.get(1));
        List<AbstractClientPlayerEntity> list = new ArrayList<>();
        for (AbstractClientPlayerEntity other : mc.world.getPlayers()) {
            if (other != mc.player && mc.player.distanceTo(other) <= range) list.add(other);
        }
        list.sort(Comparator.comparingDouble(e -> mc.player.distanceTo(e)));
        int rows = Math.max(1, Math.min(limit, list.size()));
        Draw.panel(g, x, y, 128, 18 + rows * 12);
        g.drawText(mc.textRenderer, "Рядом", x + 8, y + 5, MUTED, false);
        String count = Integer.toString(list.size());
        g.drawText(mc.textRenderer, count, x + 120 - mc.textRenderer.getWidth(count), y + 5, Colors.alpha(Colors.theme(0), 1f), true);
        if (list.isEmpty()) {
            g.drawText(mc.textRenderer, "никого", x + 8, y + 17, 0xFF5C5C6E, false);
            return;
        }
        for (int i = 0; i < rows; i++) {
            AbstractClientPlayerEntity other = list.get(i);
            int ry = y + 17 + i * 12;
            g.drawText(mc.textRenderer, mc.textRenderer.trimToWidth(other.getName().getString(), 66), x + 8, ry, 0xFFFFFFFF, false);
            String right = String.format("%.0fм %.0f", mc.player.distanceTo(other), other.getHealth());
            g.drawText(mc.textRenderer, right, x + 120 - mc.textRenderer.getWidth(right), ry, MUTED, false);
        }
    }

    private static void keyList(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        List<Config.Module> bound = new ArrayList<>();
        for (Config.Module m : Config.MODULES) if (m.key > 0) bound.add(m);
        int rows = Math.max(1, Math.min(8, bound.size()));
        Draw.panel(g, x, y, 110, 18 + rows * 12);
        g.drawText(mc.textRenderer, "Бинды", x + 8, y + 5, MUTED, false);
        if (bound.isEmpty()) {
            g.drawText(mc.textRenderer, "нет (колёсико по модулю)", x + 8, y + 17, 0xFF5C5C6E, false);
            return;
        }
        for (int i = 0; i < rows; i++) {
            Config.Module m = bound.get(i);
            int ry = y + 17 + i * 12;
            g.drawText(mc.textRenderer, mc.textRenderer.trimToWidth(m.name, 70), x + 8, ry,
                    m.enabled ? 0xFFFFFFFF : 0xFF7A7A8C, false);
            String key = net.minecraft.client.util.InputUtil.fromKeyCode(m.key, 0).getLocalizedText().getString();
            g.drawText(mc.textRenderer, key, x + 102 - mc.textRenderer.getWidth(key), ry,
                    m.enabled ? Colors.alpha(Colors.theme(0), 1f) : 0xFF5C5C6E, false);
        }
    }

    private static void biome(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        if (mc.world == null) return;
        String name = mc.world.getBiome(mc.player.getBlockPos()).getKey().map(k -> k.getValue().getPath()).orElse("unknown");
        name = name.replace('_', ' ');
        if (!name.isEmpty()) name = Character.toUpperCase(name.charAt(0)) + name.substring(1);
        Draw.panel(g, x, y, 120, 32);
        g.drawText(mc.textRenderer, mc.textRenderer.trimToWidth(name, 104), x + 8, y + 6, 0xFFFFFFFF, true);
        g.drawText(mc.textRenderer, String.format("%s  %.0f°", mc.player.getHorizontalFacing().asString(),
                MathHelper.wrapDegrees(mc.player.getYaw())), x + 8, y + 18, MUTED, false);
    }

    private static void pingGraph(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        Draw.panel(g, x, y, 100, 36);
        int max = 20;
        for (int v : PING) max = Math.max(max, v);
        for (int i = 0; i < PING.length; i++) {
            int v = PING[(pingIndex + i) % PING.length];
            int bar = Math.max(1, v * 20 / max);
            g.fill(x + 5 + i * 2, y + 31 - bar, x + 6 + i * 2, y + 31, Colors.alpha(Colors.theme(i * 0.015f), 1f));
        }
        g.drawText(mc.textRenderer, "PING " + ping(mc), x + 6, y + 4, MUTED, false);
    }

    private static void server(DrawContext g, MinecraftClient mc, int x, int y, boolean preview) {
        net.minecraft.client.network.ServerInfo info = mc.getCurrentServerEntry();
        String text = info == null ? "Одиночная игра" : info.address;
        if (info != null && mc.getNetworkHandler() != null) text += "  " + mc.getNetworkHandler().getPlayerList().size() + " онлайн";
        line(g, mc, text, x, y);
    }

    private static void hitMarker(DrawContext g, int cx, int cy) {
        float age = (System.currentTimeMillis() - hitAt) / 220f;
        if (age >= 1f || hitAt == 0) return;
        int size = Math.round(Config.HITMARKER.get(0)), gap = 3 + Math.round(age * 3);
        int color = Colors.alpha(0xFFFFFF, 1f - age);
        for (int i = gap; i < gap + size; i++) {
            g.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, color);
            g.fill(cx - i, cy + i, cx - i + 1, cy + i + 1, color);
            g.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, color);
            g.fill(cx - i, cy - i, cx - i + 1, cy - i + 1, color);
        }
    }

    private static float frac(double v) { return (float) (v - Math.floor(v)); }

    /** Полосы по краям экрана на большой скорости. */
    private static void speedLines(DrawContext g, MinecraftClient mc, int w, int h) {
        ClientPlayerEntity p = mc.player;
        double bps = Math.hypot(p.getX() - p.prevX, p.getZ() - p.prevZ) * 20;
        float k = (float) Math.max(0, Math.min(1, (bps - Config.SPEEDLINES.get(0)) / 4.0));
        if (k <= 0.01f) return;
        double t = System.currentTimeMillis() % 1_000_000L / 1000.0;
        for (int i = 0; i < 26; i++) {
            float sx = frac(Math.sin(i * 127.1) * 43758.5453);
            float sy = frac(Math.sin(i * 311.7) * 43758.5453);
            boolean left = i % 2 == 0;
            int x = left ? (int) (sx * w * 0.16f) : w - 1 - (int) (sx * w * 0.16f);
            int y = (int) (frac(sy + t * (1.2 + sx)) * h);
            int len = 14 + (int) (sx * 40);
            g.fillGradient(x, y, x + 1, y + len, 0x00FFFFFF, Colors.alpha(0xFFFFFF, 0.5f * k));
        }
    }

    private static void customCross(DrawContext g, int cx, int cy) {
        int size = Config.CROSS.idx(1), gap = Config.CROSS.idx(2);
        int color = Colors.alpha(Colors.theme(0), 1f);
        switch (Config.CROSS.idx(0)) {
            case 0 -> {
                g.fill(cx - gap - size, cy, cx - gap, cy + 1, color);
                g.fill(cx + gap + 1, cy, cx + gap + size + 1, cy + 1, color);
                g.fill(cx, cy - gap - size, cx + 1, cy - gap, color);
                g.fill(cx, cy + gap + 1, cx + 1, cy + gap + size + 1, color);
            }
            case 1 -> Draw.rect(g, cx - size / 3f, cy - size / 3f, size * 2 / 3f + 1, size * 2 / 3f + 1, size, color);
            case 2 -> {
                for (int i = gap; i < gap + size; i++) {
                    g.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, color);
                    g.fill(cx - i, cy + i, cx - i + 1, cy + i + 1, color);
                    g.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, color);
                    g.fill(cx - i, cy - i, cx - i + 1, cy - i + 1, color);
                }
            }
            default -> g.drawBorder(cx - size, cy - size, size * 2 + 1, size * 2 + 1, color);
        }
    }

    private static void moduleList(DrawContext g, TextRenderer font, int w) {
        List<String> names = Config.MODULES.stream()
                .filter(m -> m.enabled && m != Config.THEME && m != Config.LIST
                        && m.category != Config.Category.HUD && m.category != Config.Category.WIDGETS)
                .map(m -> m.name)
                .sorted(Comparator.comparingInt((String s) -> font.getWidth(s)).reversed())
                .toList();
        int y = 4, i = 0;
        for (String name : names) {
            int x = w - font.getWidth(name) - 8;
            int color = Colors.alpha(Colors.theme(i++ * 0.05f), 1f);
            g.fill(x - 3, y, w - 2, y + 11, 0xA0101018);
            g.fill(w - 2, y, w, y + 11, color);
            g.drawText(font, name, x, y + 2, color, true);
            y += 11;
        }
    }

    private static void tint(DrawContext g, int w, int h) {
        g.fill(0, 0, w, h, Colors.alpha(Colors.theme(0), Config.TINT.get(0)));
        int dark = Colors.alpha(0x000000, Config.TINT.get(1));
        g.fillGradient(0, 0, w, h / 3, dark, 0);
        g.fillGradient(0, h - h / 3, w, h, 0, dark);
    }

    private static void crosshair(DrawContext g, int cx, int cy) {
        int radius = Config.CROSSHAIR.idx(0);
        for (int i = 0; i < 48; i++) {
            double a = Math.PI * 2 * i / 48;
            int x = cx + (int) Math.round(Math.cos(a) * radius);
            int y = cy + (int) Math.round(Math.sin(a) * radius);
            g.fill(x, y, x + 1, y + 1, Colors.alpha(Colors.theme(i / 48f), 1f));
        }
    }
}
