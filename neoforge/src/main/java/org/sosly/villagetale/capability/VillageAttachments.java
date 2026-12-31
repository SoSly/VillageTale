package org.sosly.villagetale.capability;

import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.capability.village.VillageCapability;
import org.sosly.villagetale.capability.villages.VillagesCapability;

public final class VillageAttachments {
    private static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, VillageTale.MOD_ID);
    private static final Supplier<AttachmentType<VillageCapability>> VILLAGE = TYPES.register("village",
            () -> AttachmentType.builder(VillageCapability::new).serialize(Capabilities.VILLAGE).build());
    private static final Supplier<AttachmentType<VillagesCapability>> VILLAGES = TYPES.register("villages",
            () -> AttachmentType.builder(VillagesCapability::new).serialize(Capabilities.VILLAGES).build());

    public static CompoundTag cooldowns(Entity animal) {
        return animal.getPersistentData();
    }

    private VillageAttachments() {}

    public static void register(IEventBus bus) {
        TYPES.register(bus);
    }

    static VillageCapability village(LevelChunk chunk) {
        return chunk.getData(VILLAGE);
    }

    static VillagesCapability villages(Level level) {
        return level.getData(VILLAGES);
    }

    static void removeVillage(LevelChunk chunk) {
        chunk.removeData(VILLAGE);
    }
}
