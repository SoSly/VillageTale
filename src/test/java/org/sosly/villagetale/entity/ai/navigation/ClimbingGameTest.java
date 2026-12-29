package org.sosly.villagetale.entity.ai.navigation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.entity.EntityTypes;
import org.sosly.villagetale.entity.Villager;

@GameTestHolder(VillageTale.MOD_ID)
@PrefixGameTestTemplate(false)
public class ClimbingGameTest {
    private static final BlockPos BASE = new BlockPos(2, 1, 2);
    private static final BlockPos LOWER = BASE.south(2);
    private static final BlockPos UPPER = BASE.east(2).above(4);
    private static final BlockState LADDER = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST);
    private static final BlockState SCAFFOLDING = Blocks.SCAFFOLDING.defaultBlockState().setValue(ScaffoldingBlock.DISTANCE, 0);

    @GameTest(template = "empty", batch = "climbing", timeoutTicks = 200)
    public static void ladderRoundTrip(GameTestHelper helper) {
        roundTrip(helper, LADDER, UPPER);
    }

    @GameTest(template = "empty", batch = "climbing", timeoutTicks = 200)
    public static void vineRoundTrip(GameTestHelper helper) {
        roundTrip(helper, Blocks.VINE.defaultBlockState().setValue(VineBlock.EAST, true), UPPER);
    }

    @GameTest(template = "empty", batch = "climbing", timeoutTicks = 200)
    public static void scaffoldingRoundTrip(GameTestHelper helper) {
        roundTrip(helper, SCAFFOLDING, UPPER);
    }

    @GameTest(template = "empty", batch = "climbing", timeoutTicks = 200)
    public static void descendThroughScaffoldingTop(GameTestHelper helper) {
        roundTrip(helper, SCAFFOLDING, BASE.above(4));
    }

    @GameTest(template = "empty", batch = "climbing")
    public static void missingRungAndBlockedHeadroomPreventClimbing(GameTestHelper helper) {
        Villager villager = setupClimb(helper, LADDER);
        villager.setOnGround(true);
        helper.setBlock(BASE.above(1), Blocks.AIR);
        assertUnreachable(helper, villager);
        helper.setBlock(BASE.above(1), LADDER);
        helper.setBlock(BASE.above(4), Blocks.STONE);
        assertUnreachable(helper, villager);
        villager.discard();
        helper.succeed();
    }

    private static void assertUnreachable(GameTestHelper helper, Villager villager) {
        Path path = villager.getNavigation().createPath(helper.absolutePos(UPPER), 0);
        helper.assertTrue(path == null || !path.canReach(), "Planned a path through an interrupted climb");
    }

    private static Villager setupClimb(GameTestHelper helper, BlockState climbable) {
        for (BlockPos floor : BlockPos.betweenClosed(BASE.below(), LOWER.below())) {
            helper.setBlock(floor, Blocks.STONE);
        }
        for (int i = 0; i < 4; i++) {
            helper.setBlock(BASE.above(i).east(), Blocks.STONE);
            helper.setBlock(BASE.above(i), climbable);
        }
        helper.setBlock(UPPER.below(), Blocks.STONE);
        Villager villager = helper.spawn(EntityTypes.VILLAGER.get(), LOWER);
        villager.refreshBrain(helper.getLevel());
        villager.removeFreeWill();
        return villager;
    }

    private static void roundTrip(GameTestHelper helper, BlockState climbable, BlockPos landing) {
        Villager villager = setupClimb(helper, climbable);
        helper.startSequence()
                .thenExecuteAfter(2, () -> navigate(helper, villager, landing))
                .thenWaitUntil(() -> assertMidClimb(helper, villager))
                .thenExecute(() -> {
                    villager.getNavigation().stop();
                    navigate(helper, villager, landing);
                })
                .thenWaitUntil(() -> assertArrived(helper, villager, landing))
                .thenExecute(() -> navigate(helper, villager, LOWER))
                .thenWaitUntil(() -> assertMidClimb(helper, villager))
                .thenWaitUntil(() -> assertArrived(helper, villager, LOWER))
                .thenExecute(villager::discard)
                .thenSucceed();
    }

    private static void navigate(GameTestHelper helper, Villager villager, BlockPos destination) {
        Path path = villager.getNavigation().createPath(helper.absolutePos(destination), 0);
        helper.assertTrue(path != null && path.canReach(), "No path to " + destination);
        helper.assertTrue(path.getNodePos(0).equals(villager.blockPosition()), "Path did not start at villager's feet");
        helper.assertTrue(villager.getNavigation().moveTo(path, 0.3D), "Could not start path");
    }

    private static void assertMidClimb(GameTestHelper helper, Villager villager) {
        helper.assertTrue(villager.onClimbable() && villager.blockPosition().equals(helper.absolutePos(BASE.above(1))),
                "Villager did not use the middle of the climb");
    }

    private static void assertArrived(GameTestHelper helper, Villager villager, BlockPos destination) {
        BlockPos target = helper.absolutePos(destination);
        helper.assertTrue(villager.onGround() && villager.getNavigation().isDone() && villager.blockPosition().equals(target),
                "Did not reach " + destination + "; stopped at " + villager.blockPosition().subtract(helper.absolutePos(BlockPos.ZERO)));
        helper.assertTrue(villager.getHealth() == villager.getMaxHealth(), "Took fall damage");
    }
}
