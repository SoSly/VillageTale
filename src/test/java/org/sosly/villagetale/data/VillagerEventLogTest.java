package org.sosly.villagetale.data;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VillagerEventLogTest {
    private final VillagerEventLog log = new VillagerEventLog();
    private final UUID villager = UUID.randomUUID();

    @Test
    void keepsOnlyNewestEventsIncludingEventsInTheSameTick() {
        for (int i = 0; i < 10; i++) {
            log.record(activity(VillagerActivity.Type.BEHAVIOR_START, i), 10);
        }
        VillagerActivity stop = activity(VillagerActivity.Type.BEHAVIOR_STOP, 9);
        log.record(stop, 10);

        List<VillagerActivity> snapshot = log.newestFirst(10);
        assertEquals(10, snapshot.size());
        assertEquals(stop, snapshot.get(0));
        assertEquals(activity(VillagerActivity.Type.BEHAVIOR_START, 9), snapshot.get(1));
        assertEquals(1L, snapshot.get(9).timestamp());
    }

    @Test
    void loweringCapacityDropsOlderHistory() {
        for (int i = 0; i < 20; i++) {
            log.record(activity(VillagerActivity.Type.OBSERVATION, i), 20);
        }
        assertEquals(10, log.newestFirst(10).size());
        assertEquals(10L, log.newestFirst(20).get(9).timestamp());
    }

    @Test
    void snapshotsAreIndependentOfFutureWritesAndOtherLogs() {
        log.record(activity(VillagerActivity.Type.OBSERVATION, 0), 10);
        List<VillagerActivity> snapshot = log.newestFirst(10);
        log.record(activity(VillagerActivity.Type.OBSERVATION, 1), 10);

        assertEquals(List.of(activity(VillagerActivity.Type.OBSERVATION, 0)), snapshot);
        assertTrue(new VillagerEventLog().newestFirst(10).isEmpty());
    }

    @Test
    void eventCopiesMetadata() {
        Map<String, Object> data = new HashMap<>();
        data.put(VillagerActivity.ITEMS_CARRIED, 6);
        VillagerActivity event = new VillagerActivity(VillagerActivity.Type.BEHAVIOR_STOP, 0,
            ResourceLocation.fromNamespaceAndPath("villagetale", "get_from_container"), villager, data);
        data.clear();
        assertEquals(Map.of(VillagerActivity.ITEMS_CARRIED, 6), event.data());
    }

    private VillagerActivity activity(VillagerActivity.Type type, long timestamp) {
        return new VillagerActivity(type, timestamp, ResourceLocation.fromNamespaceAndPath("villagetale", "test"), villager, Map.of());
    }
}
