package org.sosly.villagetale.entity.ai.sensor;

import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.schedule.Activity;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.api.capability.IVillagesCapability;
import org.sosly.villagetale.capability.Capabilities;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.mine.MinePlanner;
import org.sosly.villagetale.zone.type.MineEntrance;

public class IsMine extends VillagerSensor {
    public IsMine() {
        super("is_mine", 100);
    }

    @Override
    protected void doTick(ServerLevel level, Villager villager) {
        var brain = villager.getBrain();
        if (!brain.isActive(Activity.WORK) || brain.hasMemoryValue(MemoryModuleTypes.BUSY.get())) {
            return;
        }
        IVillageZone entrance = VillagesHelper.getWorkplaceZone(level, villager);
        if (entrance == null || !(entrance.getType() instanceof MineEntrance)) {
            clear(villager);
            return;
        }
        if (InventoryHelper.getItem(villager, stack -> stack.is(ItemTags.PICKAXES)).isEmpty()) {
            return;
        }
        UUID villageId = villager.getVillage().orElseThrow();
        IVillagesCapability villages = level.getCapability(Capabilities.VILLAGES_CAPABILITY).orElse(null);
        IVillageCapability village = VillagesHelper.getVillageCapability(level, villageId);
        VillageInfo info = villages == null ? null : villages.getVillageById(villageId);
        if (village == null || info == null) {
            clear(villager);
            return;
        }
        MinePlanner.Assignment assignment = new MinePlanner(level, info, village, entrance).assign();
        observe(level, villager, assignment.reason());
        if (assignment.room() == null) {
            clear(villager);
            return;
        }
        UUID room = assignment.room().getUUID();
        if (brain.getMemory(MemoryModuleTypes.CURRENT_STRUCTURE.get()).filter(room::equals).isEmpty()) {
            clear(villager);
            brain.setMemory(MemoryModuleTypes.CURRENT_STRUCTURE.get(), room);
        }
    }

    private void clear(Villager villager) {
        villager.getBrain().eraseMemory(MemoryModuleTypes.CURRENT_STRUCTURE.get());
        villager.getBrain().eraseMemory(MemoryModuleTypes.WHICH_BLOCK_TO_BUILD.get());
    }

    @Override
    public Set<MemoryModuleType<?>> requires() {
        return Set.of(MemoryModuleTypes.WORK_ZONE.get(), MemoryModuleTypes.BUSY.get(),
                MemoryModuleTypes.CURRENT_STRUCTURE.get(), MemoryModuleTypes.WHICH_BLOCK_TO_BUILD.get());
    }
}
