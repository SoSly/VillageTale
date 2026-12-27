package org.sosly.villagetale.entity.ai.behavior;

import com.google.common.collect.ImmutableMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import org.jetbrains.annotations.NotNull;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.ContainerHelper;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.zone.type.Storage;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

public class PutInContainer extends VillagerBehavior {
    private static final int BEHAVIOR_DURATION = 200;
    private static final int CLAIM_DURATION = 60;
    private static final int SEARCH_DURATION = 40;

    private BlockPos targetContainer;
    private boolean atContainer;
    private boolean containerClaimed;
    private int searchTicks;
    private IVillageZone claimedZone;

    public PutInContainer() {
        super("put_in_container", ImmutableMap.of(
            MemoryModuleTypes.ITEMS_TO_DEPOSIT.get(), MemoryStatus.VALUE_PRESENT,
            MemoryModuleTypes.VILLAGE.get(), MemoryStatus.VALUE_PRESENT,
            MemoryModuleTypes.BUSY.get(), MemoryStatus.VALUE_ABSENT
        ), BEHAVIOR_DURATION);
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, Villager villager) {
        Map<ResourceLocation, Integer> itemsToDeposit = villager.getBrain()
            .getMemory(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get()).orElse(null);

        if (itemsToDeposit == null || itemsToDeposit.isEmpty()) {
            return false;
        }

        UUID villageId = villager.getBrain().getMemory(MemoryModuleTypes.VILLAGE.get()).orElse(null);
        if (villageId == null) {
            return false;
        }

        if (!isAtStorageZone(level, villager, villageId)) {
            return false;
        }

        this.targetContainer = findAvailableContainer(level, villager, villageId, itemsToDeposit);
        return this.targetContainer != null;
    }

