package org.sosly.villagetale.entity.ai.behavior;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.mine.MineLayout;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.type.Mineshaft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MineNavigationTest {
    private final UUID entrance = UUID.randomUUID();
    private final IVillageCapability village = mock(IVillageCapability.class);
    private final IVillageZone first = room(BlockPos.ZERO, entrance, 0, Direction.WEST, true);
    private final IVillageZone lower = room(BlockPos.ZERO.below(5), first.getUUID(), 1, Direction.NORTH, true);
    private final IVillageZone east = room(BlockPos.ZERO.below(5).east(16), lower.getUUID(), 2, Direction.EAST, false);

    @Test
    void walksThroughStackedChambersAndReturnsForSupplies() {
        when(village.getZones()).thenReturn(List.of(east, first, lower));
        BlockPos task = new BlockPos(20, -4, 7);
        BlockPos surface = new BlockPos(7, 6, 1);
        BlockPos upperLanding = new BlockPos(1, 1, 1);
        BlockPos lowerLanding = new BlockPos(14, -4, 1);
        assertEquals(upperLanding, GoToAssignedStructure.waypoint(village, east, surface, task));
        assertEquals(lowerLanding, GoToAssignedStructure.waypoint(village, east, upperLanding, task));
        assertEquals(task, GoToAssignedStructure.waypoint(village, east, lowerLanding, task));
        assertEquals(new BlockPos(15, -4, 7), GoToAssignedStructure.waypoint(village, east, task, null));
        assertEquals(new BlockPos(14, 1, 7), GoToAssignedStructure.waypoint(village, east, lowerLanding, null));
        assertEquals(surface, GoToAssignedStructure.waypoint(village, east, upperLanding, null));
        assertNull(GoToAssignedStructure.waypoint(village, east, surface, null));
    }

    @Test
    void backtracksToCommonParentInsteadOfWalkingThroughStone() {
        IVillageZone west = room(BlockPos.ZERO.below(5).west(16), lower.getUUID(), 3, Direction.WEST, false);
        when(village.getZones()).thenReturn(List.of(first, east, lower, west));
        BlockPos task = new BlockPos(-8, -4, 8);
        BlockPos junction = new BlockPos(15, -4, 7);
        assertEquals(junction, GoToAssignedStructure.waypoint(village, west, new BlockPos(20, -4, 7), task));
        assertEquals(task, GoToAssignedStructure.waypoint(village, west, junction, task));
    }

    private IVillageZone room(BlockPos origin, UUID parent, int sequence, Direction direction, boolean descending) {
        Mineshaft shaft = new Mineshaft(entrance, parent, sequence, direction, descending);
        return new Zone(null, UUID.randomUUID(), village, sequence, new Box(MineLayout.bounds(origin)), shaft);
    }
}
