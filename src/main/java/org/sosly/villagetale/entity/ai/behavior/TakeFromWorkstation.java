package org.sosly.villagetale.entity.ai.behavior;

import com.google.common.collect.ImmutableMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.api.capability.IVillagesCapability;
import org.sosly.villagetale.capability.Capabilities;
import org.sosly.villagetale.data.RecipeManager;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.ContainerHelper;

public class TakeFromWorkstation extends VillagerBehavior {
    private static final int TRAVEL_TICKS = 100;

    private BlockPos targetWorkstation;
    private boolean workstationClaimed;
    private WorkstationTiming timing;
    private int collectionTicks;
    private IVillageZone claimedZone;

    public TakeFromWorkstation() {
        super("take_from_workstation", ImmutableMap.of(
            MemoryModuleTypes.WORKSTATION_OUTPUT_READY.get(), MemoryStatus.VALUE_PRESENT,
            MemoryModuleTypes.NEAREST_WORKSTATION.get(), MemoryStatus.VALUE_PRESENT,
            MemoryModuleTypes.BUSY.get(), MemoryStatus.VALUE_ABSENT
        ));
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, Villager villager) {
        BlockPos workstation = villager.getBrain().getMemory(MemoryModuleTypes.NEAREST_WORKSTATION.get()).orElse(null);
        if (workstation == null) {
            return false;
        }

        this.targetWorkstation = workstation;
        return true;
    }

    @Override
    protected void onStart(ServerLevel level, Villager villager, long gameTime) {
        this.workstationClaimed = false;
        this.collectionTicks = 0;
        this.claimedZone = null;
        this.timing = WorkstationTiming.start(gameTime, TRAVEL_TICKS, 1, villager.getStats().getIntellect());

        markBusy(villager, timing.reservationTicks());
        int closeEnoughDistance = (int) (CommonConfig.interactionDistance / 2);
        villager.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET,
            new WalkTarget(this.targetWorkstation, 0.5F, closeEnoughDistance), 200L);

        VillageTale.LOGGER.debug("TakeFromWorkstation started walking to {} for villager {}",
            this.targetWorkstation, villager.getId());
    }

    @Override
    protected boolean timedOut(long gameTime) {
        return timing.timedOut(gameTime);
    }

    @Override
    protected boolean canStillUse(ServerLevel level, Villager villager, long gameTime) {
        return this.targetWorkstation != null &&
               villager.getBrain().hasMemoryValue(MemoryModuleTypes.WORKSTATION_OUTPUT_READY.get());
    }

    @Override
    protected void tick(ServerLevel level, Villager villager, long gameTime) {
        if (this.targetWorkstation == null) {
            return;
        }

        if (!villager.blockPosition().closerThan(this.targetWorkstation, CommonConfig.interactionDistance)) {
            return;
        }

        if (!this.workstationClaimed) {
            handleArrival(level, villager, gameTime);
            return;
        }

        this.collectionTicks++;

        if (this.collectionTicks < timing.handlingTicks()) {
            int closeEnoughDistance = (int) (CommonConfig.interactionDistance / 2);
            villager.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET,
                new WalkTarget(this.targetWorkstation, 0.5F, closeEnoughDistance), 20L);

            villager.getLookControl().setLookAt(
                this.targetWorkstation.getX() + 0.5,
                this.targetWorkstation.getY() + 0.5,
                this.targetWorkstation.getZ() + 0.5
            );
            return;
        }

        extractItems(level, villager);
        doStop(level, villager, gameTime);
    }

    private void handleArrival(ServerLevel level, Villager villager, long gameTime) {
        if (!claimWorkstation(level, villager, gameTime)) {
            doStop(level, villager, gameTime);
            return;
        }

        ContainerHelper.openContainer(level, this.targetWorkstation);
    }

    @Override
    protected void onStop(ServerLevel level, Villager villager, long gameTime) {
        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        villager.getBrain().eraseMemory(MemoryModuleTypes.BUSY.get());
        releaseWorkstation();
        clearMemories(villager);
        resetState();
    }

    private boolean claimWorkstation(ServerLevel level, Villager villager, long gameTime) {
        UUID villageId = villager.getBrain().getMemory(MemoryModuleTypes.VILLAGE.get()).orElse(null);
        if (villageId == null) {
            return false;
        }

        IVillageZone zone = findZoneContaining(level, villageId, this.targetWorkstation);
        if (zone == null) {
            return false;
        }

        boolean claimed = zone.claim(this.targetWorkstation, villager.getUUID(), timing.reservationTicks(), gameTime);
        if (!claimed) {
            VillageTale.LOGGER.debug("TakeFromWorkstation failed to claim workstation at {} for villager {}",
                this.targetWorkstation, villager.getId());
            return false;
        }

        this.workstationClaimed = true;
        this.claimedZone = zone;

        VillageTale.LOGGER.debug("TakeFromWorkstation claimed workstation at {} for villager {}",
            this.targetWorkstation, villager.getId());

        return true;
    }

    private void extractItems(ServerLevel level, Villager villager) {
        Block block = level.getBlockState(this.targetWorkstation).getBlock();
        int[] outputSlots = RecipeManager.getInstance().getOutputSlotsForBlock(block);
        if (outputSlots.length == 0) {
            return;
        }

        int totalTaken = 0;
        for (int slot : outputSlots) {
            int taken = ContainerHelper.takeFromSlot(level, this.targetWorkstation, slot, villager.getInventory());
            totalTaken += taken;
            VillageTale.LOGGER.debug("TakeFromWorkstation extracted {} items from slot {} for villager {}",
                taken, slot, villager.getId());
        }
        recordItemTransfer(villager, totalTaken);
    }

    private IVillageZone findZoneContaining(ServerLevel level, UUID villageId, BlockPos pos) {
        IVillagesCapability villagesCapability = level.getCapability(Capabilities.VILLAGES_CAPABILITY).orElse(null);
        if (villagesCapability == null) {
            return null;
        }

        VillageInfo village = villagesCapability.getVillageById(villageId);
        if (village == null) {
            return null;
        }

        ChunkPos townHallChunk = new ChunkPos(village.getTownHallPos());
        LevelChunk chunk = level.getChunk(townHallChunk.x, townHallChunk.z);

        IVillageCapability villageCapability = chunk.getCapability(Capabilities.VILLAGE_CAPABILITY).orElse(null);
        if (villageCapability == null) {
            return null;
        }

        return villageCapability.getZones()
                .stream()
                .filter(zone -> {
                    Map<BlockPos, Optional<UUID>> claims = zone.getClaims(level.getGameTime());
                    return claims.containsKey(pos);
                })
                .findFirst()
                .orElse(null);
    }

    private void releaseWorkstation() {
        if (this.workstationClaimed && this.claimedZone != null && this.targetWorkstation != null) {
            boolean released = this.claimedZone.release(this.targetWorkstation);

            VillageTale.LOGGER.debug("TakeFromWorkstation {} workstation at {}",
                released ? "released" : "failed to release", this.targetWorkstation);
        }
    }

    private void clearMemories(Villager villager) {
        villager.getBrain().eraseMemory(MemoryModuleTypes.WORKSTATION_OUTPUT_READY.get());
        villager.getBrain().eraseMemory(MemoryModuleTypes.NEAREST_WORKSTATION.get());
    }

    private void resetState() {
        this.targetWorkstation = null;
        this.workstationClaimed = false;
        this.collectionTicks = 0;
        this.claimedZone = null;
    }
}
