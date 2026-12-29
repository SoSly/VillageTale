package org.sosly.villagetale.entity.ai.sensor;

import com.google.common.collect.ImmutableSet;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.IWantedItem;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.StorageSearch;
import org.sosly.villagetale.entity.ai.ToolReplacements;
import org.sosly.villagetale.entity.ai.ToolReplacements.Status;

public class HasTool extends VillagerSensor {

    public HasTool() {
        super("has_tool", 200);
    }

    @Override
    protected void doTick(ServerLevel level, Villager villager) {
        List<IWantedItem> requiredTools = villager.getProfession().getTools();
        if (requiredTools.isEmpty()) {
            return;
        }
        var brain = villager.getBrain();
        boolean missing = false;
        boolean waiting = false;
        for (IWantedItem tool : requiredTools) {
            Status status = ToolReplacements.check(level, villager, tool);
            if (status == Status.WAITING) {
                waiting = true;
            }
            if (status != Status.MISSING) {
                continue;
            }
            missing = true;
            if (!brain.hasMemoryValue(MemoryModuleTypes.WANTED_ITEM.get()) && StorageSearch.request(brain, tool, level.getGameTime())) {
                VillageTale.LOGGER.debug("HasTool set WANTED_ITEM to PROFESSION_TOOL for villager {}", villager.getId());
            }
        }
        if (missing) {
            observe(level, villager, "missing");
            return;
        }
        if (!waiting) {
            observe(level, villager, "ready");
        }
        if (brain.getMemory(MemoryModuleTypes.WANTED_ITEM.get()).filter(requiredTools::contains).isPresent()) {
            brain.eraseMemory(MemoryModuleTypes.WANTED_ITEM.get());
            VillageTale.LOGGER.debug("HasTool cleared WANTED_ITEM for villager {}", villager.getId());
        }
    }

    @Override
    public Set<MemoryModuleType<?>> requires() {
        return ImmutableSet.of(
            MemoryModuleTypes.WANTED_ITEM.get(),
            MemoryModuleTypes.COULD_NOT_FIND_ITEM.get(),
            MemoryModuleTypes.ALREADY_SCANNED_STORAGES.get(),
            MemoryModuleTypes.FOUND_ITEM.get()
        );
    }
}
