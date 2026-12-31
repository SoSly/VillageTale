package org.sosly.villagetale.event;


public class VillagerActivityTotalsHandler {
    public static void record(VillagerActivityEvent event) {
        event.getVillager().getActivityTotals().record(event.getActivity());
    }
}
