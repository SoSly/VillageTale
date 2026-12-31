package org.sosly.villagetale.data;

import io.netty.buffer.Unpooled;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VillagerActivityTextTest {
    @Test
    void itemCountSurvivesNetworkEncodingAsATranslationArgument() {
        VillagerActivity activity = activity(VillagerActivity.Type.BEHAVIOR_STOP, "put_in_container",
            Map.of(VillagerActivity.ITEMS_CARRIED, 7));
        Component text = roundTrip(VillagerActivityText.format(activity));
        TranslatableContents event = (TranslatableContents) text.getContents();
        TranslatableContents detail = (TranslatableContents) text.getSiblings().get(1).getContents();
        assertEquals("villagetale.event.behavior_stop.put_in_container", event.getKey());
        assertEquals("villagetale.event.detail.items_carried", detail.getKey());
        assertEquals("7", detail.getArgs()[0].toString());
    }

    @Test
    void observationUsesLocalizedResultAndItemName() {
        VillagerActivity activity = activity(VillagerActivity.Type.OBSERVATION, "what_should_be_crafted",
            Map.of(VillagerActivity.RESULT, "ready", VillagerActivity.TARGET_NAME, "item.minecraft.bread"));
        Component expected = Component.translatable("villagetale.event.observation.what_should_be_crafted",
            Component.translatable("villagetale.event.observation.what_should_be_crafted.ready",
                Component.translatable("item.minecraft.bread")));
        assertEquals(expected, roundTrip(VillagerActivityText.format(activity)));
    }

    private Component roundTrip(Component message) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC.encode(buffer, message);
            return ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC.decode(buffer);
        } finally {
            buffer.release();
        }
    }

    private VillagerActivity activity(VillagerActivity.Type type, String identifier, Map<String, Object> data) {
        return new VillagerActivity(type, 0, ResourceLocation.fromNamespaceAndPath("villagetale", identifier), UUID.randomUUID(), data);
    }
}
