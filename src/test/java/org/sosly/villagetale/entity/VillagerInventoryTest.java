package org.sosly.villagetale.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.helper.ContainerHelper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VillagerInventoryTest {
    private ItemStack mainHand = ItemStack.EMPTY;
    private final VillagerInventory inventory = new VillagerInventory(() -> mainHand, stack -> mainHand = stack);
    private final List<ItemStack> drops = new ArrayList<>();

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void defaultScaleAppliesAcrossTheFullPhysiqueRange() {
        int[] slots = {3, 3, 4, 4, 4, 5, 5, 5, 6, 6, 6, 7, 7, 7, 8, 8, 8, 9, 9, 9};
        for (int physique = 1; physique <= slots.length; physique++) {
            inventory.resize(physique, 3, drops::add);
            assertEquals(slots[physique - 1], inventory.getContainerSize(), "Physique " + physique);
        }
        inventory.resize(20, 1, drops::add);
        assertEquals(23, inventory.getContainerSize());
        assertTrue(drops.isEmpty());
    }

    @Test
    void doesNotUseMainHandUntilGeneralSlotsAreFull() {
        inventory.resize(2, 3, drops::add);
        mainHand = new ItemStack(Items.WHEAT, 5);
        inventory.addItem(new ItemStack(Items.WHEAT, 63));
        assertEquals(5, mainHand.getCount());
        assertEquals(63, inventory.getItem(0).getCount());
        ItemStack remainder = inventory.addItem(new ItemStack(Items.WHEAT, 64));
        assertTrue(remainder.isEmpty());
        assertEquals(64, inventory.getItem(0).getCount());
        assertEquals(63, inventory.getItem(1).getCount());
        inventory.addItem(new ItemStack(Items.WHEAT, 2));
        assertEquals(6, mainHand.getCount());
        assertTrue(drops.isEmpty());
    }

    @Test
    void aFreshRecruitCanCarryThreeDistinctStacksButNotAFourth() {
        inventory.resize(1, 3, drops::add);
        assertTrue(inventory.addItem(new ItemStack(Items.WOODEN_HOE)).isEmpty());
        assertTrue(inventory.addItem(new ItemStack(Items.WHEAT_SEEDS)).isEmpty());
        assertTrue(inventory.addItem(new ItemStack(Items.WHEAT)).isEmpty());
        assertEquals(2, inventory.getGeneralSlotCount());
        assertTrue(mainHand.is(Items.WHEAT));
        assertFalse(inventory.canAddItem(new ItemStack(Items.BREAD)));
        assertTrue(inventory.addItem(new ItemStack(Items.BREAD)).is(Items.BREAD));
    }

    @Test
    void storageTransfersOnlyMoveWhatCanBeCarriedAndCanDepositFromMainHand() {
        inventory.resize(1, 3, drops::add);
        BlockPos pos = BlockPos.ZERO;
        BarrelBlockEntity barrel = new BarrelBlockEntity(pos, Blocks.BARREL.defaultBlockState());
        ServerLevel level = mock(ServerLevel.class);
        when(level.getBlockState(pos)).thenReturn(barrel.getBlockState());
        when(level.getBlockEntity(pos)).thenReturn(barrel);
        barrel.setItem(0, new ItemStack(Items.WHEAT, 12));
        barrel.setItem(1, new ItemStack(Items.COAL, 3));
        inventory.setItem(0, new ItemStack(Items.WOODEN_HOE));
        inventory.setItem(1, new ItemStack(Items.WHEAT_SEEDS));
        mainHand = new ItemStack(Items.WHEAT, 60);

        int taken = ContainerHelper.takeMatchingItem(level, pos, stack -> stack.is(Items.WHEAT), 10, inventory);
        assertEquals(4, taken);
        assertEquals(64, mainHand.getCount());
        assertEquals(8, barrel.getItem(0).getCount());
        assertEquals(0, ContainerHelper.takeFromSlot(level, pos, 1, inventory));
        assertEquals(3, barrel.getItem(1).getCount());

        var remaining = ContainerHelper.tryDepositFromInventory(level, pos, inventory,
            Map.of(BuiltInRegistries.ITEM.getKey(Items.WHEAT), 64));
        assertTrue(remaining.isEmpty());
        assertTrue(mainHand.isEmpty());
        assertEquals(72, barrel.countItem(Items.WHEAT));
        assertEquals(3, ContainerHelper.takeFromSlot(level, pos, 1, inventory));
        assertTrue(barrel.getItem(1).isEmpty());
        assertTrue(mainHand.is(Items.COAL));
    }

    @Test
    void equipSwapsWithTheExactCarriedStack() {
        inventory.resize(3, 3, drops::add);
        ItemStack tool = new ItemStack(Items.WOODEN_HOE);
        ItemStack wheat = new ItemStack(Items.WHEAT, 16);
        inventory.setItem(0, tool);
        mainHand = wheat;
        assertFalse(inventory.equip(tool.copy()));
        assertTrue(inventory.equip(tool));
        assertTrue(inventory.equip(tool));
        assertSame(tool, mainHand);
        assertSame(wheat, inventory.getItem(0));
    }

    @Test
    void shrinkDropsRemovedStacksAsIsWithoutRepacking() {
        inventory.resize(9, 3, drops::add);
        mainHand = new ItemStack(Items.WHEAT, 10);
        ItemStack overflow = new ItemStack(Items.WHEAT, 20);
        inventory.setItem(1, new ItemStack(Items.WOODEN_HOE));
        inventory.setItem(2, overflow);
        inventory.resize(9, 10, drops::add);
        inventory.resize(9, 10, drops::add);
        assertEquals(List.of(overflow), drops);
        assertEquals(20, overflow.getCount());
        assertEquals(10, mainHand.getCount());
        assertTrue(inventory.getItem(0).isEmpty());
        assertTrue(inventory.getItem(1).is(Items.WOODEN_HOE));
        assertEquals(3, inventory.getContainerSize());
    }

    @Test
    void saveAndLoadPreserveSlotPositionsAndDropOutOfRangeStacks() {
        inventory.resize(9, 3, drops::add);
        inventory.setItem(1, new ItemStack(Items.WHEAT, 8));
        inventory.setItem(4, new ItemStack(Items.BREAD, 2));
        mainHand = new ItemStack(Items.WOODEN_HOE);
        ListTag saved = inventory.saveGeneralSlots(RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        inventory.loadGeneralSlots(RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY), saved, 6, 3, drops::add);
        assertTrue(inventory.getItem(0).isEmpty());
        assertTrue(inventory.getItem(1).is(Items.WHEAT));
        assertEquals(8, inventory.getItem(1).getCount());
        assertTrue(inventory.getItem(4).is(Items.WOODEN_HOE));
        assertEquals(1, drops.size());
        assertTrue(drops.get(0).is(Items.BREAD));
        assertEquals(2, drops.get(0).getCount());
    }
}
