package org.sosly.villagetale.entity.ai.sensor;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.data.Production.Demand;
import org.sosly.villagetale.entity.ai.ButcherProducts;
import org.sosly.villagetale.entity.ai.CraftingTest;
import org.sosly.villagetale.entity.ai.GatheringOrder;
import org.sosly.villagetale.entity.ai.behavior.ShearAnimal;
import org.sosly.villagetale.helper.TreeHelper;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.type.Pen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.sosly.villagetale.entity.ai.GatheringOrder.item;

class GatheringTest extends CraftingTest {
    @Test
    void onlyRipePrimaryCropsCompeteForDemand() {
        BlockPos wheat = BlockPos.ZERO;
        BlockPos beet = wheat.east();
        BlockPos potato = wheat.west();
        BlockPos carrot = wheat.north();
        when(level.getBlockState(wheat.above())).thenReturn(((CropBlock) Blocks.WHEAT).getStateForAge(7));
        when(level.getBlockState(beet.above())).thenReturn(((CropBlock) Blocks.BEETROOTS).getStateForAge(3));
        when(level.getBlockState(potato.above())).thenReturn(((CropBlock) Blocks.POTATOES).getStateForAge(7));
        when(level.getBlockState(carrot.above())).thenReturn(Blocks.CARROTS.defaultBlockState());
        var field = List.of(wheat, beet, potato, carrot);
        assertEquals(List.of(wheat, beet, potato), IsFarmland.harvestable(level, field, production));
        production.add(Map.of(item(Items.WHEAT), 0, item(Items.WHEAT_SEEDS), 5, item(Items.CARROT), 10, item(Items.BEETROOT), 1));
        assertEquals(List.of(beet), IsFarmland.harvestable(level, field, production));
        UUID other = UUID.randomUUID();
        production.claim(item(Items.BEETROOT), other, 1, 0);
        assertEquals(List.of(potato), IsFarmland.harvestable(level, field, production));
        production.releaseAll(other);
        assertEquals(List.of(beet), IsFarmland.harvestable(level, field, production));
    }

    @Test
    void herderComparesColorsWithOtherEligibleActivities() {
        var red = ShearAnimal.getWoolItem(DyeColor.RED);
        var white = ShearAnimal.getWoolItem(DyeColor.WHITE);
        var jobs = List.of(Items.MILK_BUCKET, Items.FEATHER, white, red);
        production.add(Map.of(item(Items.RED_WOOL), 2, item(Items.WHITE_WOOL), 0, item(Items.MILK_BUCKET), 1));
        assertEquals(List.of(Items.MILK_BUCKET, red), GatheringOrder.preferred(jobs, GatheringOrder::item, production, 0));
        assertEquals(List.of(Items.FEATHER), GatheringOrder.preferred(List.of(white, Items.FEATHER), GatheringOrder::item, production, 0));
        assertTrue(GatheringOrder.preferred(List.of(white), GatheringOrder::item, production, 0).isEmpty());
    }

    @Test
    void foresterPrefersNeededLogsUnlessAnotherWorkerHasTheTree() {
        double radius = CommonConfig.scanRadius;
        try {
            CommonConfig.scanRadius = 3;
            BlockPos oak = BlockPos.ZERO;
            BlockPos birch = oak.east(3);
            ItemStack axe = new ItemStack(Items.IRON_AXE);
            when(workplace.containsPosition(any())).thenReturn(true);
            when(level.getBlockState(any())).thenReturn(Blocks.AIR.defaultBlockState());
            tree(oak, Blocks.OAK_LOG);
            tree(birch, Blocks.BIRCH_LOG);
            assertEquals(oak, TreeHelper.findNearestTree(level, oak, workplace, axe, production).orElseThrow().getBase());
            production.add(Map.of(item(Items.BIRCH_LOG), 1));
            assertEquals(birch, TreeHelper.findNearestTree(level, oak, workplace, axe, production).orElseThrow().getBase());
            when(workplace.getActiveClaims(0, Optional.empty())).thenReturn(Map.of(birch, UUID.randomUUID()));
            assertEquals(oak, TreeHelper.findNearestTree(level, oak, workplace, axe, production).orElseThrow().getBase());
            production.add(Map.of(item(Items.OAK_LOG), 0));
            assertTrue(TreeHelper.findNearestTree(level, oak, workplace, axe, production).isEmpty());
        } finally {
            CommonConfig.scanRadius = radius;
        }
    }

