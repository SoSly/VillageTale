package org.sosly.villagetale.helper;

import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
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
