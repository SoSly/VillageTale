package org.sosly.villagetale.entity.ai.behavior;

import com.google.common.collect.ImmutableMap;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.helper.VillagesHelper;

public class PickUpItems extends VillagerBehavior {
    private static final int SCAN_INTERVAL = 20;
    private static final int BEHAVIOR_DURATION = 40;

    private ItemEntity targetItem;
    private int scanCooldown;

    public PickUpItems() {
        super("pick_up_items", ImmutableMap.of(
            MemoryModuleTypes.WORK_ZONE.get(), MemoryStatus.VALUE_PRESENT,
            MemoryModuleTypes.BUSY.get(), MemoryStatus.VALUE_ABSENT
        ), BEHAVIOR_DURATION);
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, Villager villager) {
        if (scanCooldown > 0) {
            scanCooldown--;
            return false;
        }

        scanCooldown = SCAN_INTERVAL;

        IVillageZone zone = getWorkZone(level, villager);
        if (zone == null) {
            return false;
        }

        int baseY = zone.getStartPosition().getY();
        int maxYDifference = 2;
        
        AABB searchBox = new AABB(villager.blockPosition()).inflate(CommonConfig.scanRadius);
        List<ItemEntity> allItems = level.getEntitiesOfClass(ItemEntity.class, searchBox);
        
        List<ItemEntity> items = allItems.stream()
            .filter(item -> !item.isRemoved() && item.isAlive()
                && Math.abs(item.blockPosition().getY() - baseY) <= maxYDifference
                && (zone.containsPosition(item.blockPosition()) || 
                    zone.containsPosition(item.blockPosition(), 1))  // Check with 1 block buffer
                && InventoryHelper.canAddToInventory(villager.getInventory(), item.getItem()))
            .toList();

        if (items.isEmpty()) {
            return false;
        }

        targetItem = items.stream()
            .min(Comparator.comparingDouble(a -> a.distanceToSqr(villager)))
            .orElse(null);

        return targetItem != null;
    }

    @Override
    protected void onStart(ServerLevel level, Villager villager, long gameTime) {
        if (targetItem == null || targetItem.isRemoved()) {
            return;
        }

        Vec3 targetPos = targetItem.position();
        villager.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET,
            new WalkTarget(targetPos, 0.5F, 1), 200L);
    }

    @Override
    protected void onStop(ServerLevel level, Villager villager, long gameTime) {
        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        targetItem = null;
        scanCooldown = 0;
    }

    @Override
    protected boolean canStillUse(ServerLevel level, Villager villager, long gameTime) {
        if (targetItem == null || targetItem.isRemoved() || !targetItem.isAlive()) {
            return false;
        }

        return true;
    }

    @Override
    protected void tick(ServerLevel level, Villager villager, long gameTime) {
        if (targetItem == null || targetItem.isRemoved()) {
            return;
        }

        double distance = targetItem.position().distanceTo(villager.blockPosition().getCenter());

        if (distance > CommonConfig.collectionDistance) {
            villager.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET,
                new WalkTarget(targetItem.position(), 0.5F, 1), 200L);
            return;
        }

        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        int countBefore = inventoryItemCount(villager.getInventory());
        InventoryCarrier.pickUpItem(villager, villager, targetItem);
        recordItemsCarried(inventoryItemCount(villager.getInventory()) - countBefore);
        targetItem = null;
    }

    private IVillageZone getWorkZone(ServerLevel level, Villager villager) {
        if (villager.getVillage().isEmpty()) {
            return null;
        }

        UUID villageId = villager.getVillage().get();
        UUID workplaceId = villager.getBrain().getMemory(MemoryModuleTypes.WORK_ZONE.get()).orElse(null);
        if (workplaceId == null) {
            return null;
        }

        return VillagesHelper.getZoneById(level, villageId, workplaceId);
    }
}