    private void tree(BlockPos base, Block block) {
        BlockState log = mock(BlockState.class);
        when(log.is(BlockTags.LOGS)).thenReturn(true);
        when(log.getBlock()).thenReturn(block);
        BlockState leaves = mock(BlockState.class);
        when(leaves.is(BlockTags.LEAVES)).thenReturn(true);
        when(level.getBlockState(base)).thenReturn(log);
        when(level.getBlockState(base.above())).thenReturn(leaves);
    }

    @Test
    void butcherPrefersDemandButStillCullsExcessWhenTargetsAreSatisfied() {
        Zone pen = new Zone(null, UUID.randomUUID(), null, 1, new Box(new AABB(0, 0, 0, 10, 4, 2)), new Pen());
        pen.setEntityTypeFilter(Set.of(EntityType.getKey(EntityType.COW)));
        when(workplace.getEntityTypeFilter()).thenReturn(pen.getEntityTypeFilter());
        Animal first = cow();
        Animal needed = cow();
        Animal calf = cow();
        when(calf.isBaby()).thenReturn(true);
        when(level.getEntitiesOfClass(eq(Animal.class), eq(pen.getShape().getBounds()), any())).thenReturn(List.of(first, calf, needed));
        ButcherProducts products = mock(ButcherProducts.class);
        when(products.needed(calf)).thenReturn(Map.of(item(Items.BEEF), 1));
        assertNull(IsEntityInPen.select(level, villager, pen, workplace, products));
        when(products.needed(needed)).thenReturn(Map.of(item(Items.BEEF), 1));
        assertEquals(needed, IsEntityInPen.select(level, villager, pen, workplace, products));
        pen.setConfiguration(Pen.CULLING_LIMIT, 2);
        assertEquals(needed, IsEntityInPen.select(level, villager, pen, workplace, products));
        when(products.needed(needed)).thenReturn(Map.of());
        assertEquals(first, IsEntityInPen.select(level, villager, pen, workplace, products));
    }

    private Animal cow() {
        Animal cow = mock(Animal.class);
        doReturn(EntityType.COW).when(cow).getType();
        when(cow.getUUID()).thenReturn(UUID.randomUUID());
        when(cow.blockPosition()).thenReturn(BlockPos.ZERO);
        return cow;
    }

    @Test
    void claimReservesAllLogsAndNeverLeaksPartialOrUnlimitedClaims() {
        var oak = item(Items.OAK_LOG);
        var birch = item(Items.BIRCH_LOG);
        try (var villages = mockStatic(VillagesHelper.class)) {
            villages.when(() -> VillagesHelper.getVillageCapability(level, villageId)).thenReturn(village);
            assertTrue(GatheringOrder.claim(level, villager, oak));
            assertFalse(production.hasClaim(oak, villagerId, 0));
            production.add(Map.of(oak, 6, birch, 0));
            assertFalse(GatheringOrder.claim(level, villager, Map.of(oak, 7, birch, 1)));
            assertFalse(production.hasClaim(oak, villagerId, 0));
            assertTrue(GatheringOrder.claim(level, villager, Map.of(oak, 7)));
            assertEquals(Demand.SATISFIED, production.demand(oak, 0));
            GatheringOrder.cancel(villager);
            assertEquals(Demand.NEEDED, production.demand(oak, 0));
        }
    }
}
