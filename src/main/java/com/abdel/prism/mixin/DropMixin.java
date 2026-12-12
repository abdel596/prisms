package com.abdel.prism.mixin;

import com.abdel.prism.config.Config;
import com.abdel.prism.hud.Notify;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerEntity.class)
public class DropMixin {
    @Inject(method = "dropSelectedItem", at = @At("HEAD"), cancellable = true)
    private void prism$lock(boolean entireStack, CallbackInfoReturnable<Boolean> cir) {
        ClientPlayerEntity self = (ClientPlayerEntity) (Object) this;
        if (Config.LOCKSLOT.enabled && self.getInventory().selectedSlot == Config.LOCKSLOT.idx(0) - 1) {
            Notify.push("Слот заблокирован");
            cir.setReturnValue(false);
        }
    }
}
