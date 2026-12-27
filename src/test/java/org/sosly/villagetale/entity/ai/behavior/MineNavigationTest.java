package org.sosly.villagetale.entity.ai.behavior;

import java.util.List;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.mine.MineLayout;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.type.MineEntrance;
import org.sosly.villagetale.zone.type.Mineshaft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.sosly.villagetale.entity.ai.behavior.GoToAssignedStructure.waypoint;

class MineNavigationTest {
    private final BlockGetter level = mock(BlockGetter.class);
    private final UUID entrance = UUID.randomUUID();
    private final IVillageZone first = room(BlockPos.ZERO, entrance, 0, Direction.WEST, true);
    private final IVillageZone lower = room(BlockPos.ZERO.below(5), first.getUUID(), 1, Direction.NORTH, true);
    private final IVillageZone east = room(BlockPos.ZERO.below(5).east(16), lower.getUUID(), 2, Direction.EAST, false);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void descendsFromTheEntranceBeforeCrossingTheFirstRoom() {
        BlockPos storage = new BlockPos(20, 6, 10);
        BlockPos task = new BlockPos(8, 1, 8);
        for (Direction direction : MineEntrance.DIRECTIONS) {
            IVillageZone room = room(BlockPos.ZERO, entrance, 0, direction, true);
            List<IVillageZone> zones = List.of(room);
            BlockPos top = stairs(direction, MineLayout.HEIGHT);
            BlockPos bottom = top.relative(direction, MineLayout.HEIGHT).below(MineLayout.HEIGHT - 1);
            when(level.getBlockState(bottom.below())).thenReturn(Blocks.OAK_PLANKS.defaultBlockState());
            assertEquals(top.above(), waypoint(level, zones, room, storage, task));
            assertEquals(bottom, waypoint(level, zones, room, top.above(), task));
            assertEquals(task, waypoint(level, zones, room, bottom, task));
            assertNull(waypoint(level, zones, room, storage, null));
        }
    }

    @Test
    void descendsOnlyAsFarAsTheExcavatedStepsAllow() {
        List<IVillageZone> zones = List.of(first);
        BlockPos top = stairs(Direction.WEST, 3);
        BlockPos task = new BlockPos(10, 1, 8);
        BlockPos lastStep = top.west(2).below();
        assertEquals(lastStep, waypoint(level, zones, first, top.above(), task));
        assertEquals(task, waypoint(level, zones, first, lastStep, task));
        when(level.getBlockState(lastStep.above(2))).thenReturn(Blocks.STONE.defaultBlockState());
        assertEquals(top.west(), waypoint(level, zones, first, top.above(), task));
    }

    @Test
    void stopsAtTheWorkDepthAndDoesNotDescendForSurfaceWork() {
        List<IVillageZone> zones = List.of(first);
        BlockPos top = stairs(Direction.WEST, MineLayout.HEIGHT);
        BlockPos task = top.west(2).below();
        assertEquals(task, waypoint(level, zones, first, top.above(), task));
        BlockPos surface = top.above().south();
        assertEquals(surface, waypoint(level, zones, first, top.above(), surface));
    }

    @Test
    void missingTopStairUsesTheLandingWithoutSendingMinerBackFromHisWorkSpot() {
        List<IVillageZone> zones = List.of(first);
        BlockPos top = new BlockPos(6, 5, 1);
        BlockPos landing = new BlockPos(7, 6, 1);
        BlockPos task = new BlockPos(6, 6, 2);
        when(level.getBlockState(top)).thenReturn(Blocks.AIR.defaultBlockState());
        assertEquals(landing, waypoint(level, zones, first, new BlockPos(20, 6, 10), task));
        assertEquals(task, waypoint(level, zones, first, landing, task));
        assertEquals(task, waypoint(level, zones, first, task, task));
    }

