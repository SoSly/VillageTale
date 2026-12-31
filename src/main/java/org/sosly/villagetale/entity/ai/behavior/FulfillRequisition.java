package org.sosly.villagetale.entity.ai.behavior;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.ItemStack;
import org.sosly.villagetale.api.IWantedItem;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.data.Requisitions.Order;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.StorageRoute;
import org.sosly.villagetale.helper.ContainerHelper;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.profession.ProfessionRegistry;
import org.sosly.villagetale.zone.VillageStorage.Use;
import org.sosly.villagetale.zone.VillageStorage;

public class FulfillRequisition extends UseStorage {
    private final Set<BlockPos> visited = new HashSet<>();
    private Order order;
    private Predicate<ItemStack> matcher;
    private BlockPos destination;
    private long nextCheck;
    private boolean delivering;

    public FulfillRequisition() {
        super("fulfill_requisition", Map.of(
                MemoryModuleTypes.VILLAGE.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleTypes.BUSY.get(), MemoryStatus.VALUE_ABSENT,
                MemoryModuleTypes.BREAK_END.get(), MemoryStatus.VALUE_ABSENT,
                MemoryModuleTypes.FOLLOWING_PLAYER.get(), MemoryStatus.VALUE_ABSENT,
                MemoryModuleType.WALK_TARGET, MemoryStatus.VALUE_ABSENT
        ), 1200, Use.REQUISITION);
    }

    @Override
    protected BlockPos select(ServerLevel level, Villager porter) {
        if (level.getGameTime() < nextCheck || !porter.getBrain().isActive(Activity.WORK)) {
            return null;
        }
        IVillageCapability village = StorageRoute.village(level, porter);
        if (village == null) {
            return null;
        }
        var orders = village.getRequisitions();
        Order next = orders.claim(porter.getUUID());
        if (next == null) {
            order = null;
            matcher = null;
            nextCheck = level.getGameTime() + 20;
            return null;
        }
        if (order != next || delivering != next.delivering()) {
            visited.clear();
        }
        order = next;
        delivering = order.delivering();
        matcher = delivering ? null : sourceMatcher(village);
        if (!delivering && matcher == null) {
            orders.fail(order, porter, "reassigned");
            return null;
        }
        destination = findContainer(level, village.getStorage(), porter);
        if (destination == null && !delivering && !order.cargo().isEmpty()) {
            order.deliverPartial();
            delivering = true;
            visited.clear();
            destination = findContainer(level, village.getStorage(), porter);
        }
        if (destination == null) {
            String reason = delivering ? "no_space" : "missing";
            orders.fail(order, porter, visited.isEmpty() ? reason : "inaccessible");
        }
        return destination;
    }

    private Predicate<ItemStack> sourceMatcher(IVillageCapability village) {
        if (!order.isTool()) {
            return stack -> ItemStack.isSameItemSameComponents(stack, order.requested());
        }
        var resident = village.getResidents().get(order.worker());
        if (resident == null || !order.workplace().equals(resident.workplace())) {
            return null;
        }
        return ProfessionRegistry.INSTANCE.getProfession(resident.profession()).stream()
                .flatMap(profession -> profession.getTools().stream())
                .filter(tool -> order.toolKey().equals(tool.getSearchKey()))
                .map(IWantedItem::getMatcher).findFirst().orElse(null);
    }

    private BlockPos findContainer(ServerLevel level, VillageStorage storage, Villager porter) {
        BlockPos origin = porter.blockPosition();
        return storage.zones(porter.getUUID(), origin, Use.REQUISITION)
                .flatMap(zone -> VillageStorage.containers(level, zone).stream().sorted(Comparator.comparingDouble(origin::distSqr)))
                .distinct().filter(pos -> !visited.contains(pos))
                .filter(pos -> delivering ? ContainerHelper.hasAvailableSpace(level, pos, order.cargo())
                        : ContainerHelper.hasMatchingItem(level, pos, matcher))
                .findFirst().orElse(null);
    }

    @Override
    protected boolean pending(Villager porter) {
        return porter.getUUID().equals(order.porter()) && porter.getBrain().isActive(Activity.WORK)
                && !porter.getBrain().hasMemoryValue(MemoryModuleTypes.FOLLOWING_PLAYER.get());
    }

    @Override
    protected void transfer(ServerLevel level, Villager porter, BlockPos pos) {
        destination = null;
        if (delivering) {
            deliver(level, porter, pos);
            return;
        }
        ItemStack source = ContainerHelper.getFirstMatchingItem(level, pos, matcher).copy();
        if (source.isEmpty()) {
            return;
        }
        int taken = ContainerHelper.takeMatchingItem(level, pos, matcher, order.remaining(), porter.getInventory());
        if (taken == 0 && order.cargo().isEmpty()) {
            StorageRoute.village(level, porter).getRequisitions().fail(order, porter, "full");
            return;
        }
        order.collected(source, taken);
        recordItemTransfer(porter, taken);
        if (!order.delivering() && !porter.getInventory().canAddItem(source)) {
            order.deliverPartial();
        }
    }

    private void deliver(ServerLevel level, Villager porter, BlockPos pos) {
        var inventory = porter.getInventory();
        int deposited = 0;
        for (int slot = 0; slot < inventory.getContainerSize() && deposited < order.cargo().getCount(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!ItemStack.isSameItemSameComponents(stack, order.cargo())) {
                continue;
            }
            int moved = ContainerHelper.depositItemToContainer(level, pos, stack, order.cargo().getCount() - deposited);
            stack.shrink(moved);
            deposited += moved;
        }
        recordItemTransfer(porter, deposited);
        order.delivered(deposited);
        if (!order.cargo().isEmpty() && InventoryHelper.getItem(porter, stack -> ItemStack.isSameItemSameComponents(stack, order.cargo())).isEmpty()) {
            StorageRoute.village(level, porter).getRequisitions().fail(order, porter, "lost");
        }
    }

    @Override
    protected void onStop(ServerLevel level, Villager porter, long gameTime) {
        super.onStop(level, porter, gameTime);
        if (destination != null && pending(porter)) {
            visited.add(destination);
        }
    }
}
