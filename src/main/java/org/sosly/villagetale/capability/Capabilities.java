package org.sosly.villagetale.capability;

import com.mojang.serialization.Codec;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.api.capability.IVillagesCapability;
import org.sosly.villagetale.capability.village.VillageCapability;
import org.sosly.villagetale.capability.villages.VillagesCapability;

public final class Capabilities {
    static final Codec<VillageCapability> VILLAGE = CompoundTag.CODEC.xmap(tag -> {
        VillageCapability village = new VillageCapability();
        village.loadWhenAttached(tag);
        return village;
    }, VillageCapability::serializeNBT);

    static final Codec<VillagesCapability> VILLAGES = CompoundTag.CODEC.xmap(tag -> {
        VillagesCapability villages = new VillagesCapability();
        villages.deserializeNBT(tag);
        return villages;
    }, VillagesCapability::serializeNBT);

    private Capabilities() {}

    public static Optional<IVillagesCapability> villages(Level level) {
        VillagesCapability villages = VillageAttachments.villages(level);
        if (villages == null) {
            return Optional.empty();
        }
        villages.setLevel(level);
        return Optional.of(villages);
    }

    public static Optional<IVillageCapability> village(LevelChunk chunk) {
        VillageCapability village = VillageAttachments.village(chunk);
        if (village == null) {
            return Optional.empty();
        }
        if (village.getChunk() != chunk) {
            village.setChunk(chunk);
        }
        return Optional.of(village);
    }

    public static void removeVillage(LevelChunk chunk) {
        VillageAttachments.removeVillage(chunk);
    }
}
