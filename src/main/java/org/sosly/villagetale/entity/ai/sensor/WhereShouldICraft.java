package org.sosly.villagetale.entity.ai.sensor;

import com.google.common.collect.ImmutableSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.schedule.Activity;
import org.jetbrains.annotations.NotNull;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.CraftingOrder;
import org.sosly.villagetale.helper.VillagesHelper;

public class WhereShouldICraft extends VillagerSensor {
    public WhereShouldICraft() {
        super("where_should_i_craft");
    }

    @Override
    protected void doTick(@NotNull ServerLevel level, @NotNull Villager villager) {
        CraftingOrder order = CraftingOrder.current(villager);
        if (order == null || !villager.getBrain().isActive(Activity.WORK)) {
            return;
        }

        IVillageZone zone = VillagesHelper.getWorkplaceZone(level, villager);
        if (zone == null) {
            return;
        }

        if (!zone.containsPosition(villager.blockPosition())) {
            return;
        }

        List<BlockPos> stations = zone.getAvailableClaims(level.getGameTime(),
                Optional.of(villager.getProfession().getWorkstationFilter(order.recipe())));
        if (stations.isEmpty()) {
            observe(level, villager, "unavailable");
            return;
        }

        int stationPicker = level.getRandom().nextInt(stations.size());
        villager.getBrain().setMemoryWithExpiry(MemoryModuleTypes.NEAREST_WORKSTATION.get(),
                stations.get(stationPicker), 600L);
        observe(level, villager, "ready");
    }

    @Override
    public @NotNull Set<MemoryModuleType<?>> requires() {
        return ImmutableSet.of(
            MemoryModuleTypes.NEAREST_WORKSTATION.get()
        );
    }
}
