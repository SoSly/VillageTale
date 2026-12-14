package org.sosly.villagetale.data;

import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;

public record VillagerActivity(Type type, long timestamp, ResourceLocation identifier, UUID villager, Map<String, Object> data) {
    public static final String DIFFICULTY = "difficulty";
    public static final String ITEMS_CARRIED = "items_carried";
    public static final String HUNGER_GAINED = "hunger_gained";
    public static final String RESULT = "result";
    public static final String TARGET_NAME = "target_name";

    public VillagerActivity {
        data = Map.copyOf(data);
    }

    public enum Type {
        BEHAVIOR_START,
        BEHAVIOR_STOP,
        OBSERVATION
    }
}
