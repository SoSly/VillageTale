package org.sosly.villagetale.event;

import org.sosly.villagetale.config.CommonConfig;

public class VillagerEventLogHandler {
    public static void record(VillagerActivityEvent event) {
        event.getVillager().getEventLog().record(event.getActivity(), CommonConfig.villagerEventLogCapacity);
    }
}