    @Test
    void walksThroughStackedChambersAndReturnsForSupplies() {
        List<IVillageZone> zones = List.of(east, first, lower);
        BlockPos task = new BlockPos(20, -4, 7);
        BlockPos surface = new BlockPos(7, 6, 1);
        BlockPos upperLanding = new BlockPos(1, 1, 1);
        BlockPos lowerLanding = new BlockPos(14, -4, 1);
        BlockPos top = stairs(Direction.WEST, MineLayout.HEIGHT);
        when(level.getBlockState(upperLanding.below())).thenReturn(Blocks.OAK_PLANKS.defaultBlockState());
        assertEquals(top.above(), waypoint(level, zones, east, surface, task));
        assertEquals(upperLanding, waypoint(level, zones, east, top.above(), task));
        assertEquals(lowerLanding, waypoint(level, zones, east, upperLanding, task));
        assertEquals(task, waypoint(level, zones, east, lowerLanding, task));
        assertEquals(new BlockPos(15, -4, 7), waypoint(level, zones, east, task, null));
        assertEquals(new BlockPos(14, 1, 7), waypoint(level, zones, east, lowerLanding, null));
        assertEquals(surface, waypoint(level, zones, east, upperLanding, null));
        assertNull(waypoint(level, zones, east, surface, null));
    }

    @Test
    void breakRouteLeavesEachChamberThenReturnsToTheEntranceEvenWithoutAnActiveTask() {
        IVillageZone origin = mock(IVillageZone.class);
        when(origin.getUUID()).thenReturn(entrance);
        when(origin.getStartPosition()).thenReturn(new BlockPos(6, 5, 1));
        List<IVillageZone> zones = List.of(east, first, lower);
        BlockPos task = new BlockPos(20, -4, 7);
        BlockPos lowerExit = GoToAssignedStructure.returnWaypoint(level, zones, origin, task);
        assertEquals(new BlockPos(15, -4, 7), lowerExit);
        BlockPos upperExit = GoToAssignedStructure.returnWaypoint(level, zones, origin, lowerExit);
        assertEquals(new BlockPos(14, 1, 7), upperExit);
        BlockPos surface = GoToAssignedStructure.returnWaypoint(level, zones, origin, upperExit);
        assertEquals(new BlockPos(7, 6, 1), surface);
        when(level.getBlockState(origin.getStartPosition())).thenReturn(Blocks.OAK_STAIRS.defaultBlockState());
        assertEquals(origin.getStartPosition().above(), GoToAssignedStructure.returnWaypoint(level, zones, origin, surface));
        when(level.getBlockState(origin.getStartPosition())).thenReturn(Blocks.AIR.defaultBlockState());
        assertEquals(origin.getStartPosition(), GoToAssignedStructure.returnWaypoint(level, zones, origin, surface));
    }

    @Test
    void backtracksToCommonParentInsteadOfWalkingThroughStone() {
        IVillageZone west = room(BlockPos.ZERO.below(5).west(16), lower.getUUID(), 3, Direction.WEST, false);
        List<IVillageZone> zones = List.of(first, east, lower, west);
        BlockPos task = new BlockPos(-8, -4, 8);
        BlockPos junction = new BlockPos(15, -4, 7);
        assertEquals(junction, waypoint(level, zones, west, new BlockPos(20, -4, 7), task));
        assertEquals(task, waypoint(level, zones, west, junction, task));
    }

    private BlockPos stairs(Direction direction, int count) {
        when(level.getBlockState(any())).thenReturn(Blocks.AIR.defaultBlockState());
        BlockPos top = MineLayout.top(BlockPos.ZERO, direction);
        for (int i = 0; i < count; i++) {
            when(level.getBlockState(top.relative(direction, i).below(i))).thenReturn(Blocks.OAK_STAIRS.defaultBlockState());
        }
        return top;
    }

    private IVillageZone room(BlockPos origin, UUID parent, int sequence, Direction direction, boolean descending) {
        Mineshaft shaft = new Mineshaft(entrance, parent, sequence, direction, descending);
        return new Zone(null, UUID.randomUUID(), null, sequence, new Box(MineLayout.bounds(origin)), shaft);
    }
}
