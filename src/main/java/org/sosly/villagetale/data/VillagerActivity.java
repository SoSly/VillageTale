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

    public boolean needsAttention() {
        if (type != Type.OBSERVATION || !(data.get(RESULT) instanceof String result)) {
            return false;
        }
        return switch (identifier.getPath()) {
            case "has_work_zone", "has_tool", "is_item_in_storage" -> result.equals("missing");
            case "has_bed_in_home_zone", "where_should_i_craft", "is_fishable_water" -> result.equals("unavailable");
            case "requisition" -> !result.equals("waiting");
            case "has_food" -> result.equals("empty");
            case "has_resource", "has_fuel" -> result.equals("low");
            case "is_hungry" -> result.equals("starving");
            case "are_zone_memories_valid" -> result.endsWith("_changed");
            case "what_should_i_mine" -> result.equals("upgrade") || result.equals("tool") || result.equals("blocked");
            case "is_mine" -> !result.equals("working") && !result.equals("complete");
            default -> false;
        };
    }

    public enum Type {
        BEHAVIOR_START,
        BEHAVIOR_STOP,
        OBSERVATION
    }
}
