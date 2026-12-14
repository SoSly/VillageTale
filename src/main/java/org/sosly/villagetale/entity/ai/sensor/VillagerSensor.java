package org.sosly.villagetale.entity.ai.sensor;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.sensing.Sensor;
import org.sosly.villagetale.data.VillagerActivity;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.event.VillagerActivityEvent;

abstract class VillagerSensor extends Sensor<Villager> {
    private final String identifier;
    private final Map<String, Map<String, Object>> previousResults = new HashMap<>();

    protected VillagerSensor(String identifier) {
        this.identifier = identifier;
    }

    protected VillagerSensor(String identifier, int scanRate) {
        super(scanRate);
        this.identifier = identifier;
    }

    protected final void observe(ServerLevel level, Villager villager, String result) {
        observe(level, villager, "", result);
    }

    protected final void observe(ServerLevel level, Villager villager, String subject, String result) {
        observe(level, villager, subject, Map.of(VillagerActivity.RESULT, result));
    }

    protected final void observeNamed(ServerLevel level, Villager villager, String result, String targetName) {
        observe(level, villager, "", Map.of(VillagerActivity.RESULT, result, VillagerActivity.TARGET_NAME, targetName));
    }

    private void observe(ServerLevel level, Villager villager, String subject, Map<String, Object> result) {
        if (result.equals(previousResults.put(subject, result))) {
            return;
        }
        VillagerActivityEvent.publish(villager, VillagerActivity.Type.OBSERVATION, identifier, level.getGameTime(), result);
    }

    protected final void resetObservation() {
        previousResults.clear();
    }
}
