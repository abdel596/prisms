package com.abdel.prism.mixin;

import com.abdel.prism.config.Config;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Анимация открытия инвентаря, сундуков и других контейнеров. */
@Mixin(Screen.class)
public class ScreenAnimMixin {
    @Unique
    private long prism$opened;
    @Unique
    private boolean prism$pushed;

    @Inject(method = "renderWithTooltip", at = @At("HEAD"))
    private void prism$before(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        prism$pushed = false;
        if (!Config.OPENANIM.enabled || !((Object) this instanceof HandledScreen<?>)) return;
        long now = System.currentTimeMillis();
        if (prism$opened == 0) prism$opened = now;
        float k = (now - prism$opened) / Config.OPENANIM.get(1);
        if (k >= 1) return;
        float left = (1 - k) * (1 - k);
        float w = context.getScaledWindowWidth(), h = context.getScaledWindowHeight();
        context.getMatrices().push();
        prism$pushed = true;
        switch (Config.OPENANIM.idx(0)) {
            case 0 -> {
                float scale = 1 - 0.3f * left;
                context.getMatrices().translate(w / 2 * (1 - scale), h / 2 * (1 - scale), 0);
                context.getMatrices().scale(scale, scale, 1);
            }
            case 1 -> context.getMatrices().translate(0, h * 0.4f * left, 0);
            case 2 -> context.getMatrices().translate(0, -h * 0.4f * left, 0);
            default -> context.getMatrices().translate(-w * 0.4f * left, 0, 0);
        }
    }

    @Inject(method = "renderWithTooltip", at = @At("RETURN"))
    private void prism$after(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (prism$pushed) context.getMatrices().pop();
        prism$pushed = false;
    }
}
