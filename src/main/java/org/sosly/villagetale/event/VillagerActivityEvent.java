package org.sosly.villagetale.event;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.data.VillagerActivity;
import org.sosly.villagetale.entity.Villager;

public class VillagerActivityEvent {
    private static final List<Consumer<VillagerActivityEvent>> LISTENERS = new CopyOnWriteArrayList<>();
    private static final Consumer<VillagerActivityEvent> LOG = VillagerEventLogHandler::record;
    private static final Consumer<VillagerActivityEvent> TOTALS = VillagerActivityTotalsHandler::record;
    private final Villager villager;
    private final VillagerActivity activity;

    public static void startRecording() {
        register(LOG);
        register(TOTALS);
    }

    public static void stopRecording() {
        unregister(LOG);
        unregister(TOTALS);
    }

    public static void register(Consumer<VillagerActivityEvent> listener) {
        LISTENERS.add(listener);
    }

    public static void unregister(Consumer<VillagerActivityEvent> listener) {
        LISTENERS.remove(listener);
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
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, identifier);
        VillagerActivity activity = new VillagerActivity(type, timestamp, id, villager.getUUID(), data);
        VillagerActivityEvent event = new VillagerActivityEvent(villager, activity);
        for (Consumer<VillagerActivityEvent> listener : LISTENERS) {
            listener.accept(event);
        }
    }
}
