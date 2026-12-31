package org.sosly.villagetale.mixin.fabric;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.sosly.villagetale.client.ClientEventHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class ScrollMixin {
    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void adjustZone(long window, double x, double y, CallbackInfo callback) {
        Minecraft client = Minecraft.getInstance();
        if (window == client.getWindow().getWindow() && client.player != null && ClientEventHandler.onZoneScroll(y)) {
            callback.cancel();
        }
    }
}
