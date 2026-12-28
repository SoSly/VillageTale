package org.sosly.villagetale.mixin;

import net.minecraft.world.entity.Mob;
import org.sosly.villagetale.event.VillagerInteractionHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public abstract class MobMixin {
    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void pauseDuringConversation(CallbackInfo callback) {
        if (VillagerInteractionHandler.paused((Mob) (Object) this)) {
            callback.cancel();
        }
    }
}
