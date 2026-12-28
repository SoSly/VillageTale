package org.sosly.villagetale.block;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TownHallBlockTest {
    private final TownHallBlock block = mock(TownHallBlock.class, CALLS_REAL_METHODS);
    private final BlockState state = mock(BlockState.class);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void outlineLeavesTheOpeningClearBetweenBothWalls() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape outline = outline(facing);
            Vec3 front = new Vec3(0.5, 0.5, 0.5).relative(facing, 1);
            Vec3 back = front.relative(facing, -2);
            assertNull(outline.clip(front, back, BlockPos.ZERO), facing.getName());
            for (Direction side : new Direction[]{facing.getClockWise(), facing.getCounterClockWise()}) {
                Vec3 offset = Vec3.atLowerCornerOf(side.getNormal()).scale(5.5 / 16);
                assertNotNull(outline.clip(front.add(offset), back.add(offset), BlockPos.ZERO), facing.getName());
            }
        }
    }

    @Test
    void desktopSlopesTowardTheFrontAboveASelectableBase() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape outline = outline(facing);
            Vec3 above = new Vec3(0.5, 2, 0.5);
            Vec3 front = above.relative(facing, 0.25);
            Vec3 back = above.relative(facing, -0.25);
            double frontHeight = outline.clip(front, front.add(0, -2, 0), BlockPos.ZERO).getLocation().y;
            double backHeight = outline.clip(back, back.add(0, -2, 0), BlockPos.ZERO).getLocation().y;
            assertTrue(frontHeight < backHeight, facing.getName());
            Vec3 center = new Vec3(0.5, 0.5, 0.5);
            assertEquals(2.0 / 16, outline.clip(center, center.add(0, -1, 0), BlockPos.ZERO).getLocation().y);
        }
    }

    @Test
    void collisionRemainsAFullBlock() {
        assertEquals(Shapes.block(), block.getCollisionShape(state, EmptyBlockGetter.INSTANCE, BlockPos.ZERO, CollisionContext.empty()));
    }

    private VoxelShape outline(Direction facing) {
        when(state.getValue(TownHallBlock.FACING)).thenReturn(facing);
        return block.getShape(state, EmptyBlockGetter.INSTANCE, BlockPos.ZERO, CollisionContext.empty());
    }
}
