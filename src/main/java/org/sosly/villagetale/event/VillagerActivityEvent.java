package org.sosly.villagetale.event;

import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.Event;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.data.VillagerActivity;
import org.sosly.villagetale.entity.Villager;

public class VillagerActivityEvent extends Event {
    private final Villager villager;
    private final VillagerActivity activity;

    /** Required for Forge listener discovery without its event class transformer. */
    public VillagerActivityEvent() {
        this(null, null);
    }

    private VillagerActivityEvent(Villager villager, VillagerActivity activity) {
        this.villager = villager;
        this.activity = activity;
    }

    public Villager getVillager() {
        return villager;
    }

    public VillagerActivity getActivity() {
        return activity;
    }

    public static void publishOneShot(LivingEntity entity, String identifier, long timestamp) {
        if (!(entity instanceof Villager villager)) {
            return;
        }
        publish(villager, VillagerActivity.Type.BEHAVIOR_START, identifier, timestamp, Map.of());
        publish(villager, VillagerActivity.Type.BEHAVIOR_STOP, identifier, timestamp, Map.of());
    }

    public static void publish(Villager villager, VillagerActivity.Type type, String identifier, long timestamp, Map<String, Object> data) {
        ResourceLocation id = new ResourceLocation(VillageTale.MOD_ID, identifier);
        VillagerActivity activity = new VillagerActivity(type, timestamp, id, villager.getUUID(), data);
        MinecraftForge.EVENT_BUS.post(new VillagerActivityEvent(villager, activity));
    }
}
