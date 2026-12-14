package org.sosly.villagetale.event;

import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.config.CommonConfig;

@Mod.EventBusSubscriber(modid = VillageTale.MOD_ID)
public class VillagerEventLogHandler {
    @SubscribeEvent
    public static void record(VillagerActivityEvent event) {
        event.getVillager().getEventLog().record(event.getActivity(), CommonConfig.villagerEventLogCapacity);
    }
}
