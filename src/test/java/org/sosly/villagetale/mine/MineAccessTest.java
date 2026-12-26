package org.sosly.villagetale.mine;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
        terrain.blocks.put(landing.above(), Blocks.GRASS.defaultBlockState());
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
