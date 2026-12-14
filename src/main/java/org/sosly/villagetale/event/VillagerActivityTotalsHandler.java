package org.sosly.villagetale.event;

import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.sosly.villagetale.VillageTale;

@Mod.EventBusSubscriber(modid = VillageTale.MOD_ID)
public class VillagerActivityTotalsHandler {
    @SubscribeEvent
    public static void record(VillagerActivityEvent event) {
        event.getVillager().getActivityTotals().record(event.getActivity());
    }
}
