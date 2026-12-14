package org.sosly.villagetale.event;

import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.data.VillagerActivity;
import org.sosly.villagetale.data.VillagerActivityTotals;
import org.sosly.villagetale.entity.Villager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VillagerActivityTotalsHandlerTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        MinecraftForge.EVENT_BUS.start();
    }

    @Test
    void aggregatesOnlyStopsFromTheEventBusWithoutReadingTheLog() {
        VillagerActivityTotals totals = new VillagerActivityTotals();
        VillagerActivityTotals otherTotals = new VillagerActivityTotals();
        Villager villager = mockVillager(totals);
        Villager other = mockVillager(otherTotals);
        Map<String, Object> work = Map.of(VillagerActivity.ITEMS_CARRIED, 5,
                VillagerActivity.DIFFICULTY, 13, VillagerActivity.HUNGER_GAINED, 0.5F);

        Consumer<VillagerActivityEvent> listener = VillagerActivityTotalsHandler::record;
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, VillagerActivityEvent.class, listener);
        try {
            VillagerActivityEvent.publish(villager, VillagerActivity.Type.BEHAVIOR_START, "test", 1L, work);
            VillagerActivityEvent.publish(villager, VillagerActivity.Type.OBSERVATION, "test", 2L, work);
            VillagerActivityEvent.publish(villager, VillagerActivity.Type.BEHAVIOR_STOP, "test", 3L, work);
            VillagerActivityEvent.publish(villager, VillagerActivity.Type.BEHAVIOR_STOP, "test", 4L, Map.of());
            VillagerActivityEvent.publish(villager, VillagerActivity.Type.BEHAVIOR_STOP, "test", 5L, work);
            VillagerActivityEvent.publish(other, VillagerActivity.Type.BEHAVIOR_STOP, "test", 6L, work);
        } finally {
            MinecraftForge.EVENT_BUS.unregister(listener);
        }

        assertEquals(10L, totals.getItemsCarried());
        assertEquals(26L, totals.getDifficultyCompleted());
        assertEquals(1.0, totals.getHungerGained());
        assertEquals(5L, otherTotals.getItemsCarried());
        verify(villager, never()).getEventLog();

        VillagerActivityTotals reloaded = new VillagerActivityTotals();
        reloaded.deserializeNBT(totals.serializeNBT());
        assertEquals(10L, reloaded.getItemsCarried());
        assertEquals(26L, reloaded.getDifficultyCompleted());
        assertEquals(1.0, reloaded.getHungerGained());

        reloaded.deserializeNBT(new CompoundTag());
        assertEquals(0L, reloaded.getItemsCarried());
        assertEquals(0L, reloaded.getDifficultyCompleted());
        assertEquals(0.0, reloaded.getHungerGained());
    }

    private static Villager mockVillager(VillagerActivityTotals totals) {
        Villager villager = mock(Villager.class);
        when(villager.getUUID()).thenReturn(UUID.randomUUID());
        when(villager.getActivityTotals()).thenReturn(totals);
        return villager;
    }
}
