package org.sosly.villagetale.entity.ai.sensor;

import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import org.jetbrains.annotations.NotNull;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.HomeBeds;

public class HasBed extends VillagerSensor {
    public HasBed() {
        super("has_bed_in_home_zone", 200);
    }

    @Override
    protected void doTick(ServerLevel level, Villager villager) {
        if (!villager.getBrain().hasMemoryValue(MemoryModuleTypes.HOME_ZONE.get())) {
            return;
        }
        HomeBeds.resolve(level, villager);
        observe(level, villager, villager.getHome() == null ? "unavailable" : "claimed");
    }

    @Override
    public @NotNull Set<MemoryModuleType<?>> requires() {
        return Set.of(MemoryModuleTypes.HOME_ZONE.get(), MemoryModuleTypes.VILLAGE.get(), MemoryModuleType.HOME);
    }
}
