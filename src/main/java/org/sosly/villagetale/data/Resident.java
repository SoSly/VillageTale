package org.sosly.villagetale.data;

import java.util.Objects;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.sosly.villagetale.profession.professions.Commoner;
import org.sosly.villagetale.profession.professions.Porter;

public record Resident(UUID id, String name, ResourceLocation profession, @Nullable UUID home, @Nullable UUID workplace,
                       @Nullable BlockPos bed) {
    public Resident(UUID id, String name, ResourceLocation profession, @Nullable UUID home, @Nullable UUID workplace) {
        this(id, name, profession, home, workplace, null);
    }

    public Resident withName(String next) {
        return new Resident(id, next, profession, home, workplace, bed);
    }

    public Resident withProfession(ResourceLocation next) {
        return profession.equals(next) ? this : new Resident(id, name, next, home, null, bed);
    }

    public Resident withHome(@Nullable UUID zone) {
        return Objects.equals(home, zone) ? this : new Resident(id, name, profession, zone, workplace);
    }

    public Resident withWorkplace(@Nullable UUID zone) {
        return new Resident(id, name, profession, home, zone, bed);
    }

    public Resident withBed(@Nullable BlockPos pos) {
        return new Resident(id, name, profession, home, workplace, pos);
    }

    public boolean assignedTo(UUID zone) {
        return zone.equals(home) || zone.equals(workplace);
    }

    public boolean requiresWorkplace() {
        return !Commoner.ID.equals(profession) && !Porter.ID.equals(profession);
    }

    public boolean unemployed() {
        return Commoner.ID.equals(profession) || requiresWorkplace() && workplace == null;
    }

    public boolean needsAttention() {
        return home == null || unemployed();
    }

    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("villager", id);
        tag.putString("name", name);
        tag.putString("profession", profession.toString());
        if (home != null) {
            tag.putUUID("home", home);
        }
        if (workplace != null) {
            tag.putUUID("workplace", workplace);
        }
        if (bed != null) {
            tag.putLong("bed", bed.asLong());
        }
        return tag;
    }

    public static Resident deserializeNBT(CompoundTag tag) {
        return new Resident(tag.getUUID("villager"), tag.getString("name"), ResourceLocation.parse(tag.getString("profession")),
                tag.hasUUID("home") ? tag.getUUID("home") : null, tag.hasUUID("workplace") ? tag.getUUID("workplace") : null,
                tag.contains("bed") ? BlockPos.of(tag.getLong("bed")) : null);
    }
}