    @Override
    protected void onStart(@NotNull ServerLevel level, Villager villager, long gameTime) {
        this.atContainer = false;
        this.containerClaimed = false;
        this.searchTicks = 0;
        this.claimedZone = null;

        villager.getBrain().setMemoryWithExpiry(MemoryModuleTypes.BUSY.get(), true, BEHAVIOR_DURATION);

        if (this.targetContainer != null) {
            int closeEnoughDistance = (int) (CommonConfig.interactionDistance / 2);
            villager.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET,
                new WalkTarget(this.targetContainer, 0.5F, closeEnoughDistance), 200L);

            VillageTale.LOGGER.debug("PutInContainer started walking to {} for villager {}",
                this.targetContainer, villager.getId());
        }
    }

    @Override
    protected boolean canStillUse(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        return this.targetContainer != null &&
               villager.getBrain().hasMemoryValue(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get());
    }

    @Override
    protected void tick(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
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

        depositItems(level, villager);

        Map<ResourceLocation, Integer> remainingItems = villager.getBrain()
            .getMemory(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get()).orElse(null);

        if (remainingItems == null || remainingItems.isEmpty()) {
            clearMemories(villager);
            stopBehavior(villager);
            return;
        }

        this.targetContainer = findAvailableContainer(level, villager,
            villager.getBrain().getMemory(MemoryModuleTypes.VILLAGE.get()).orElse(null),
            remainingItems);

        if (this.targetContainer == null) {
            stopBehavior(villager);
            return;
        }

        resetForNewContainer(villager);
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

    private boolean isAtStorageZone(ServerLevel level, Villager villager, UUID villageId) {
        return VillagesHelper.getZoneAtPosition(level, villageId, villager.blockPosition(), Storage.ID) != null;
    }

    private BlockPos findAvailableContainer(ServerLevel level, Villager villager, UUID villageId, Map<ResourceLocation, Integer> itemsToDeposit) {
        if (villageId == null) {
            return null;
        }

        IVillageZone zone = VillagesHelper.getZoneAtPosition(level, villageId, villager.blockPosition(), Storage.ID);
        if (zone == null) {
            return null;
        }

        Map<BlockPos, Optional<UUID>> claims = zone.getClaims(level.getGameTime());
        if (claims.isEmpty()) {
            return null;
        }

        for (BlockPos containerPos : claims.keySet()) {
            BlockState state = level.getBlockState(containerPos);
            if (!isPrimaryContainer(state)) {
                continue;
            }

            for (ResourceLocation itemId : itemsToDeposit.keySet()) {
                Item item = BuiltInRegistries.ITEM.get(itemId);

                if (ContainerHelper.hasAvailableSpace(level, containerPos, item)) {
                    return containerPos;
                }
            }
        }

        return null;
    }

    private boolean claimContainer(ServerLevel level, Villager villager, long gameTime) {
        UUID villageId = villager.getBrain().getMemory(MemoryModuleTypes.VILLAGE.get()).orElse(null);
        if (villageId == null) {
            return false;
        }

        IVillageZone zone = VillagesHelper.getZoneAtPosition(level, villageId, villager.blockPosition(), Storage.ID);
        if (zone == null) {
            return false;
        }

        boolean claimed = zone.claim(this.targetContainer, villager.getUUID(), CLAIM_DURATION, gameTime);
        if (!claimed) {
            VillageTale.LOGGER.debug("PutInContainer failed to claim container at {} for villager {}",
                this.targetContainer, villager.getId());
            return false;
        }

        this.containerClaimed = true;
        this.claimedZone = zone;

        VillageTale.LOGGER.debug("PutInContainer claimed container at {} for villager {}",
            this.targetContainer, villager.getId());

        return true;
    }

    private void depositItems(ServerLevel level, Villager villager) {
        Map<ResourceLocation, Integer> requested = villager.getBrain()
            .getMemory(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get()).orElse(null);

        if (requested == null || requested.isEmpty()) {
            return;
        }

        Map<ResourceLocation, Integer> itemsToDeposit = InventoryHelper.limitDepositToSurplus(villager, requested);
        int countBefore = inventoryItemCount(villager.getInventory());
        Map<ResourceLocation, Integer> remaining = ContainerHelper.tryDepositFromInventory(
            level, this.targetContainer, villager.getInventory(), itemsToDeposit);
        recordItemTransfer(villager, countBefore - inventoryItemCount(villager.getInventory()));

        if (remaining.isEmpty()) {
            villager.getBrain().eraseMemory(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get());
            VillageTale.LOGGER.debug("PutInContainer finished depositing all items for villager {}", villager.getId());
        } else {
            villager.getBrain().setMemoryWithExpiry(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get(), remaining, 1200L);
            VillageTale.LOGGER.debug("PutInContainer has {} item types remaining for villager {}",
                remaining.size(), villager.getId());
        }
    }

    private void releaseContainer() {
        if (!this.containerClaimed || this.claimedZone == null || this.targetContainer == null) {
            return;
        }


        boolean released = this.claimedZone.release(this.targetContainer);

        VillageTale.LOGGER.debug("PutInContainer {} container at {}",
            released ? "released" : "failed to release", this.targetContainer);
    }

    private void clearMemories(Villager villager) {
        villager.getBrain().eraseMemory(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get());
    }

    private void resetState() {
        this.targetContainer = null;
        this.atContainer = false;
        this.containerClaimed = false;
        this.searchTicks = 0;
        this.claimedZone = null;
    }

    private void resetForNewContainer(Villager villager) {
        releaseContainer();
        this.atContainer = false;
        this.containerClaimed = false;
        this.searchTicks = 0;
        this.claimedZone = null;

        int closeEnoughDistance = (int) (CommonConfig.interactionDistance / 2);
        villager.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET,
            new WalkTarget(this.targetContainer, 0.5F, closeEnoughDistance), 200L);
    }

    private void stopBehavior(Villager villager) {
        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
    }

    private static boolean isPrimaryContainer(BlockState state) {
        if (!(state.getBlock() instanceof ChestBlock)) {
            return true;
        }

        ChestType chestType = state.getValue(ChestBlock.TYPE);
        if (chestType == ChestType.SINGLE) {
            return true;
        }

        return chestType != ChestType.RIGHT;
    }
}
