package org.sosly.villagetale.entity.ai.behavior;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import org.sosly.villagetale.data.VillagerActivity;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.event.VillagerActivityEvent;

public abstract class VillagerBehavior extends Behavior<Villager> {
    private static final float ITEM_TRANSFER_EXHAUSTION = 0.1F;
    private final String identifier;
    private int itemsCarried;
    private float hungerGained;
    private boolean loggedStart;

    protected VillagerBehavior(String identifier, Map<MemoryModuleType<?>, MemoryStatus> memories) {
        super(memories);
        this.identifier = identifier;
    }

    protected VillagerBehavior(String identifier, Map<MemoryModuleType<?>, MemoryStatus> memories, int duration) {
        super(memories, duration);
        this.identifier = identifier;
    }

    protected VillagerBehavior(String identifier, Map<MemoryModuleType<?>, MemoryStatus> memories, int minDuration, int maxDuration) {
        super(memories, minDuration, maxDuration);
        this.identifier = identifier;
    }

    @Override
    protected final void start(ServerLevel level, Villager villager, long gameTime) {
        itemsCarried = 0;
        hungerGained = 0;
        loggedStart = shouldLogStart(villager);
        if (loggedStart) {
            VillagerActivityEvent.publish(villager, VillagerActivity.Type.BEHAVIOR_START, identifier, gameTime, Map.of());
        }
        onStart(level, villager, gameTime);
    }

    @Override
    protected final void stop(ServerLevel level, Villager villager, long gameTime) {
        onStop(level, villager, gameTime);
        if (!loggedStart) {
            return;
        }

        loggedStart = false;
        Map<String, Object> data = new HashMap<>();
        if (itemsCarried > 0) {
            data.put(VillagerActivity.ITEMS_CARRIED, itemsCarried);
        }
        if (hungerGained > 0) {
            data.put(VillagerActivity.HUNGER_GAINED, hungerGained);
        }
        VillagerActivityEvent.publish(villager, VillagerActivity.Type.BEHAVIOR_STOP, identifier, gameTime, data);
    }

    public static Component greeting(Villager villager) {
        for (var behavior : villager.getBrain().getRunningBehaviors()) {
            if (behavior instanceof VillagerBehavior active && active.loggedStart) {
                return Component.translatable("villagetale.event.behavior_start." + active.identifier);
            }
        }
        return Component.translatable("villagetale.talk.hello");
    }

    protected boolean shouldLogStart(Villager villager) {
        return true;
    }

    protected void onStart(ServerLevel level, Villager villager, long gameTime) {
    }

    protected void onStop(ServerLevel level, Villager villager, long gameTime) {
    }

    protected final void markBusy(Villager villager, int duration) {
        villager.getBrain().setMemoryWithExpiry(MemoryModuleTypes.BUSY.get(), true, duration);
    }

    protected final void applyWorkExhaustion(Villager villager, float exhaustion) {
        float previous = villager.getFoodData().getExhaustionLevel();
        villager.getFoodData().addExhaustion(exhaustion);
        hungerGained += villager.getFoodData().getExhaustionLevel() - previous;
    }

    protected final void recordItemTransfer(Villager villager, int count) {
        if (count <= 0) {
            return;
        }

        itemsCarried += count;
        applyWorkExhaustion(villager, ITEM_TRANSFER_EXHAUSTION);
    }

    protected final int inventoryItemCount(Container inventory) {
        int count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            count += inventory.getItem(slot).getCount();
        }
        return count;
    }
}
