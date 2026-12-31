package org.sosly.villagetale.entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class VillagerInventory implements Container {
    private static final int BASE_GENERAL_SLOTS = 2;

    private final List<ItemStack> general = new ArrayList<>();
    private final Supplier<ItemStack> mainHand;
    private final Consumer<ItemStack> setMainHand;

    VillagerInventory(Supplier<ItemStack> mainHand, Consumer<ItemStack> setMainHand) {
        this.mainHand = mainHand;
        this.setMainHand = setMainHand;
    }

    void resize(int physique, int inventoryScale, Consumer<ItemStack> drop) {
        int slots = BASE_GENERAL_SLOTS + physique / inventoryScale;
        for (int slot = slots; slot < general.size(); slot++) {
            ItemStack stack = general.get(slot);
            if (!stack.isEmpty()) {
                drop.accept(stack);
            }
        }
        if (slots < general.size()) {
            general.subList(slots, general.size()).clear();
        } else if (slots > general.size()) {
            general.addAll(Collections.nCopies(slots - general.size(), ItemStack.EMPTY));
        }
    }

    ListTag saveGeneralSlots(HolderLookup.Provider registries) {
        ListTag items = new ListTag();
        for (int slot = 0; slot < general.size(); slot++) {
            ItemStack stack = general.get(slot);
            if (!stack.isEmpty()) {
                CompoundTag item = (CompoundTag) stack.save(registries);
                item.putByte("Slot", (byte) slot);
                items.add(item);
            }
        }
        return items;
    }

    void loadGeneralSlots(HolderLookup.Provider registries, ListTag items, int physique, int inventoryScale, Consumer<ItemStack> drop) {
        general.clear();
        resize(physique, inventoryScale, drop);
        for (int index = 0; index < items.size(); index++) {
            CompoundTag item = items.getCompound(index);
            int slot = item.getByte("Slot");
            ItemStack stack = ItemStack.parseOptional(registries, item);
            if (slot < 0 || stack.isEmpty()) {
                continue;
            }
            if (slot < general.size()) {
                general.set(slot, stack);
            } else {
                drop.accept(stack);
            }
        }
    }

    boolean equip(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        ItemStack held = mainHand.get();
        if (stack == held) {
            return true;
        }
        for (int slot = 0; slot < general.size(); slot++) {
            if (stack == general.get(slot)) {
                general.set(slot, held);
                setMainHand.accept(stack);
                return true;
            }
        }
        return false;
    }

    public boolean canAddItem(ItemStack stack) {
        return !stack.isEmpty() && hasAnyMatching(existing -> roomFor(existing, stack) > 0);
    }

    public ItemStack addItem(ItemStack stack) {
        ItemStack remaining = stack.copy();
        for (int slot = 0; slot < general.size() && !remaining.isEmpty(); slot++) {
            if (!general.get(slot).isEmpty()) {
                addToSlot(slot, remaining);
            }
        }
        for (int slot = 0; slot < general.size() && !remaining.isEmpty(); slot++) {
            if (general.get(slot).isEmpty()) {
                addToSlot(slot, remaining);
            }
        }
        if (!remaining.isEmpty()) {
            addToSlot(general.size(), remaining);
        }
        return remaining;
    }

    private void addToSlot(int slot, ItemStack remaining) {
        ItemStack existing = getItem(slot);
        int amount = Math.min(remaining.getCount(), roomFor(existing, remaining));
        if (amount <= 0) {
            return;
        }
        if (existing.isEmpty()) {
            setItem(slot, remaining.split(amount));
        } else {
            existing.grow(amount);
            remaining.shrink(amount);
        }
    }

    private int roomFor(ItemStack existing, ItemStack incoming) {
        if (existing.isEmpty()) {
            return Math.min(getMaxStackSize(), incoming.getMaxStackSize());
        }
        if (!ItemStack.isSameItemSameComponents(existing, incoming)) {
            return 0;
        }
        return Math.min(getMaxStackSize(), existing.getMaxStackSize()) - existing.getCount();
    }

    public int getGeneralSlotCount() {
        return general.size();
    }

    @Override
    public int getContainerSize() {
        return getGeneralSlotCount() + 1;
    }

    @Override
    public boolean isEmpty() {
        return !hasAnyMatching(stack -> !stack.isEmpty());
    }

    @Override
    public ItemStack getItem(int slot) {
        if (slot == general.size()) {
            return mainHand.get();
        }
        return slot >= 0 && slot < general.size() ? general.get(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack stack = getItem(slot);
        if (stack.isEmpty() || amount <= 0) {
            return ItemStack.EMPTY;
        }
        if (amount >= stack.getCount()) {
            return removeItemNoUpdate(slot);
        }
        return stack.split(amount);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack stack = getItem(slot);
        setItem(slot, ItemStack.EMPTY);
        return stack;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot == general.size()) {
            setMainHand.accept(stack);
        } else if (slot >= 0 && slot < general.size()) {
            general.set(slot, stack);
        }
    }

    @Override
    public void setChanged() {
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void clearContent() {
        Collections.fill(general, ItemStack.EMPTY);
        setMainHand.accept(ItemStack.EMPTY);
    }
}
