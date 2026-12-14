package org.sosly.villagetale.entity.ai.sensor;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.data.VillagerActivity;
import org.sosly.villagetale.data.VillagerEventLog;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.event.VillagerActivityEvent;
import org.sosly.villagetale.event.VillagerEventLogHandler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VillagerSensorTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        MinecraftForge.EVENT_BUS.start();
    }

    @Test
    void publishesOnlyChangedResultsToTheForgeSubscriber() {
        ServerLevel level = mock(ServerLevel.class);
        Villager villager = mock(Villager.class);
        VillagerEventLog log = new VillagerEventLog();
        UUID id = UUID.randomUUID();
        when(villager.getUUID()).thenReturn(id);
        when(villager.getEventLog()).thenReturn(log);
        when(level.getGameTime()).thenReturn(42L);

        VillagerSensor sensor = new VillagerSensor("test") {
            @Override
            protected void doTick(ServerLevel level, Villager villager) {
            }

            @Override
            public Set<MemoryModuleType<?>> requires() {
                return Set.of();
            }
        };

        Consumer<VillagerActivityEvent> listener = VillagerEventLogHandler::record;
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, VillagerActivityEvent.class, listener);
        try {
            sensor.observe(level, villager, "empty");
            sensor.observe(level, villager, "empty");
            sensor.observe(level, villager, "full");
        } finally {
            MinecraftForge.EVENT_BUS.unregister(listener);
        }

        List<VillagerActivity> snapshot = log.newestFirst(10);
        assertEquals(2, snapshot.size());
        assertEquals(VillagerActivity.Type.OBSERVATION, snapshot.get(0).type());
        assertEquals(id, snapshot.get(0).villager());
        assertEquals(42L, snapshot.get(0).timestamp());
        assertEquals("villagetale:test", snapshot.get(0).identifier().toString());
        assertEquals("full", snapshot.get(0).data().get(VillagerActivity.RESULT));
        assertEquals("empty", snapshot.get(1).data().get(VillagerActivity.RESULT));
    }
}
