package org.sosly.villagetale.entity.ai.behavior;

import java.util.Map;
import java.util.OptionalDouble;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.data.VillagerStats;
import org.sosly.villagetale.entity.Villager;

abstract class PhysicalWork extends VillagerBehavior {
    private static final int MAX_SUCCESS_PERCENT = 99;
    private static final int MIN_ACTION_TICKS = 10;
    private static final double PLAYER_TICKS_PER_HARDNESS = 30.0;
    private static final double MAX_BREAK_TIME_MULTIPLIER = 4.0;
    private static final int MAX_MULTI_ACTION_TICKS = 600;
    protected static final int TRAVEL_TICKS = 200;
    private static final int START_AND_CLEANUP_TICKS = 2;
    protected static final int MAX_WORK_TICKS = Integer.MAX_VALUE - TRAVEL_TICKS - START_AND_CLEANUP_TICKS;

    protected int workTicks;
    protected int duration;
    private long lastWorkTick;

    PhysicalWork(String identifier, Map<MemoryModuleType<?>, MemoryStatus> memories) {
        super(identifier, memories);
    }

    private static long ticksPerAction(Villager villager) {
        long reduction = (long) villager.getStats().getPhysique() * CommonConfig.physiqueSpeedRate;
        return CommonConfig.baseActionDuration - reduction;
    }

    protected static int actionTicks(Villager villager) {
        return (int) Math.max(MIN_ACTION_TICKS, ticksPerAction(villager));
    }

    protected static int multiActionTicks(Villager villager, double actions, int minimum) {
        int ticks = (int) (actions * ticksPerAction(villager));
        return Math.min(MAX_MULTI_ACTION_TICKS, Math.max(minimum, ticks));
    }

    protected static OptionalDouble playerBreakTicks(ServerLevel level, BlockPos pos, BlockState state, ItemStack tool) {
        if (state.requiresCorrectToolForDrops() && !tool.isCorrectToolForDrops(state)) {
            return OptionalDouble.empty();
        }
        float hardness = state.getDestroySpeed(level, pos);
        float speed = tool.getDestroySpeed(state);
        if (hardness < 0 || speed <= 0) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(PLAYER_TICKS_PER_HARDNESS * hardness / speed);
    }

    protected static int breakDuration(Villager villager, double playerTicks) {
        double training = (double) villager.getStats().getPhysique() / VillagerStats.MAX_STAT_VALUE;
        double multiplier = Mth.lerp(training, MAX_BREAK_TIME_MULTIPLIER, 1.0);
        return Mth.clamp((int) Math.ceil(playerTicks * multiplier), 1, MAX_WORK_TICKS);
    }

    protected final int startWork(long gameTime, int ticks) {
        workTicks = 0;
        duration = Math.min(ticks, MAX_WORK_TICKS);
        lastWorkTick = gameTime + TRAVEL_TICKS + duration;
        return TRAVEL_TICKS + duration + START_AND_CLEANUP_TICKS;
    }

    @Override
    protected final boolean timedOut(long gameTime) {
        return gameTime > lastWorkTick;
    }

    protected static boolean succeeds(Villager villager) {
        return succeeds(villager, CommonConfig.simpleTaskDifficulty);
    }

    protected static boolean succeeds(Villager villager, long difficulty) {
        long chance = Math.min(MAX_SUCCESS_PERCENT, MAX_SUCCESS_PERCENT - difficulty + villager.getStats().getPhysique());
        return villager.getRandom().nextInt(100) < chance;
    }
}
