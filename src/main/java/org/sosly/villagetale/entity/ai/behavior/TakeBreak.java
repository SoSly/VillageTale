package org.sosly.villagetale.entity.ai.behavior;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.schedule.Activity;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.profession.professions.Porter;
import org.sosly.villagetale.zone.type.MineEntrance;

public class TakeBreak extends VillagerBehavior {
    private final ZoneBoundRandomStroll stroll;
    private long endTime;
    private WalkTarget strollTarget;

    public TakeBreak(float speedModifier) {
        super("take_break", Map.of(MemoryModuleTypes.LAST_BREAK.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleTypes.FOLLOWING_PLAYER.get(), MemoryStatus.VALUE_ABSENT));
        stroll = ZoneBoundRandomStroll.create(speedModifier);
    }

    public static void updateSession(Brain<Villager> brain, long gameTime) {
        if (brain.isActive(Activity.WORK)) {
            if (!brain.hasMemoryValue(MemoryModuleTypes.LAST_BREAK.get())) {
                brain.setMemory(MemoryModuleTypes.LAST_BREAK.get(), gameTime);
            }
            return;
        }
        if (brain.hasMemoryValue(MemoryModuleTypes.BREAK_END.get())) {
            finish(brain, gameTime);
        }
        if (!brain.isActive(Activity.PANIC) && brain.hasMemoryValue(MemoryModuleTypes.LAST_BREAK.get())) {
            brain.eraseMemory(MemoryModuleTypes.LAST_BREAK.get());
        }
    }

    static boolean isDue(Villager villager, long gameTime) {
        long last = villager.getBrain().getMemory(MemoryModuleTypes.LAST_BREAK.get()).orElse(gameTime);
        return gameTime - last > CommonConfig.breakIntervalFor(villager.getStats().getEndurance());
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, Villager villager) {
        var brain = villager.getBrain();
        if (brain.hasMemoryValue(MemoryModuleTypes.BREAK_END.get())) {
            return true;
        }
        if (brain.hasMemoryValue(MemoryModuleTypes.BUSY.get()) || brain.hasMemoryValue(MemoryModuleType.WALK_TARGET)
                || !isDue(villager, level.getGameTime())) {
            return false;
        }
        IVillageZone zone = VillagesHelper.getWorkplaceZone(level, villager);
        if (zone == null) {
            return Porter.ID.equals(villager.getProfession().getID());
        }
        if (zone.getType() instanceof MineEntrance) {
            return atEntrance(villager.blockPosition(), zone.getStartPosition());
        }
        return zone.containsPosition(villager.blockPosition());
    }

    static boolean atEntrance(BlockPos position, BlockPos origin) {
        return position.equals(origin) || position.below().equals(origin);
    }

    @Override
    protected void onStart(ServerLevel level, Villager villager, long gameTime) {
        var brain = villager.getBrain();
        endTime = brain.getMemory(MemoryModuleTypes.BREAK_END.get()).orElse(gameTime + CommonConfig.breakDuration);
        brain.setMemory(MemoryModuleTypes.BREAK_END.get(), endTime);
        brain.setMemoryWithExpiry(MemoryModuleTypes.BUSY.get(), true, Math.max(1L, endTime - gameTime));
    }

    @Override
    protected boolean timedOut(long gameTime) {
        return gameTime >= endTime;
    }

    @Override
    protected boolean canStillUse(ServerLevel level, Villager villager, long gameTime) {
        return villager.getBrain().isActive(Activity.WORK)
                && !villager.getBrain().hasMemoryValue(MemoryModuleTypes.FOLLOWING_PLAYER.get());
    }

    @Override
    protected void tick(ServerLevel level, Villager villager, long gameTime) {
        if (villager.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET)) {
            return;
        }
        IVillageZone zone = VillagesHelper.getWorkplaceZone(level, villager);
        if (zone != null) {
            strollTarget = stroll.stroll(villager, zone);
        }
    }

    @Override
    protected void onStop(ServerLevel level, Villager villager, long gameTime) {
        var brain = villager.getBrain();
        if (strollTarget != null && brain.isMemoryValue(MemoryModuleType.WALK_TARGET, strollTarget)) {
            brain.eraseMemory(MemoryModuleType.WALK_TARGET);
        }
        strollTarget = null;
        finish(brain, gameTime);
    }

    private static void finish(Brain<Villager> brain, long gameTime) {
        brain.eraseMemory(MemoryModuleTypes.BUSY.get());
        brain.eraseMemory(MemoryModuleTypes.BREAK_END.get());
        brain.setMemory(MemoryModuleTypes.LAST_BREAK.get(), gameTime);
    }
}
