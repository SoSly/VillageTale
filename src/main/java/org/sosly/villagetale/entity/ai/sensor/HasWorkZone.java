package org.sosly.villagetale.entity.ai.sensor;

import com.google.common.collect.ImmutableSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import org.jetbrains.annotations.NotNull;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.data.Resident;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.profession.professions.Commoner;

public class HasWorkZone extends VillagerSensor {
    public HasWorkZone() {
        super("has_work_zone", 200);
    }

    @Override
    protected void doTick(ServerLevel level, Villager villager) {
        if (villager.getVillage().isEmpty()) {
            return;
        }

        if (villager.getBrain().hasMemoryValue(MemoryModuleTypes.WORK_ZONE.get())) {
            observe(level, villager, "assigned");
            return;
        }

        if (villager.getProfession().getID().equals(Commoner.ID)) {
            return;
        }

        IVillageCapability village = VillagesHelper.getVillageCapability(level, villager.getVillage().get());
        if (village == null) {
            return;
        }

        Resident resident = village.getResidents().get(villager.getUUID());
        if (resident == null || resident.workplace() == null) {
            observe(level, villager, "missing");
            return;
        }
        Optional<IVillageZone> zone = village.getZones()
            .stream()
            .filter(z -> z.getUUID().equals(resident.workplace()))
            .filter(z -> villager.getProfession().isValidWorkZone(z))
            .findFirst();

        if (zone.isEmpty()) {
            observe(level, villager, "missing");
            return;
        }

        IVillageZone workZone = zone.get();
        villager.getBrain().setMemoryWithExpiry(MemoryModuleTypes.WORK_ZONE.get(), workZone.getUUID(), 200);
        
        GlobalPos workPos = GlobalPos.of(level.dimension(), workZone.getStartPosition());
        if (!villager.getBrain().hasMemoryValue(MemoryModuleTypes.WHICH_BLOCK_TO_BUILD.get())) {
            villager.getBrain().setMemoryWithExpiry(MemoryModuleTypes.WORK_POS.get(), workPos, 200);
        }

        observe(level, villager, "assigned");
        VillageTale.LOGGER.debug("HasWorkZone: " + villager + " at " + workPos);
    }

    @Override
    public @NotNull Set<MemoryModuleType<?>> requires() {
        return ImmutableSet.of(
            MemoryModuleTypes.WORK_ZONE.get(),
            MemoryModuleTypes.WORK_POS.get()
        );
    }
}
