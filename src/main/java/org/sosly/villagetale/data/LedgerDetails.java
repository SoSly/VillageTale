package org.sosly.villagetale.data;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import org.sosly.villagetale.api.IProfession;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.IZoneType;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.profession.ProfessionRegistry;
import org.sosly.villagetale.zone.type.AbstractZoneType;
import org.sosly.villagetale.zone.type.Foundry;
import org.sosly.villagetale.zone.type.Home;
import org.sosly.villagetale.zone.type.Kitchen;
import org.sosly.villagetale.zone.type.Mineshaft;
import org.sosly.villagetale.zone.type.Smithy;
import org.sosly.villagetale.zone.type.Tannery;
import org.sosly.villagetale.zone.type.Woodshop;

public record LedgerDetails(VillageInfo info, ResourceLocation dimension, CompoundTag zones) {
    private static final Set<ResourceLocation> WORKSHOPS = Set.of(Foundry.ID, Kitchen.ID, Smithy.ID, Tannery.ID, Woodshop.ID);

    public static LedgerDetails collect(ServerLevel level, VillageInfo info, IVillageCapability village) {
        CompoundTag zones = new CompoundTag();
        for (IVillageZone zone : village.getZones()) {
            if (zone.getType() instanceof Mineshaft) {
                continue;
            }
            CompoundTag details = new CompoundTag();
            details.put("jobs", ids(ProfessionRegistry.INSTANCE.getProfessions().stream()
                    .filter(job -> job.isValidWorkZone(zone)).map(IProfession::getID).toList()));
            writeFilters(zone.getType(), details);
            if (zone.getType() instanceof Home) {
                details.putInt("count", zone.getShape().getPOIs(pos -> level.getBlockState(pos)
                        .getOptionalValue(BedBlock.PART).orElse(null) == BedPart.HEAD).size());
            } else if (WORKSHOPS.contains(zone.getType().getID())) {
                details.putInt("count", zone.getShape().getPOIs(pos -> zone.getType().isPOI(level, pos)).size());
            }
            zones.put(zone.getUUID().toString(), details);
        }
        return new LedgerDetails(info, level.dimension().location(), zones);
    }

    private static void writeFilters(IZoneType zoneType, CompoundTag details) {
        if (!(zoneType instanceof AbstractZoneType type)) {
            return;
        }
        if (type.supportsItemFilters()) {
            details.put("items", ids(type.getItemFilter().getAllItemIds()));
        }
        if (type.supportsEntityFilters()) {
            details.put("entities", ids(type.getEntityFilter()));
        }
    }

    private static ListTag ids(Collection<ResourceLocation> values) {
        ListTag result = new ListTag();
        values.forEach(value -> result.add(StringTag.valueOf(value.toString())));
        return result;
    }

    public int count(UUID zone) {
        CompoundTag details = zones.getCompound(zone.toString());
        return details.contains("count") ? details.getInt("count") : -1;
    }

    public boolean has(UUID zone, String key) {
        return zones.getCompound(zone.toString()).contains(key);
    }

    public List<ResourceLocation> choices(UUID zone, String key) {
        return zones.getCompound(zone.toString()).getList(key, Tag.TAG_STRING).stream()
                .map(Tag::getAsString).map(ResourceLocation::parse).toList();
    }

    public CompoundTag serializeNBT() {
        CompoundTag tag = info.serializeNBT();
        tag.putString("dimension", dimension.toString());
        tag.put("details", zones);
        return tag;
    }

    public static LedgerDetails deserializeNBT(CompoundTag tag) {
        return new LedgerDetails(VillageInfo.deserializeNBT(tag), ResourceLocation.parse(tag.getString("dimension")), tag.getCompound("details"));
    }
}
