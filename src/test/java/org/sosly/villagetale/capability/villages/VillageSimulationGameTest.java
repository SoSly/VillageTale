package org.sosly.villagetale.capability.villages;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.capability.IVillagesCapability;
import org.sosly.villagetale.capability.Capabilities;
import org.sosly.villagetale.entity.EntityTypes;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;

@GameTestHolder(VillageTale.MOD_ID)
@PrefixGameTestTemplate(false)
public class VillageSimulationGameTest {
    @GameTest(template = "empty", batch = "village_simulation", timeoutTicks = 400)
    public static void vanillaForceLoadActivatesAndReleasesTheOppositeCorner(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        IVillagesCapability villages = level.getCapability(Capabilities.VILLAGES_CAPABILITY).orElseThrow(AssertionError::new);
        DistanceManager distances = level.getChunkSource().chunkMap.getDistanceManager();
        ChunkPos spawn = new ChunkPos(level.getSharedSpawnPos());
        ChunkPos center = new ChunkPos(spawn.x + 100, spawn.z + 100);
        ChunkPos source = new ChunkPos(center.x - 1, center.z - 1);
        ChunkPos far = new ChunkPos(center.x + 1, center.z + 1);
        UUID id = villages.createVillage(center.getMiddleBlockPosition(64), "Simulation Test", 1);
        helper.assertTrue(id != null, "Could not create test village");
        helper.assertTrue(level.setChunkForced(source.x, source.z, true), "Expected an unforced chunk");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(level.isPositionEntityTicking(far.getMiddleBlockPosition(64)),
                "Far corner outside entity simulation")).thenExecute(() -> {
            LevelChunk chunk = level.getChunkSource().getChunkNow(far.x, far.z);
            long previous = chunk.getInhabitedTime();
            helper.runAfterDelay(3, () -> {
                try {
                    helper.assertTrue(distances.shouldForceTicks(far.toLong()), "Missing full tick ticket at far corner");
                    helper.assertTrue(chunk.getInhabitedTime() > previous, "Far corner never received a full chunk tick");
                    helper.assertFalse(level.getForcedChunks().contains(far.toLong()), "Village tickets persisted");
                    checkNavigation(helper, id, far);
                } finally {
                    level.setChunkForced(source.x, source.z, false);
                }
            });
        }).thenExecuteAfter(6, () -> {
            try {
                helper.assertFalse(distances.shouldForceTicks(far.toLong()), "Village kept itself active");
                helper.assertFalse(distances.inEntityTickingRange(far.toLong()), "Village still simulated");
            } finally {
                villages.removeVillage(id);
            }
        }).thenSucceed();
    }

    private static void checkNavigation(GameTestHelper helper, UUID id, ChunkPos far) {
        ServerLevel level = helper.getLevel();
        BlockPos edge = new BlockPos(far.getMaxBlockX(), level.getMaxBuildHeight() - 5, far.getMiddleBlockZ());
        BlockPos target = edge.south(4);
        for (BlockPos pos : BlockPos.betweenClosed(edge.below(), target.above().east())) {
            helper.assertTrue(level.isEmptyBlock(pos), "Expected an empty area for the navigation test");
        }
        Villager villager = EntityTypes.VILLAGER.get().create(level);
        villager.setPos(Vec3.atBottomCenterOf(edge));
        villager.setOnGround(true);
        try {
            for (BlockPos floor : BlockPos.betweenClosed(edge.below(), target.below().east())) {
                level.setBlock(floor, Blocks.STONE.defaultBlockState(), 2);
            }
            level.setBlock(edge.south(2), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(edge.south(2).above(), Blocks.STONE.defaultBlockState(), 2);
            Path unrestricted = villager.getNavigation().createPath(target, 0);
            helper.assertTrue(unrestricted != null && unrestricted.canReach(), "Unaffiliated villager could not walk around wall");
            villager.getBrain().setMemory(MemoryModuleTypes.VILLAGE.get(), id);
            helper.assertTrue(villager.getNavigation().createPath(edge.east(), 0) == null, "Accepted an outside target");
            Path restricted = villager.getNavigation().createPath(target, 0);
            helper.assertTrue(restricted == null || !restricted.canReach(), "Path crossed boundary to reach an inside target");
            checkOutsideClimb(helper, villager, edge.south(2));
        } finally {
            level.removeBlock(edge.south(2), false);
            level.removeBlock(edge.south(2).above(), false);
            for (BlockPos floor : BlockPos.betweenClosed(edge.below(), target.below().east())) {
                level.removeBlock(floor, false);
            }
        }
    }

    private static void checkOutsideClimb(GameTestHelper helper, Villager villager, BlockPos wall) {
        ServerLevel level = helper.getLevel();
        BlockPos tower = wall.east();
        try {
            level.setBlock(tower, Blocks.SCAFFOLDING.defaultBlockState(), 2);
            level.setBlock(tower.above(), Blocks.SCAFFOLDING.defaultBlockState(), 2);
            Path restricted = villager.getNavigation().createPath(wall.above(2), 0);
            helper.assertTrue(restricted == null || !restricted.canReach(), "Resident planned a climb outside the village");
            villager.getBrain().eraseMemory(MemoryModuleTypes.VILLAGE.get());
            Path unrestricted = villager.getNavigation().createPath(wall.above(2), 0);
            helper.assertTrue(unrestricted != null && unrestricted.canReach(), "Scaffolding did not provide a route onto the wall");
        } finally {
            level.removeBlock(tower.above(), false);
            level.removeBlock(tower, false);
        }
    }
}
