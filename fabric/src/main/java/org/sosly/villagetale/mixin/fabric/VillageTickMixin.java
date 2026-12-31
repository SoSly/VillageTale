package org.sosly.villagetale.mixin.fabric;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.ChunkPos;
import org.sosly.villagetale.capability.villages.VillageSimulation;
import org.sosly.villagetale.mixin.DistanceManagerAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerChunkCache.class)
abstract class VillageTickMixin {
    @WrapOperation(method = "tickChunks", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ChunkMap;anyPlayerCloseEnoughForSpawning(Lnet/minecraft/world/level/ChunkPos;)Z"))
    private boolean tickVillage(ChunkMap chunks, ChunkPos pos, Operation<Boolean> original) {
        if (original.call(chunks, pos)) {
            return true;
        }
        DistanceManagerAccessor distances = (DistanceManagerAccessor) chunks.getDistanceManager();
        return VillageSimulation.hasTicket(distances.getVillageTaleTickingTracker(), pos);
    }
}
