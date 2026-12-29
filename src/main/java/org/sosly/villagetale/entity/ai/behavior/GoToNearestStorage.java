package org.sosly.villagetale.entity.ai.behavior;

import com.google.common.collect.ImmutableMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.StorageRoute;
import org.sosly.villagetale.zone.VillageStorage.Use;

public class GoToNearestStorage extends VillagerBehavior {
    private static final int BEHAVIOR_DURATION = 200;
    private StorageRoute.Stop stop;
    private Use use;
    private WalkTarget walkTarget;
    private double startingDistance;
    private long deadline;

    public GoToNearestStorage() {
        super("go_to_nearest_storage", ImmutableMap.of(
            MemoryModuleTypes.VILLAGE.get(), MemoryStatus.VALUE_PRESENT,
            MemoryModuleTypes.BREAK_END.get(), MemoryStatus.VALUE_ABSENT,
            MemoryModuleTypes.BUSY.get(), MemoryStatus.VALUE_ABSENT,
            MemoryModuleTypes.FOUND_ITEM.get(), MemoryStatus.VALUE_ABSENT,
            MemoryModuleType.WALK_TARGET, MemoryStatus.VALUE_ABSENT
        ), BEHAVIOR_DURATION);
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, Villager villager) {
        var brain = villager.getBrain();
        if (brain.hasMemoryValue(MemoryModuleTypes.WANTED_ITEM.get())) {
            use = Use.RETRIEVE;
            stop = StorageRoute.next(level, villager, use);
            if (stop != null) {
                return !stop.reached(villager.blockPosition());
            }
        }
        if (!brain.hasMemoryValue(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get())) {
            return false;
        }
        use = Use.DEPOSIT;
        stop = StorageRoute.next(level, villager, use);
        return stop != null && !stop.reached(villager.blockPosition());
    }

    @Override
    protected void onStart(ServerLevel level, Villager villager, long gameTime) {
        startingDistance = villager.blockPosition().distSqr(stop.approach());
        deadline = gameTime + BEHAVIOR_DURATION;
        walkTarget = new WalkTarget(stop.approach(), 0.5F, 2);
        villager.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, walkTarget, BEHAVIOR_DURATION);
    }

    @Override
    protected boolean canStillUse(ServerLevel level, Villager villager, long gameTime) {
        return !stop.reached(villager.blockPosition()) && pending(villager);
    }

    private boolean pending(Villager villager) {
        var brain = villager.getBrain();
        if (use == Use.DEPOSIT) {
            return brain.hasMemoryValue(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get());
        }
        return brain.hasMemoryValue(MemoryModuleTypes.WANTED_ITEM.get()) && !brain.hasMemoryValue(MemoryModuleTypes.FOUND_ITEM.get());
    }

    @Override
    protected void onStop(ServerLevel level, Villager villager, long gameTime) {
        if (gameTime >= deadline && pending(villager) && !stop.reached(villager.blockPosition())
                && villager.blockPosition().distSqr(stop.approach()) >= startingDistance) {
            StorageRoute.visited(villager, use, stop.unreachable());
        }
        if (villager.getBrain().getMemory(MemoryModuleType.WALK_TARGET).orElse(null) == walkTarget) {
            villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        }
        walkTarget = null;
        stop = null;
    }
}
