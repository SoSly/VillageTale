package org.sosly.villagetale.mine;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MineAccessTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void grassDoesNotBlockTheSurfaceLanding() {
        Terrain terrain = new Terrain();
        BlockPos landing = new BlockPos(14, MineLayout.HEIGHT, 7);
        MineAccess access = new MineAccess(terrain, MineLayout.bounds(BlockPos.ZERO), landing);
        terrain.blocks.put(landing, Blocks.GRASS_BLOCK.defaultBlockState());
        terrain.blocks.put(landing.above(), Blocks.SHORT_GRASS.defaultBlockState());
        assertTrue(access.approaches(landing.above()).contains(landing.above()));
    }

    @Test
    void collisionsAndFluidsStillBlockTheLanding() {
        Terrain terrain = new Terrain();
        BlockPos landing = BlockPos.ZERO;
        MineAccess access = new MineAccess(terrain, MineLayout.bounds(landing), landing);
        terrain.blocks.put(landing, Blocks.STONE.defaultBlockState());
        terrain.blocks.put(landing.above(2), Blocks.OAK_SLAB.defaultBlockState());
        assertTrue(access.approaches(landing.above()).isEmpty());
        terrain.blocks.remove(landing.above(2));
        terrain.blocks.put(landing.above(), Blocks.WATER.defaultBlockState());
        assertTrue(access.approaches(landing.above()).isEmpty());
        terrain.blocks.put(landing.above(), Blocks.LAVA.defaultBlockState());
        assertTrue(access.approaches(landing.above()).isEmpty());
    }

    @Test
    void minerStraddlingLedgeCanWorkButCannotRemoveHisSupport() {
        Terrain terrain = new Terrain();
        BlockPos ledge = new BlockPos(208, 70, 225);
        terrain.blocks.put(ledge, Blocks.STONE.defaultBlockState());
        terrain.blocks.put(ledge.east().below(), Blocks.OAK_STAIRS.defaultBlockState());
        terrain.blocks.put(ledge.west().above(), Blocks.STONE.defaultBlockState());
        MineAccess access = new MineAccess(terrain, MineLayout.bounds(new BlockPos(195, 68, 223)), ledge.east().below());
        ServerLevel level = mock(ServerLevel.class);
        when(level.getChunkForCollisions(anyInt(), anyInt())).thenReturn(terrain);
        when(level.getBlockState(any())).thenAnswer(call -> terrain.getBlockState(call.getArgument(0)));
        when(level.findSupportingBlock(any(), any())).thenCallRealMethod();
        LivingEntity worker = mock(LivingEntity.class);
        Vec3 position = new Vec3(209.11485225915865, 71, 225.43943501667434);
        when(worker.position()).thenReturn(position);
        when(worker.blockPosition()).thenReturn(BlockPos.containing(position));
        when(worker.getMainHandItem()).thenReturn(ItemStack.EMPTY);
        AABB footprint = new AABB(position, position).inflate(0.3, 0, 0.3).expandTowards(0, -1.0E-6, 0);
        BlockPos support = level.findSupportingBlock(worker, footprint).orElseThrow();
        assertEquals(ledge, support);
        when(worker.getOnPos()).thenReturn(support);

        BlockPos feet = new MineWork(level, null, null, access).feet(worker);
        assertEquals(ledge.above(), feet);
        assertTrue(access.safeAfter(feet, ledge.west().above(), Blocks.AIR.defaultBlockState()));
        assertFalse(access.safeAfter(feet, ledge, Blocks.AIR.defaultBlockState()));
    }

    @Test
    void cannotRemoveFootingOrCutTheOnlyWayBack() {
        Terrain floor = new Terrain();
        BlockPos start = BlockPos.ZERO;
        MineAccess access = new MineAccess(floor, MineLayout.bounds(start), start);
        for (int x = 0; x <= 3; x++) {
            floor.blocks.put(start.east(x), Blocks.OAK_PLANKS.defaultBlockState());
        }
        BlockPos feet = start.east(3).above();
        assertTrue(access.approaches(start.above()).contains(feet));
        assertFalse(access.safeAfter(feet, feet.below(), Blocks.AIR.defaultBlockState()));
        assertFalse(access.safeAfter(feet, start.east(), Blocks.AIR.defaultBlockState()));
        assertFalse(access.safeAfter(feet, start.east().above(2), Blocks.OAK_LOG.defaultBlockState()));
        for (int x = 0; x <= 3; x++) {
            floor.blocks.put(start.east(x).south(), Blocks.OAK_PLANKS.defaultBlockState());
        }
        assertTrue(access.safeAfter(feet, start.east(), Blocks.AIR.defaultBlockState()));
    }

    static class Terrain implements BlockGetter {
        final Map<BlockPos, BlockState> blocks = new HashMap<>();

        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public int getHeight() {
            return 384;
        }

        @Override
        public int getMinBuildHeight() {
            return -64;
        }
    }
}
