package org.sosly.villagetale.entity.ai.behavior;

import com.google.common.collect.ImmutableMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.IWantedItem;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.api.capability.IVillagesCapability;
import org.sosly.villagetale.capability.Capabilities;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.data.FoundItem;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.ContainerHelper;
import org.sosly.villagetale.helper.InventoryHelper;

public class GetFromContainer extends VillagerBehavior {
    private static final int BEHAVIOR_DURATION = 100;
    private static final int CLAIM_DURATION = 60;
    private static final int SEARCH_DURATION = 40;

    private BlockPos targetContainer;
    private boolean atContainer;
    private boolean containerClaimed;
    private int searchTicks;
    private IVillageZone claimedZone;

    public GetFromContainer() {
        super("get_from_container", ImmutableMap.of(
            MemoryModuleTypes.FOUND_ITEM.get(), MemoryStatus.VALUE_PRESENT,
            MemoryModuleTypes.WANTED_ITEM.get(), MemoryStatus.VALUE_PRESENT,
            MemoryModuleTypes.VILLAGE.get(), MemoryStatus.VALUE_PRESENT,
            MemoryModuleTypes.BUSY.get(), MemoryStatus.VALUE_ABSENT
        ), BEHAVIOR_DURATION);
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, Villager villager) {
        FoundItem foundItem = villager.getBrain().getMemory(MemoryModuleTypes.FOUND_ITEM.get()).orElse(null);
        if (foundItem == null) {
            return false;
        }

        IWantedItem wantedItem = villager.getBrain().getMemory(MemoryModuleTypes.WANTED_ITEM.get()).orElse(null);
        if (wantedItem == null) {
            return false;
        }

        this.targetContainer = foundItem.containerPos();
        return true;
    }

    @Override
    protected void onStart(ServerLevel level, Villager villager, long gameTime) {
        this.atContainer = false;
        this.containerClaimed = false;
        this.searchTicks = 0;
        this.claimedZone = null;

        villager.getBrain().setMemoryWithExpiry(MemoryModuleTypes.BUSY.get(), true, BEHAVIOR_DURATION);
        int closeEnoughDistance = (int) (CommonConfig.interactionDistance / 2);
        villager.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET,
            new WalkTarget(this.targetContainer, 0.5F, closeEnoughDistance), 200L);

        VillageTale.LOGGER.debug("GetFromContainer started walking to {} for villager {}",
            this.targetContainer, villager.getId());
    }

    @Override
    protected boolean canStillUse(ServerLevel level, Villager villager, long gameTime) {
        return this.targetContainer != null &&
               villager.getBrain().hasMemoryValue(MemoryModuleTypes.FOUND_ITEM.get()) &&
               villager.getBrain().hasMemoryValue(MemoryModuleTypes.WANTED_ITEM.get());
    }

    @Override
    protected void tick(ServerLevel level, Villager villager, long gameTime) {
        if (this.targetContainer == null) {
            return;
        }

        if (!villager.blockPosition().closerThan(this.targetContainer, CommonConfig.interactionDistance)) {
            return;
        }

        if (!this.atContainer) {
            handleArrival(level, villager, gameTime);
            return;
        }

        this.searchTicks++;

        if (this.searchTicks < SEARCH_DURATION) {
            int closeEnoughDistance = (int) (CommonConfig.interactionDistance / 2);
            villager.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET,
                new WalkTarget(this.targetContainer, 0.5F, closeEnoughDistance), 20L);

            villager.getLookControl().setLookAt(
                this.targetContainer.getX() + 0.5,
                this.targetContainer.getY() + 0.5,
                this.targetContainer.getZ() + 0.5
            );
            return;
        }

        extractItems(level, villager);
        clearMemories(villager);
        stopBehavior(villager);
    }

    private void handleArrival(ServerLevel level, Villager villager, long gameTime) {
        this.atContainer = true;
        this.searchTicks = 0;

        if (!claimContainer(level, villager, gameTime)) {
            stopBehavior(villager);
            return;
        }

        ContainerHelper.openContainer(level, this.targetContainer);
    }

    @Override
    protected void onStop(ServerLevel level, Villager villager, long gameTime) {
        villager.getBrain().eraseMemory(MemoryModuleTypes.BUSY.get());
        releaseContainer();
        clearMemories(villager);
        resetState();
    }

    private boolean claimContainer(ServerLevel level, Villager villager, long gameTime) {
        UUID villageId = villager.getBrain().getMemory(MemoryModuleTypes.VILLAGE.get()).orElse(null);
        if (villageId == null) {
            return false;
        }

        IVillageZone zone = findZoneContaining(level, villageId, this.targetContainer);
        if (zone == null) {
            return false;
        }

        boolean claimed = zone.claim(this.targetContainer, villager.getUUID(), CLAIM_DURATION, gameTime);
        if (!claimed) {
            VillageTale.LOGGER.debug("GetFromContainer failed to claim container at {} for villager {}",
                this.targetContainer, villager.getId());
            return false;
        }

        this.containerClaimed = true;
        this.claimedZone = zone;

        VillageTale.LOGGER.debug("GetFromContainer claimed container at {} for villager {}",
            this.targetContainer, villager.getId());

        return true;
    }

    private void extractItems(ServerLevel level, Villager villager) {
        IWantedItem wantedItem = villager.getBrain().getMemory(MemoryModuleTypes.WANTED_ITEM.get()).orElse(null);
        if (wantedItem == null) {
            return;
        }

        SimpleContainer inventory = villager.getInventory();
        int maxToExtract = wantedItem.getAmount();

        ItemStack extractedItem = ContainerHelper.extractItemFromContainer(level, this.targetContainer, wantedItem.getMatcher(), maxToExtract);
        if (extractedItem.isEmpty()) {
            VillageTale.LOGGER.debug("GetFromContainer stopping - no matching items for villager {}", villager.getId());
            return;
        }

        int countBefore = inventoryItemCount(inventory);
        boolean added = InventoryHelper.tryAddToInventory(inventory, extractedItem);
        recordItemsCarried(inventoryItemCount(inventory) - countBefore);
        if (!added) {
            VillageTale.LOGGER.debug("GetFromContainer aborting - couldn't add items to inventory for villager {}", villager.getId());
            return;
        }

        VillageTale.LOGGER.debug("GetFromContainer extracted {} x{} for villager {}",
            extractedItem.getItem(), extractedItem.getCount(), villager.getId());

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

    private void releaseContainer() {
        if (this.containerClaimed && this.claimedZone != null && this.targetContainer != null) {
            boolean released = this.claimedZone.release(this.targetContainer);

            VillageTale.LOGGER.debug("GetFromContainer {} container at {}",
                released ? "released" : "failed to release", this.targetContainer);
        }
    }

    private void clearMemories(Villager villager) {
        villager.getBrain().eraseMemory(MemoryModuleTypes.WANTED_ITEM.get());
        villager.getBrain().eraseMemory(MemoryModuleTypes.FOUND_ITEM.get());
    }

    private void resetState() {
        this.targetContainer = null;
        this.atContainer = false;
        this.containerClaimed = false;
        this.searchTicks = 0;
        this.claimedZone = null;
    }

    private void stopBehavior(Villager villager) {
        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
    }

}
