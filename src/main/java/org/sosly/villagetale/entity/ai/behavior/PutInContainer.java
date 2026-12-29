package org.sosly.villagetale.entity.ai.behavior;

import com.google.common.collect.ImmutableMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.ItemStack;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.ZoneSetting;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.StorageRoute;
import org.sosly.villagetale.helper.ContainerHelper;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.zone.VillageStorage.Use;

public class PutInContainer extends UseStorage {
    private long nextCheck;
    private IVillageZone destination;

    public PutInContainer() {
        super("put_in_container", ImmutableMap.of(
            MemoryModuleTypes.ITEMS_TO_DEPOSIT.get(), MemoryStatus.VALUE_PRESENT,
            MemoryModuleTypes.VILLAGE.get(), MemoryStatus.VALUE_PRESENT,
            MemoryModuleTypes.BUSY.get(), MemoryStatus.VALUE_ABSENT
        ), 200, Use.DEPOSIT);
    }

    @Override
    protected BlockPos select(ServerLevel level, Villager villager) {
        if (level.getGameTime() < nextCheck) {
            return null;
        }
        StorageRoute.Stop stop = StorageRoute.next(level, villager, Use.DEPOSIT);
        if (stop == null || !stop.reached(villager.blockPosition())) {
            nextCheck = level.getGameTime() + 20;
            return null;
        }
        var requested = villager.getBrain().getMemory(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get()).orElseThrow();
        List<BlockPos> scanned = new ArrayList<>();
        for (BlockPos pos : stop.containers()) {
            scanned.add(pos);
            if (hasRoom(level, villager, pos, requested)) {
                destination = stop.zone();
                StorageRoute.visited(villager, Use.DEPOSIT, scanned);
                return pos;
            }
        }
        StorageRoute.visited(villager, Use.DEPOSIT, scanned);
        return null;
    }

    private boolean hasRoom(ServerLevel level, Villager villager, BlockPos pos, Map<ResourceLocation, Integer> requested) {
        var inventory = villager.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && requested.containsKey(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                    && ContainerHelper.hasAvailableSpace(level, pos, stack)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected boolean pending(Villager villager) {
        return villager.getBrain().hasMemoryValue(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get());
    }

    @Override
    protected void transfer(ServerLevel level, Villager villager, BlockPos pos) {
        var brain = villager.getBrain();
        var requested = brain.getMemory(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get()).orElseThrow();
        var surplus = InventoryHelper.limitDepositToSurplus(villager, requested);
        int before = inventoryItemCount(villager.getInventory());
        var village = StorageRoute.village(level, villager);
        boolean local = destination == village.getStorage().workplace(villager.getUUID())
                && destination.getConfiguration(ZoneSetting.DEPOSIT_LOCALLY.id()) == 1;
        var cargo = InventoryHelper.reservedCargo(villager);
        var remaining = ContainerHelper.tryDepositFromInventory(level, pos, villager.getInventory(), surplus, cargo, stack -> {
            if (local) {
                village.getRequisitions().pickup(destination.getUUID(), stack);
            }
        });
        recordItemTransfer(villager, before - inventoryItemCount(villager.getInventory()));
        if (remaining.isEmpty()) {
            brain.eraseMemory(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get());
            brain.eraseMemory(MemoryModuleTypes.DEPOSIT_ATTEMPTS.get());
            return;
        }
        brain.setMemoryWithExpiry(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get(), remaining, 1200L);
    }
}
