package org.sosly.villagetale.helper;

import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ContainerHelperTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void aDoubleChestExposesBothInventoriesUnlessBlocked() {
        ServerLevel level = mock(ServerLevel.class);
        var chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
        BlockPos left = BlockPos.ZERO;
        BlockPos right = left.east();
        var first = new ChestBlockEntity(left, chest.setValue(ChestBlock.TYPE, ChestType.LEFT));
        var second = new ChestBlockEntity(right, chest.setValue(ChestBlock.TYPE, ChestType.RIGHT));
        when(level.getBlockState(left)).thenReturn(first.getBlockState());
        when(level.getBlockState(right)).thenReturn(second.getBlockState());
        when(level.getBlockState(left.above())).thenReturn(Blocks.AIR.defaultBlockState());
        when(level.getBlockState(right.above())).thenReturn(Blocks.AIR.defaultBlockState());
        when(level.getBlockEntity(left)).thenReturn(first);
        when(level.getBlockEntity(right)).thenReturn(second);
        first.setItem(0, new ItemStack(Items.COAL));
        second.setItem(0, new ItemStack(Items.WHEAT));
        assertTrue(ContainerHelper.hasMatchingItem(level, left, stack -> stack.is(Items.WHEAT)));
        assertTrue(ContainerHelper.hasMatchingItem(level, right, stack -> stack.is(Items.COAL)));
        when(level.getBlockState(right.above())).thenReturn(Blocks.STONE.defaultBlockState());
        assertTrue(ContainerHelper.getFirstMatchingItem(level, left, stack -> stack.is(Items.COAL)).isEmpty());
    }

    @Test
    void depositsOnlyUnreservedItemsEvenWhenCargoSpansSlotsAndSharesAnItemId() {
        ServerLevel level = mock(ServerLevel.class);
        var state = Blocks.BARREL.defaultBlockState();
        var barrel = new BarrelBlockEntity(BlockPos.ZERO, state);
        when(level.getBlockState(BlockPos.ZERO)).thenReturn(state);
        when(level.getBlockEntity(BlockPos.ZERO)).thenReturn(barrel);
        var cargo = new ItemStack(Items.WHEAT, 20);
        CustomData.update(DataComponents.CUSTOM_DATA, cargo, data -> data.putInt("batch", 1));
        var inventory = new SimpleContainer(cargo.copyWithCount(12), cargo.copyWithCount(10), new ItemStack(Items.WHEAT, 5));
        var surplus = Map.of(BuiltInRegistries.ITEM.getKey(Items.WHEAT), 7);
        var remaining = ContainerHelper.tryDepositFromInventory(level, BlockPos.ZERO, inventory, surplus, cargo, stack -> { });
        assertTrue(remaining.isEmpty());
        assertEquals(20, inventory.countItem(Items.WHEAT));
        assertEquals(7, barrel.countItem(Items.WHEAT));
        assertTrue(inventory.getItem(2).isEmpty());
        assertEquals(20, cargo.getCount());
    }

    @Test
    void depositLimitAppliesAcrossAllStacksOfTheSameItem() {
        ServerLevel level = mock(ServerLevel.class);
        var state = Blocks.BARREL.defaultBlockState();
        var barrel = new BarrelBlockEntity(BlockPos.ZERO, state);
        when(level.getBlockState(BlockPos.ZERO)).thenReturn(state);
        when(level.getBlockEntity(BlockPos.ZERO)).thenReturn(barrel);
        var inventory = new SimpleContainer(new ItemStack(Items.IRON_INGOT), new ItemStack(Items.IRON_INGOT, 4));
        var surplus = Map.of(BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT), 3);

        var remaining = ContainerHelper.tryDepositFromInventory(level, BlockPos.ZERO, inventory, surplus);

        assertTrue(remaining.isEmpty());
        assertEquals(3, barrel.countItem(Items.IRON_INGOT));
        assertEquals(2, inventory.countItem(Items.IRON_INGOT));
    }
}
