package org.sosly.villagetale.data;

import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.data.ResidentRecord.Entry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResidentRecordTest {
    @Test
    void emptyLogStillHasAStartingPageAfterStats() {
        ResidentRecord record = record(0);
        assertEquals(2, record.pages());
        assertTrue(record.entries(1).isEmpty());
        assertEquals(2, record(11).pages());
    }

    @Test
    void roundTripKeepsHalfIconsProblemsAndOneEntryOnLastPage() {
        ResidentRecord original = record(23);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            original.write(buffer);
            ResidentRecord decoded = ResidentRecord.read(buffer);
            assertEquals(original, decoded);
            assertEquals(4, decoded.pages());
            assertEquals(original.log().subList(0, 11), decoded.entries(1));
            assertEquals(original.log().subList(11, 22), decoded.entries(2));
            assertEquals(List.of(original.log().get(22)), decoded.entries(3));
        } finally {
            buffer.release();
        }
    }

    @Test
    void distinguishesActionableObservationsFromRoutineOnes() {
        assertTrue(observation("is_item_in_storage", "missing").needsAttention());
        assertTrue(observation("what_should_i_mine", "upgrade").needsAttention());
        assertFalse(observation("is_wandering_animal", "missing").needsAttention());
        assertFalse(observation("has_workstation_output", "empty").needsAttention());
    }

    private VillagerActivity observation(String key, String result) {
        return new VillagerActivity(VillagerActivity.Type.OBSERVATION, 0, ResourceLocation.fromNamespaceAndPath("villagetale", key),
                UUID.randomUUID(), Map.of(VillagerActivity.RESULT, result));
    }

    private ResidentRecord record(int count) {
        List<Entry> log = IntStream.range(0, count).mapToObj(i -> new Entry(Component.literal("event " + i), i == 0)).toList();
        return new ResidentRecord(7, UUID.randomUUID(), 19, 20, 3, 1, 7, log);
    }
}
