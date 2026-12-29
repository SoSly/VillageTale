package org.sosly.villagetale.mine;

import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.VillagerInventory;
import org.sosly.villagetale.structure.StructurePlan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MineTargetTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void placesWalkwayBeforeCoveringItWithTheBottomStair() {
        MineLayout layout = mock(MineLayout.class);
        StructurePlan plan = mock(StructurePlan.class);
        ServerLevel level = mock(ServerLevel.class);
        MineWork work = new MineWork(level, null, layout, null);
        BlockPos floor = BlockPos.ZERO;
        BlockState stair = Blocks.OAK_STAIRS.defaultBlockState();
        when(layout.plan()).thenReturn(plan);
        when(plan.expected(floor)).thenReturn(Blocks.OAK_PLANKS.defaultBlockState());
        when(level.isUnobstructed(eq(stair), eq(floor.above()), any(CollisionContext.class))).thenReturn(true);
        when(level.getBlockState(floor)).thenReturn(Blocks.STONE.defaultBlockState());
        assertFalse(work.canChange(floor.above(), Blocks.AIR.defaultBlockState(), stair));
        when(level.getBlockState(floor)).thenReturn(Blocks.OAK_PLANKS.defaultBlockState());
        assertTrue(work.canChange(floor.above(), Blocks.AIR.defaultBlockState(), stair));
    }

    @Test
    void skipsOreUntilOtherWorkIsDoneAndRequestsOnlyACapablePickaxe() {
        Villager worker = mock(Villager.class);
        VillagerInventory inventory = mock(VillagerInventory.class);
        when(worker.getInventory()).thenReturn(inventory);
        when(inventory.getContainerSize()).thenReturn(1);
        ItemStack weak = mock(ItemStack.class);
        when(inventory.getItem(0)).thenReturn(weak);
        when(weak.is(ItemTags.PICKAXES)).thenReturn(true);
        BlockState ore = Blocks.DIAMOND_ORE.defaultBlockState();
        BlockPos first = BlockPos.ZERO.west();
        BlockPos second = BlockPos.ZERO.above(4);
        MineWork work = mock(MineWork.class);
        MineAccess access = mock(MineAccess.class);
        MineLayout layout = mock(MineLayout.class);
        when(work.layout()).thenReturn(layout);
        when(layout.chamberOrder()).thenReturn(List.of(first, second));
        StructurePlan plan = mock(StructurePlan.class);
        ServerLevel level = mock(ServerLevel.class);
        when(work.level()).thenReturn(level);
        when(work.access()).thenReturn(access);
        when(work.plan()).thenReturn(plan);
        when(work.feet(worker)).thenReturn(BlockPos.ZERO);
        when(access.approaches(BlockPos.ZERO)).thenReturn(List.of(BlockPos.ZERO));
        when(access.safeAfter(any(), any(), any())).thenReturn(true);
        when(work.canChange(any(), any(), any())).thenReturn(true);
        when(work.visible(any(), any(), any())).thenReturn(true);
        when(work.tool(any(), any())).thenCallRealMethod();
        when(plan.expected(first)).thenReturn(Blocks.AIR.defaultBlockState());
        when(plan.expected(second)).thenReturn(Blocks.AIR.defaultBlockState());
        when(level.getBlockState(first)).thenReturn(ore);
        when(level.getBlockState(second)).thenReturn(Blocks.DIRT.defaultBlockState());
        assertEquals(second, MineTarget.select(work, worker).pos());
        when(level.getBlockState(second)).thenReturn(Blocks.AIR.defaultBlockState());
        MineTarget blocked = MineTarget.select(work, worker);
        assertNull(blocked.pos());
        assertEquals(ore, blocked.missingToolFor());
        var request = MineWork.pickaxeFor(blocked.missingToolFor());
        assertFalse(request.test(weak));
        ItemStack better = mock(ItemStack.class);
        when(better.isCorrectToolForDrops(ore)).thenReturn(true);
        assertFalse(request.test(better));
        when(better.is(ItemTags.PICKAXES)).thenReturn(true);
        assertTrue(request.test(better));
        when(inventory.getItem(0)).thenReturn(better);
        assertEquals(first, MineTarget.select(work, worker).pos());
    }
}
