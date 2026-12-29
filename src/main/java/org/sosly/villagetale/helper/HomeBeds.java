package org.sosly.villagetale.helper;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.data.Resident;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.zone.type.Home;

public final class HomeBeds {
    private HomeBeds() {}

    @Nullable
    public static BlockPos head(BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof BedBlock)) {
            return null;
        }
        return state.getValue(BedBlock.PART) == BedPart.HEAD ? pos : pos.relative(state.getValue(BedBlock.FACING));
    }

    public static boolean isHead(BlockState state) {
        return state.getBlock() instanceof BedBlock && state.getValue(BedBlock.PART) == BedPart.HEAD;
    }

    @Nullable
    public static IVillageZone zoneAt(IVillageCapability village, BlockPos bed) {
        Optional<Resident> owner = village.getResidents().values().stream().filter(person -> bed.equals(person.bed())).findFirst();
        return village.getZones().stream().filter(zone -> zone.getType() instanceof Home && zone.containsPosition(bed))
                .filter(zone -> owner.isEmpty() || zone.getUUID().equals(owner.get().home()))
                .min(Comparator.comparing(IVillageZone::getUUID)).orElse(null);
    }

    public static void resolve(ServerLevel level, Villager villager) {
        IVillageCapability village = villager.getVillage().map(id -> VillagesHelper.getVillageCapability(level, id)).orElse(null);
        Resident resident = village == null ? null : village.getResidents().get(villager.getUUID());
        if (resident == null || resident.home() == null) {
            villager.rememberBed(null);
            return;
        }
        IVillageZone home = village.getZones().stream().filter(zone -> resident.home().equals(zone.getUUID())
                && zone.getType() instanceof Home).findFirst().orElse(null);
        if (home == null) {
            villager.rememberBed(null);
            return;
        }
        BlockPos bed = select(level, village, home, resident, villager);
        if (!Objects.equals(bed, resident.bed())) {
            village.putResident(resident.withBed(bed));
        } else if (!Objects.equals(bed, villager.getHome())) {
            villager.rememberBed(bed);
        }
    }

    @Nullable
    static BlockPos select(ServerLevel level, IVillageCapability village, IVillageZone home, Resident resident, Villager villager) {
        BlockPos bed = resident.bed();
        if (bed != null && home.containsPosition(bed) && (!villager.getBrain().isActive(Activity.REST) || isHead(level.getBlockState(bed)))) {
            return bed;
        }
        BlockPos from = villager.blockPosition();
        Set<BlockPos> taken = new HashSet<>();
        for (Resident other : village.getResidents().values()) {
            if (other.bed() != null) {
                taken.add(other.bed());
            }
        }
        return home.getAvailableClaims(level.getGameTime(), Optional.of(state -> isHead(state) && !state.getValue(BedBlock.OCCUPIED)))
                .stream().filter(pos -> !taken.contains(pos)).min(Comparator.comparingDouble(from::distSqr)).orElse(null);
    }
}
