package org.sosly.villagetale.entity.ai.behavior;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.StorageRoute;
import org.sosly.villagetale.helper.ContainerHelper;
import org.sosly.villagetale.zone.VillageStorage;
import org.sosly.villagetale.zone.VillageStorage.Use;

abstract class UseStorage extends VillagerBehavior {
    private static final int SEARCH_DURATION = 40;
    private final Use use;
    private final int duration;
    private BlockPos target;
    private VillageStorage claimed;
    private long transferAt;
    private boolean finished;

    UseStorage(String name, Map<MemoryModuleType<?>, MemoryStatus> memories, int duration, Use use) {
        super(name, memories, duration);
        this.duration = duration;
        this.use = use;
    }

    protected abstract BlockPos select(ServerLevel level, Villager villager);

    protected abstract boolean pending(Villager villager);

    protected abstract void transfer(ServerLevel level, Villager villager, BlockPos pos);

    @Override
    protected final boolean checkExtraStartConditions(ServerLevel level, Villager villager) {
        target = select(level, villager);
        return target != null;
    }

    @Override
    protected final void onStart(ServerLevel level, Villager villager, long gameTime) {
        finished = false;
        markBusy(villager, duration);
        approach(villager, duration);
    }

    private void approach(Villager villager, int ticks) {
        int distance = (int) (CommonConfig.interactionDistance / 2);
        villager.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, new WalkTarget(target, 0.5F, distance), ticks);
    }

    @Override
    protected final boolean timedOut(long gameTime) {
        return claimed == null ? super.timedOut(gameTime) : gameTime > transferAt;
    }

    @Override
    protected final boolean canStillUse(ServerLevel level, Villager villager, long gameTime) {
        return !finished && pending(villager);
    }

    @Override
    protected final void tick(ServerLevel level, Villager villager, long gameTime) {
        if (!villager.blockPosition().closerThan(target, CommonConfig.interactionDistance)) {
            finished = claimed != null;
            return;
        }
        if (claimed == null) {
            VillageStorage storage = StorageRoute.storage(level, villager);
            if (storage == null || !storage.accessible(level, villager.getUUID(), target, use)) {
                finished = true;
                return;
            }
            if (!storage.claim(target, villager.getUUID(), gameTime)) {
                finished = use != Use.REQUISITION;
                return;
            }
            claimed = storage;
            transferAt = gameTime + SEARCH_DURATION;
            markBusy(villager, SEARCH_DURATION + 2);
            ContainerHelper.openContainer(level, target);
            return;
        }
        if (gameTime < transferAt) {
            approach(villager, 20);
            villager.getLookControl().setLookAt(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5);
            return;
        }
        finished = true;
        if (claimed == StorageRoute.storage(level, villager) && claimed.accessible(level, villager.getUUID(), target, use)) {
            transfer(level, villager, target);
        }
    }

    @Override
    protected void onStop(ServerLevel level, Villager villager, long gameTime) {
        if (claimed != null) {
            claimed.release(target, villager.getUUID());
            claimed = null;
        }
        var brain = villager.getBrain();
        brain.eraseMemory(MemoryModuleTypes.BUSY.get());
        brain.getMemory(MemoryModuleType.WALK_TARGET).filter(walk -> target.equals(walk.getTarget().currentBlockPosition()))
                .ifPresent(walk -> brain.eraseMemory(MemoryModuleType.WALK_TARGET));
        target = null;
    }
}
