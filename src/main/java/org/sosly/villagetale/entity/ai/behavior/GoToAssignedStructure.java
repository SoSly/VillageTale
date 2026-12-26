package org.sosly.villagetale.entity.ai.behavior;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.mine.MineLayout;
import org.sosly.villagetale.mine.MineWork;
import org.sosly.villagetale.zone.type.Mineshaft;

public class GoToAssignedStructure extends VillagerBehavior {
    private BlockPos destination;

    public GoToAssignedStructure() {
        super("go_to_assigned_structure", Map.of(
                MemoryModuleTypes.WORK_ZONE.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleTypes.BUSY.get(), MemoryStatus.VALUE_ABSENT,
                MemoryModuleType.WALK_TARGET, MemoryStatus.VALUE_ABSENT));
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, Villager villager) {
        var brain = villager.getBrain();
        boolean supplies = brain.hasMemoryValue(MemoryModuleTypes.WANTED_ITEM.get())
                || brain.hasMemoryValue(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get());
        BlockPos target = brain.getMemory(MemoryModuleTypes.WHICH_BLOCK_TO_BUILD.get()).orElse(null);
        if (!supplies && target == null) {
            return false;
        }
        MineWork work = MineWork.current(level, villager);
        if (work == null) {
            return false;
        }
        GlobalPos approach = brain.getMemory(MemoryModuleTypes.WORK_POS.get()).orElse(null);
        if (approach == null && !supplies) {
            return false;
        }
        IVillageCapability village = VillagesHelper.getVillageCapability(level, villager.getVillage().orElseThrow());
        BlockPos feet = work.feet(villager);
        destination = waypoint(village, work.zone(), feet, supplies ? null : approach.pos());
        return destination != null && !destination.equals(feet);
    }

    static BlockPos waypoint(IVillageCapability village, IVillageZone target, BlockPos feet, BlockPos approach) {
        // A deep mine exceeds the navigation search radius. Follow the saved parent links one room at a time.
        Map<UUID, IVillageZone> rooms = new HashMap<>();
        UUID entrance = ((Mineshaft) target.getType()).entrance();
        IVillageZone here = null;
        for (IVillageZone zone : village.getZones()) {
            if (zone.getType() instanceof Mineshaft shaft && shaft.entrance().equals(entrance)) {
                rooms.put(zone.getUUID(), zone);
                if (zone.containsPosition(feet)) {
                    here = zone;
                } else if (here == null && zone.containsPosition(feet.below())) {
                    here = zone;
                }
            }
        }
        if ((here == target && approach != null) || (here == null && ((Mineshaft) target.getType()).sequence() == 0)) {
            return approach;
        }
        if (approach != null) {
            UUID from = here == null ? entrance : here.getUUID();
            for (IVillageZone next = target; next != null;) {
                Mineshaft shaft = (Mineshaft) next.getType();
                if (shaft.parent().equals(from)) {
                    return next == target ? approach : inside(next, shaft);
                }
                next = rooms.get(shaft.parent());
            }
        }
        return here == null ? null : outside(here, (Mineshaft) here.getType());
    }

    private static BlockPos inside(IVillageZone room, Mineshaft shaft) {
        Direction travel = shaft.travel();
        if (shaft.descending()) {
            return MineLayout.top(MineLayout.origin(room), travel).relative(travel, MineLayout.HEIGHT).below(MineLayout.HEIGHT - 1);
        }
        return outside(room, shaft).relative(travel, 2);
    }

    private static BlockPos outside(IVillageZone room, Mineshaft shaft) {
        return MineLayout.landing(MineLayout.origin(room), shaft).above();
    }

    @Override
    protected void onStart(ServerLevel level, Villager villager, long gameTime) {
        villager.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, new WalkTarget(destination, 0.5F, 0), 200L);
    }
}
