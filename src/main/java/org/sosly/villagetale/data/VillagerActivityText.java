package org.sosly.villagetale.data;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public class VillagerActivityText {
    public static Component format(VillagerActivity event) {
        String key = "villagetale.event." + event.type().name().toLowerCase(Locale.ROOT) + "." + event.identifier().getPath();
        if (event.type() == VillagerActivity.Type.OBSERVATION) {
            String resultKey = key + "." + event.data().get(VillagerActivity.RESULT);
            Component result = event.data().get(VillagerActivity.TARGET_NAME) instanceof String name
                ? Component.translatable(resultKey, Component.translatable(name))
                : Component.translatable(resultKey);
            return Component.translatable(key, result);
        }

        MutableComponent text = Component.translatable(key);
        if (event.data().get(VillagerActivity.ITEMS_CARRIED) instanceof Integer count) {
            text.append(" ").append(Component.translatable("villagetale.event.detail.items_carried", count));
        }
        if (event.data().get(VillagerActivity.HUNGER_GAINED) instanceof Float exhaustion && exhaustion > 0) {
            text.append(" ").append(Component.translatable("villagetale.event.detail.hunger_gained"));
        }
        return text;
    }
}
