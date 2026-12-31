package org.sosly.villagetale.data;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import org.sosly.villagetale.api.IWantedItem;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.event.VillagerActivityEvent;

public final class Requisitions {
    private final List<Order> orders = new ArrayList<>();
    private final Runnable markDirty;

    public Requisitions(Runnable markDirty) {
        this.markDirty = markDirty;
    }

    public void pickup(UUID workplace, ItemStack deposited) {
        ItemStack remaining = deposited.copy();
        for (Order order : orders) {
            if (order.porter != null || order.isTool() || !workplace.equals(order.workplace)
                    || !ItemStack.isSameItemSameComponents(order.requested, remaining)) {
                continue;
            }
            int amount = Math.min(remaining.getCount(), order.requested.getMaxStackSize() - order.requested.getCount());
            if (amount <= 0) {
                continue;
            }
            order.requested.grow(amount);
            remaining.shrink(amount);
            if (remaining.isEmpty()) {
                break;
            }
        }
        while (!remaining.isEmpty()) {
            orders.add(new Order(workplace, remaining.split(remaining.getMaxStackSize()), null, null));
        }
        markDirty.run();
    }

    public Order replacement(UUID worker, IWantedItem tool) {
        return orders.stream().filter(order -> worker.equals(order.worker) && tool.getSearchKey().equals(order.toolKey))
                .findFirst().orElse(null);
    }

    public void requestTool(UUID workplace, UUID worker, IWantedItem tool, ItemStack worn) {
        if (replacement(worker, tool) != null) {
            return;
        }
        orders.add(new Order(workplace, worn.copyWithCount(1), worker, tool.getSearchKey()));
        markDirty.run();
    }

    public boolean waitForDelivery(Villager worker, IWantedItem tool) {
        Order order = replacement(worker.getUUID(), tool);
        if (order == null) {
            return false;
        }
        if (order.porter == null) {
            remove(order);
            return false;
        }
        if (!order.waiting) {
            order.waiting = true;
            markDirty.run();
            order.log(worker, "waiting");
        }
        return true;
    }

    public Order active(UUID porter) {
        return orders.stream().filter(order -> porter.equals(order.porter)).findFirst().orElse(null);
    }

    public Order claim(UUID porter) {
        Order current = active(porter);
        if (current != null) {
            return current;
        }
        for (Order order : orders) {
            if (order.porter == null) {
                order.porter = porter;
                markDirty.run();
                return order;
            }
        }
        return null;
    }

    public void remove(Order order) {
        if (orders.remove(order)) {
            order.porter = null;
            markDirty.run();
        }
    }

    public void fail(Order order, Villager villager, String reason) {
        remove(order);
        if (villager != null) {
            order.log(villager, reason);
        }
    }

    public List<Order> forResident(UUID id) {
        return orders.stream().filter(order -> id.equals(order.porter) || id.equals(order.worker)).toList();
    }

    public ListTag serializeNBT(HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        orders.forEach(order -> list.add(order.save(registries)));
        return list;
    }

    public void deserializeNBT(ListTag list, HolderLookup.Provider registries) {
        orders.clear();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag tag = list.getCompound(i);
            UUID worker = tag.hasUUID("worker") ? tag.getUUID("worker") : null;
            Order order = new Order(tag.getUUID("workplace"), ItemStack.parseOptional(registries, tag.getCompound("requested")), worker, tag.getString("tool"));
            if (tag.hasUUID("porter")) {
                order.porter = tag.getUUID("porter");
                order.waiting = tag.getBoolean("waiting");
                order.delivering = tag.getBoolean("delivering");
                if (tag.contains("cargo")) {
                    order.cargo = ItemStack.parseOptional(registries, tag.getCompound("cargo"));
                }
            }
            orders.add(order);
        }
    }

    public final class Order {
        private final UUID workplace;
        private final ItemStack requested;
        private final UUID worker;
        private final String toolKey;
        private UUID porter;
        private boolean waiting;
        private boolean delivering;
        private ItemStack cargo = ItemStack.EMPTY;

        private Order(UUID workplace, ItemStack requested, UUID worker, String toolKey) {
            this.workplace = workplace;
            this.requested = requested;
            this.worker = worker;
            this.toolKey = toolKey;
        }

        public UUID workplace() {
            return workplace;
        }

        public UUID porter() {
            return porter;
        }

        public UUID worker() {
            return worker;
        }

        public boolean isTool() {
            return worker != null;
        }

        public boolean atWorkplace() {
            return isTool() ? delivering : !delivering;
        }

        public String toolKey() {
            return toolKey;
        }

        public ItemStack requested() {
            return requested;
        }

        public ItemStack cargo() {
            return cargo;
        }

        public boolean delivering() {
            return delivering;
        }

        public int remaining() {
            return requested.getCount() - cargo.getCount();
        }

        public void collected(ItemStack stack, int count) {
            cargo = stack.copyWithCount(cargo.getCount() + count);
            delivering = remaining() == 0;
            markDirty.run();
        }

        public void deliverPartial() {
            delivering = true;
            markDirty.run();
        }

        public void delivered(int count) {
            if (count <= 0) {
                return;
            }
            cargo.shrink(count);
            if (cargo.isEmpty()) {
                remove(this);
                return;
            }
            markDirty.run();
        }

        private void log(Villager villager, String reason) {
            ItemStack item = cargo.isEmpty() ? requested : cargo;
            VillagerActivityEvent.publish(villager, VillagerActivity.Type.OBSERVATION, "requisition", villager.level().getGameTime(),
                    Map.of(VillagerActivity.RESULT, reason, VillagerActivity.TARGET_NAME, item.getDescriptionId()));
        }

        private CompoundTag save(HolderLookup.Provider registries) {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("workplace", workplace);
            tag.put("requested", requested.save(registries));
            if (isTool()) {
                tag.putUUID("worker", worker);
                tag.putString("tool", toolKey);
            }
            if (porter != null) {
                tag.putUUID("porter", porter);
                tag.putBoolean("waiting", waiting);
                tag.putBoolean("delivering", delivering);
                if (!cargo.isEmpty()) {
                    tag.put("cargo", cargo.save(registries));
                }
            }
            return tag;
        }
    }
}
