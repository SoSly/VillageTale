package org.sosly.villagetale.mixin.fabric;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import org.sosly.villagetale.client.ClientEventHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class UseItemMixin {
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void selectZone(CallbackInfo callback) {
        if (ClientEventHandler.onZoneSelection(true, InteractionHand.MAIN_HAND, Minecraft.getInstance().options.keyUse)) {
            callback.cancel();
        }
    }
}
