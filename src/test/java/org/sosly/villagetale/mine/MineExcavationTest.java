package org.sosly.villagetale.mine;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.VillagerInventory;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.type.MineEntrance;
import org.sosly.villagetale.zone.type.Mineshaft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MineExcavationTest {
    private static StructureTemplate chamber;
    private static StructureTemplate stairs;
    private final MineAccessTest.Terrain terrain = new MineAccessTest.Terrain();
    private final ServerLevel level = mock(ServerLevel.class);
    private final Villager worker = mock(Villager.class);
    private final VillagerInventory inventory = mock(VillagerInventory.class);
    private final double interactionDistance = CommonConfig.interactionDistance;

    @BeforeAll
    static void bootstrap() throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        chamber = MineLayoutTest.load(Mineshaft.STANDARD);
        stairs = MineLayoutTest.load(MineLayout.STAIRS);
    }

    @BeforeEach
    void setUp() {
        CommonConfig.interactionDistance = 4.5;
        when(level.getBlockState(any())).thenAnswer(call -> terrain.getBlockState(call.getArgument(0)));
        when(level.clip(any())).thenAnswer(call -> terrain.clip(call.getArgument(0)));
        when(level.isUnobstructed(any(), any(), any(CollisionContext.class))).thenReturn(true);
        when(worker.getEyeHeight()).thenReturn(1.66F);
        when(worker.getMainHandItem()).thenReturn(ItemStack.EMPTY);
        when(worker.getInventory()).thenReturn(inventory);
        ItemStack pickaxe = mock(ItemStack.class);
        when(pickaxe.is(ItemTags.PICKAXES)).thenReturn(true);
        when(pickaxe.isCorrectToolForDrops(any())).thenReturn(true);
        when(inventory.getContainerSize()).thenReturn(3);
        when(inventory.getItem(0)).thenReturn(pickaxe);
        when(inventory.getItem(1)).thenReturn(new ItemStack(Items.SPRUCE_STAIRS));
        when(inventory.getItem(2)).thenReturn(new ItemStack(Items.SPRUCE_PLANKS));
    }

    @AfterEach
    void restoreDistance() {
        CommonConfig.interactionDistance = interactionDistance;
    }

    @Test
    void completesStepsClearanceAndWalkwayBeforeOpeningTheRoom() {
        MineWork work = work(Direction.WEST, true, 0);
        BlockPos landing = work.layout().landing();
        terrain.blocks.put(landing, Blocks.STONE.defaultBlockState());
        work.plan().positions().forEach(pos -> terrain.blocks.put(pos, Blocks.STONE.defaultBlockState()));
        when(worker.getOnPos()).thenReturn(landing);
        BlockPos top = landing.west();
        BlockPos bottom = top.west(4).below(4);
        var footprint = MineLayout.staircase(stairs, top, Direction.WEST);
        Set<BlockPos> remaining = new HashSet<>();
        footprint.positions().forEach(remaining::add);
        remaining.add(bottom.below());
        while (!remaining.isEmpty()) {
            MineTarget target = MineTarget.select(work, worker);
            BlockPos pos = target.pos();
            assertNotNull(pos, () -> "Stalled with " + remaining);
            assertTrue(remaining.contains(pos), pos::toString);
            BlockState expected = work.plan().expected(pos);
            BlockState result = terrain.getBlockState(pos).isAir() ? expected : Blocks.AIR.defaultBlockState();
            terrain.blocks.put(pos, result);
            if (result == expected) {
                remaining.remove(pos);
            }
            when(worker.getOnPos()).thenReturn(target.approach().below());
        }
        assertTrue(work.layout().unfinishedStairs(level).isEmpty());
        assertEquals(Blocks.SPRUCE_PLANKS.defaultBlockState(), terrain.getBlockState(bottom.below()));
        assertNotNull(MineTarget.select(work, worker).pos());
    }

    @Test
    void requestsMissingStairSuppliesBeforeDiggingAndResumesWhenStocked() {
        MineWork work = work(Direction.NORTH, true, 0);
        BlockPos landing = work.layout().landing();
        BlockPos top = landing.north();
        terrain.blocks.put(landing, Blocks.STONE.defaultBlockState());
        terrain.blocks.put(top, Blocks.STONE.defaultBlockState());
        when(worker.getOnPos()).thenReturn(landing);
        when(inventory.getItem(1)).thenReturn(ItemStack.EMPTY);
        MineTarget missing = MineTarget.select(work, worker);
        assertNull(missing.pos());
        assertTrue(missing.missingSupply().getMatcher().test(new ItemStack(Items.SPRUCE_STAIRS)));
        when(inventory.getItem(1)).thenReturn(new ItemStack(Items.SPRUCE_STAIRS));
        when(inventory.getItem(2)).thenReturn(new ItemStack(Items.BREAD));
        assertEquals(top, MineTarget.select(work, worker).pos());

        BlockPos bottom = top.north(4).below(4);
        work.plan().positions().forEach(pos -> terrain.blocks.put(pos, work.plan().expected(pos)));
        terrain.blocks.remove(bottom);
        terrain.blocks.remove(bottom.below());
        MineTarget support = MineTarget.select(work, worker);
        assertNull(support.pos());
        assertTrue(support.missingSupply().getMatcher().test(new ItemStack(Items.SPRUCE_PLANKS)));
        when(inventory.getItem(1)).thenReturn(new ItemStack(Items.SPRUCE_PLANKS));
        assertEquals(bottom.below(), MineTarget.select(work, worker).pos());
        terrain.blocks.put(bottom.below(), Blocks.SPRUCE_PLANKS.defaultBlockState());
        assertTrue(MineTarget.select(work, worker).missingSupply().getMatcher().test(new ItemStack(Items.SPRUCE_STAIRS)));
    }

    @Test
    void resumedDescentCannotSkipBlockedIncomingClearanceForRoomWork() {
        MineWork work = work(Direction.EAST, true, 1);
        BlockPos landing = work.layout().landing();
        BlockPos top = landing.east();
        BlockPos clearance = top.east(2).below();
        BlockPos room = clearance.north();
        terrain.blocks.put(landing, Blocks.SPRUCE_PLANKS.defaultBlockState());
        terrain.blocks.put(top, Blocks.SPRUCE_STAIRS.defaultBlockState());
        work.plan().positions().forEach(pos -> terrain.blocks.put(pos, work.plan().expected(pos)));
        terrain.blocks.put(room, Blocks.STONE.defaultBlockState());
        terrain.blocks.put(clearance, Blocks.BEDROCK.defaultBlockState());
        when(worker.getOnPos()).thenReturn(landing);
        assertFalse(work.layout().unfinishedStairs(level).isEmpty());
        assertNull(MineTarget.select(work, worker).pos());
        terrain.blocks.put(clearance, Blocks.STONE.defaultBlockState());
        assertEquals(clearance, MineTarget.select(work, worker).pos());
        terrain.blocks.remove(clearance);
        assertEquals(room, MineTarget.select(work, worker).pos());
    }

    @Test
    void leavesThePostBaseVisibleUntilItIsBuilt() {
        MineWork work = work(Direction.WEST, true, 0);
        BlockPos landing = work.layout().landing();
        BlockPos base = new BlockPos(3, 0, 3);
        terrain.blocks.put(landing, Blocks.STONE.defaultBlockState());
        work.plan().positions().forEach(pos -> terrain.blocks.put(pos, work.plan().expected(pos)));
        terrain.blocks.put(base, Blocks.STONE.defaultBlockState());
        terrain.blocks.remove(base.above());
        when(worker.getOnPos()).thenReturn(landing);
        assertEquals(base, MineTarget.select(work, worker).pos());
        terrain.blocks.put(base, work.plan().expected(base));
        assertEquals(base.above(), MineTarget.select(work, worker).pos());
    }

    @Test
    void horizontalWorkStartsAtTheConnectingDoorEvenWhenTheMinerIsAcrossTheRoom() {
        for (Direction travel : MineEntrance.DIRECTIONS) {
            MineWork work = work(travel, false, 1);
            BlockPos landing = work.layout().landing();
            BlockPos near = landing.relative(travel).above();
            BlockPos far = near.relative(travel, 13);
            terrain.blocks.clear();
            terrain.blocks.put(landing, Blocks.SPRUCE_PLANKS.defaultBlockState());
            work.plan().positions().forEach(pos -> terrain.blocks.put(pos, work.plan().expected(pos)));
            terrain.blocks.put(near, Blocks.STONE.defaultBlockState());
            terrain.blocks.put(far, Blocks.STONE.defaultBlockState());
            when(worker.getOnPos()).thenReturn(far.relative(travel).below());
            assertEquals(near, MineTarget.select(work, worker).pos());
            terrain.blocks.remove(near);
            assertEquals(far, MineTarget.select(work, worker).pos());
        }
    }

    private MineWork work(Direction travel, boolean descending, int sequence) {
        Mineshaft shaft = new Mineshaft(UUID.randomUUID(), UUID.randomUUID(), sequence, travel, descending);
        var bounds = MineLayout.bounds(BlockPos.ZERO);
        Zone zone = new Zone(null, UUID.randomUUID(), null, 0, new Box(bounds), shaft);
        MineLayout layout = new MineLayout(chamber, stairs, zone, "spruce");
        return new MineWork(level, zone, layout, new MineAccess(terrain, bounds, layout.landing()));
    }
}
