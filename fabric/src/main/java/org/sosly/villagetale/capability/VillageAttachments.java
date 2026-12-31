package org.sosly.villagetale.capability;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.capability.village.VillageCapability;
import org.sosly.villagetale.capability.villages.VillagesCapability;

public final class VillageAttachments {
    private static final AttachmentType<VillageCapability> VILLAGE = AttachmentRegistry.createPersistent(
            ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "village"), Capabilities.VILLAGE);
    private static final AttachmentType<VillagesCapability> VILLAGES = AttachmentRegistry.createPersistent(
            ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "villages"), Capabilities.VILLAGES);

    private static final AttachmentType<CompoundTag> COOLDOWNS = AttachmentRegistry.createPersistent(
            ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "cooldowns"), CompoundTag.CODEC);

    public static CompoundTag cooldowns(Entity animal) {
        return animal.getAttachedOrCreate(COOLDOWNS, CompoundTag::new);
    }

    private VillageAttachments() {}

    public static void register() {}

    static VillageCapability village(LevelChunk chunk) {
        return chunk.getAttachedOrCreate(VILLAGE, VillageCapability::new);
    }

    static VillagesCapability villages(Level level) {
        return level.getAttachedOrCreate(VILLAGES, VillagesCapability::new);
    }

    static void removeVillage(LevelChunk chunk) {
        chunk.removeAttached(VILLAGE);
    }
}
