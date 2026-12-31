package org.sosly.villagetale.data;

import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.entity.Villager;

public record ResidentRecord(int entityId, UUID village, int health, int hunger, int physique, int intellect, int endurance, List<Entry> log) {
    private static final int ROWS = 11;

    public record Entry(Component text, boolean problem) {}

    public static ResidentRecord collect(Villager resident, UUID village) {
        VillagerStats stats = resident.getStats();
        List<Entry> entries = resident.getEventLog().newestFirst(CommonConfig.villagerEventLogCapacity).stream()
                .map(event -> new Entry(VillagerActivityText.format(event), event.needsAttention())).toList();
        return new ResidentRecord(resident.getId(), village, Math.round(20 * resident.getHealth() / resident.getMaxHealth()),
                resident.getFoodData().getFoodLevel(), stats.getPhysique(), stats.getIntellect(), stats.getEndurance(), entries);
    }

    public int pages() {
        return 1 + Math.max(1, (log.size() + ROWS - 1) / ROWS);
    }

    public List<Entry> entries(int page) {
        int first = (page - 1) * ROWS;
        return log.subList(first, Math.min(first + ROWS, log.size()));
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeVarInt(entityId);
        buffer.writeUUID(village);
        buffer.writeByte(health);
        buffer.writeByte(hunger);
        buffer.writeByte(physique);
        buffer.writeByte(intellect);
        buffer.writeByte(endurance);
        buffer.writeCollection(log, (out, entry) -> {
            ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC.encode(out, entry.text());
            out.writeBoolean(entry.problem());
        });
    }

    public static ResidentRecord read(FriendlyByteBuf buffer) {
        return new ResidentRecord(buffer.readVarInt(), buffer.readUUID(), buffer.readByte(), buffer.readByte(), buffer.readByte(),
                buffer.readByte(), buffer.readByte(), buffer.readList(in -> new Entry(ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC.decode(in), in.readBoolean())));
    }
}
