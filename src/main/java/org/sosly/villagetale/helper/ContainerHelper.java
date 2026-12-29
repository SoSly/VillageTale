package org.sosly.villagetale.helper;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.mojang.authlib.GameProfile;
import net.minecraftforge.common.util.FakePlayer;
import org.sosly.villagetale.entity.VillagerInventory;

public class ContainerHelper {

    private static Container getContainer(ServerLevel level, BlockPos containerPos) {
        BlockState blockState = level.getBlockState(containerPos);
        
        if (blockState.getBlock() instanceof ChestBlock chestBlock) {
            return ChestBlock.getContainer(chestBlock, blockState, level, containerPos, false);
        }
        
        BlockEntity blockEntity = level.getBlockEntity(containerPos);
        if (!(blockEntity instanceof Container container)) {
            return null;
        }
        
        return container;
    }

    public static void openContainer(ServerLevel level, BlockPos containerPos) {
        BlockEntity blockEntity = level.getBlockEntity(containerPos);
        if (!(blockEntity instanceof Container)) {
            return;
        }

        level.blockEvent(containerPos, level.getBlockState(containerPos).getBlock(), 1, 1);

        if (blockEntity instanceof RandomizableContainerBlockEntity container) {
            FakePlayer fakePlayer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "[VillageTale]"));
            container.startOpen(fakePlayer);
        }
    }

    public static void closeContainer(ServerLevel level, BlockPos containerPos) {
        // Don't call this method - containers auto-close when FakePlayer isn't in world
        // ContainerOpenersCounter.recheckOpeners() finds no real players and closes automatically
        BlockEntity blockEntity = level.getBlockEntity(containerPos);
        if (!(blockEntity instanceof Container)) {
            return;
        }

        level.blockEvent(containerPos, level.getBlockState(containerPos).getBlock(), 1, 0);

        if (blockEntity instanceof RandomizableContainerBlockEntity container) {
            FakePlayer fakePlayer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "[VillageTale]"));
            container.stopOpen(fakePlayer);
        }
    }

    public static int takeMatchingItem(ServerLevel level, BlockPos containerPos, Predicate<ItemStack> itemMatcher,
                                       int maxAmount, VillagerInventory inventory) {
        Container container = getContainer(level, containerPos);
        if (container == null) {
            return 0;
        }

        int taken = 0;
        for (int i = 0; i < container.getContainerSize() && taken < maxAmount; i++) {
            ItemStack stack = container.getItem(i);
            if (!stack.isEmpty() && itemMatcher.test(stack)) {
                taken += transferToVillager(container, i, maxAmount - taken, inventory);
            }
        }
        return taken;
    }

    public static ItemStack extractItemFromContainer(ServerLevel level, BlockPos containerPos, ItemStack targetItem) {
        Container container = getContainer(level, containerPos);
        if (container == null) {
            return ItemStack.EMPTY;
        }

        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (ItemStack.isSameItem(stack, targetItem)) {
                ItemStack extracted = stack.copy();
                extracted.setCount(Math.min(extracted.getCount(), targetItem.getCount()));
                stack.shrink(extracted.getCount());
                container.setChanged();
                return extracted;
            }
        }
        return ItemStack.EMPTY;
    }

    public static boolean hasMatchingItem(ServerLevel level, BlockPos containerPos, Predicate<ItemStack> itemMatcher) {
        Container container = getContainer(level, containerPos);
        if (container == null) {
            return false;
        }

        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (itemMatcher.test(stack)) {
                return true;
            }
        }
        return false;
    }

    public static ItemStack getFirstMatchingItem(ServerLevel level, BlockPos containerPos, Predicate<ItemStack> itemMatcher) {
        Container container = getContainer(level, containerPos);
        if (container == null) {
            return ItemStack.EMPTY;
        }

        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (!stack.isEmpty() && itemMatcher.test(stack)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    public static int depositItemToContainer(ServerLevel level, BlockPos containerPos, ItemStack itemToDeposit, int maxAmount) {
        Container container = getContainer(level, containerPos);
        if (container == null) {
            return 0;
        }

        int remainingToDeposit = Math.min(itemToDeposit.getCount(), maxAmount);
        int deposited = 0;

        for (int i = 0; i < container.getContainerSize() && remainingToDeposit > 0; i++) {
            ItemStack existingStack = container.getItem(i);

            if (existingStack.isEmpty()) {
                int maxStackSize = container.getMaxStackSize();
                int depositAmount = Math.min(remainingToDeposit, Math.min(itemToDeposit.getMaxStackSize(), maxStackSize));
                ItemStack newStack = itemToDeposit.copy();
                newStack.setCount(depositAmount);
                container.setItem(i, newStack);
                deposited += depositAmount;
                remainingToDeposit -= depositAmount;
                continue;
            }

            if (!ItemStack.isSameItemSameTags(existingStack, itemToDeposit)) {
                continue;
            }

            int spaceAvailable = existingStack.getMaxStackSize() - existingStack.getCount();
            int depositAmount = Math.min(remainingToDeposit, spaceAvailable);
            if (depositAmount <= 0) {
                continue;
            }

            existingStack.grow(depositAmount);
            deposited += depositAmount;
            remainingToDeposit -= depositAmount;
        }

        if (deposited > 0) {
            container.setChanged();
        }

        return deposited;
    }

    public static boolean hasAvailableSpace(ServerLevel level, BlockPos containerPos, ItemStack itemToCheck) {
        Container container = getContainer(level, containerPos);
        if (container == null) {
            return false;
        }

        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack existingStack = container.getItem(i);

            if (existingStack.isEmpty()) {
                return true;
            } else if (ItemStack.isSameItemSameTags(existingStack, itemToCheck)) {
                int spaceAvailable = existingStack.getMaxStackSize() - existingStack.getCount();
                if (spaceAvailable > 0) {
                    return true;
                }
            }
        }

        return false;
    }

    public static boolean hasAvailableSpace(ServerLevel level, BlockPos containerPos, Item item) {
        Container container = getContainer(level, containerPos);
        if (container == null) {
            return false;
        }

        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack existingStack = container.getItem(i);

            if (existingStack.isEmpty()) {
                return true;
            } else if (existingStack.is(item)) {
                int spaceAvailable = existingStack.getMaxStackSize() - existingStack.getCount();
                if (spaceAvailable > 0) {
                    return true;
                }
            }
        }

        return false;
    }

    public static Map<ResourceLocation, Integer> tryDepositFromInventory(
            ServerLevel level,
            BlockPos containerPos,
            Container inventory,
            Map<ResourceLocation, Integer> itemsToDeposit) {
        return tryDepositFromInventory(level, containerPos, inventory, itemsToDeposit, ItemStack.EMPTY, stack -> { });
    }

    public static Map<ResourceLocation, Integer> tryDepositFromInventory(
            ServerLevel level, BlockPos containerPos, Container inventory,
            Map<ResourceLocation, Integer> itemsToDeposit, ItemStack cargo, Consumer<ItemStack> onDeposit) {
        if (itemsToDeposit == null || itemsToDeposit.isEmpty()) {
            return new HashMap<>();
        }

        Map<ResourceLocation, Integer> remaining = new HashMap<>(itemsToDeposit);
        int reserved = cargo.getCount();

        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }

            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
            Integer wantedAmount = remaining.get(itemId);
            if (wantedAmount == null || wantedAmount <= 0) {
                continue;
            }

            int keep = reserved > 0 && ItemStack.isSameItemSameTags(stack, cargo) ? Math.min(stack.getCount(), reserved) : 0;
            reserved -= keep;
            int deposited = depositItemToContainer(level, containerPos, stack, Math.min(wantedAmount, stack.getCount() - keep));
            if (deposited <= 0) {
                continue;
            }

            onDeposit.accept(stack.copyWithCount(deposited));
            stack.shrink(deposited);
            int leftover = wantedAmount - deposited;

            if (leftover <= 0) {
                remaining.remove(itemId);
            } else {
                remaining.put(itemId, leftover);
            }
        }

        return remaining;
    }

    public static int placeItemInSlot(ServerLevel level, BlockPos containerPos, int slot, ItemStack item) {
        Container container = getContainer(level, containerPos);
        if (container == null) {
            return 0;
        }

        if (slot < 0 || slot >= container.getContainerSize()) {
            return 0;
        }

        ItemStack existingStack = container.getItem(slot);
        if (!existingStack.isEmpty()) {
            if (!ItemStack.isSameItemSameTags(existingStack, item)) {
                return 0;
            }

            int spaceAvailable = existingStack.getMaxStackSize() - existingStack.getCount();
            if (spaceAvailable <= 0) {
                return 0;
            }

            int toAdd = Math.min(item.getCount(), spaceAvailable);
            existingStack.grow(toAdd);
            container.setChanged();
            return toAdd;
        }

        int toPlace = Math.min(item.getCount(), item.getMaxStackSize());
        ItemStack placedStack = item.copy();
        placedStack.setCount(toPlace);
        container.setItem(slot, placedStack);
        container.setChanged();
        return toPlace;
    }

    public static int takeFromSlot(ServerLevel level, BlockPos containerPos, int slot, VillagerInventory inventory) {
        Container container = getContainer(level, containerPos);
        if (container == null || slot < 0 || slot >= container.getContainerSize()) {
            return 0;
        }
        return transferToVillager(container, slot, Integer.MAX_VALUE, inventory);
    }

    private static int transferToVillager(Container source, int slot, int maxAmount, VillagerInventory inventory) {
        ItemStack stack = source.getItem(slot);
        if (stack.isEmpty() || maxAmount <= 0 || !inventory.canAddItem(stack)) {
            return 0;
        }

        int amount = Math.min(stack.getCount(), maxAmount);
        ItemStack remaining = inventory.addItem(stack.copyWithCount(amount));
        int transferred = amount - remaining.getCount();
        source.removeItem(slot, transferred);
        source.setChanged();
        return transferred;
    }

    public static boolean hasItemInSlot(ServerLevel level, BlockPos containerPos, int slot) {
        Container container = getContainer(level, containerPos);
        if (container == null) {
            return false;
        }

        if (slot < 0 || slot >= container.getContainerSize()) {
            return false;
        }

        ItemStack stack = container.getItem(slot);
        return !stack.isEmpty();
    }

}
