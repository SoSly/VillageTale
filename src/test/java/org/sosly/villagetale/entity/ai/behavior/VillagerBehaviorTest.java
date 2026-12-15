package org.sosly.villagetale.entity.ai.behavior;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.data.LivingEntityFoodData;
import org.sosly.villagetale.data.VillagerActivity;
import org.sosly.villagetale.data.VillagerEventLog;
import org.sosly.villagetale.data.VillagerStats;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.event.VillagerActivityEvent;
import org.sosly.villagetale.event.VillagerEventLogHandler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VillagerBehaviorTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        MinecraftForge.EVENT_BUS.start();
    }

    @Test
    void publishesLifecycleWithPerRunWorkMetadata() {
        Villager villager = mock(Villager.class);
        VillagerEventLog log = new VillagerEventLog();
        VillagerStats stats = new VillagerStats();
        stats.setEndurance(20);
        LivingEntityFoodData food = new LivingEntityFoodData(stats);
        when(villager.getUUID()).thenReturn(UUID.randomUUID());
        when(villager.getEventLog()).thenReturn(log);
        when(villager.getFoodData()).thenReturn(food);
        VillagerBehavior behavior = new VillagerBehavior("test", Map.of()) { };

        Consumer<VillagerActivityEvent> listener = VillagerEventLogHandler::record;
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, VillagerActivityEvent.class, listener);
        try {
            behavior.start(null, villager, 1L);
            behavior.recordItemsCarried(3);
            behavior.recordItemsCarried(2);
            behavior.applyWorkExhaustion(villager, 0.5F);
            behavior.stop(null, villager, 4L);
            behavior.start(null, villager, 5L);
            behavior.stop(null, villager, 6L);
        } finally {
            MinecraftForge.EVENT_BUS.unregister(listener);
        }

        List<VillagerActivity> snapshot = log.newestFirst(10);
        assertEquals(List.of(6L, 5L, 4L, 1L), snapshot.stream().map(VillagerActivity::timestamp).toList());
        assertEquals(VillagerActivity.Type.BEHAVIOR_START, snapshot.get(3).type());
        assertEquals(VillagerActivity.Type.BEHAVIOR_STOP, snapshot.get(2).type());
        assertEquals(Map.of(VillagerActivity.ITEMS_CARRIED, 5, VillagerActivity.HUNGER_GAINED, 0.2F), snapshot.get(2).data());
        assertEquals(Map.of(), snapshot.get(0).data());
        assertEquals(0.2F, food.getExhaustionLevel());
    }
}
