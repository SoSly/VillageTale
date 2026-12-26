package org.sosly.villagetale.entity.ai.behavior;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.StairBlock;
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
        if (TakeBreak.isDue(villager, level.getGameTime())) {
            IVillageZone entrance = VillagesHelper.getWorkplaceZone(level, villager);
            if (entrance == null || TakeBreak.atEntrance(villager.blockPosition(), entrance.getStartPosition())) {
                return false;
            }
            IVillageCapability village = VillagesHelper.getVillageCapability(level, villager.getVillage().orElseThrow());
            destination = returnWaypoint(level, village.getZones(), entrance, villager.getOnPos().above());
            return true;
        }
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
        destination = waypoint(level, village.getZones(), work.zone(), feet, supplies ? null : approach.pos());
        return destination != null && !destination.equals(feet);
    }

    static BlockPos returnWaypoint(BlockGetter level, List<IVillageZone> zones, IVillageZone entrance, BlockPos feet) {
        IVillageZone here = roomAt(zones, entrance.getUUID(), feet);
        if (here != null) {
            return outside(here, (Mineshaft) here.getType());
        }
        BlockPos origin = entrance.getStartPosition();
        return level.getBlockState(origin).isAir() ? origin : origin.above();
    }

    private static IVillageZone roomAt(List<IVillageZone> zones, UUID entrance, BlockPos feet) {
        IVillageZone here = null;
        for (IVillageZone zone : zones) {
            if (!(zone.getType() instanceof Mineshaft shaft) || !shaft.entrance().equals(entrance)) {
                continue;
            }
            if (zone.containsPosition(feet)) {
                return zone;
            }
            if (here == null && zone.containsPosition(feet.below())) {
                here = zone;
            }
        }
        return here;
    }

    static BlockPos waypoint(BlockGetter level, List<IVillageZone> zones, IVillageZone target, BlockPos feet, BlockPos approach) {
        // A deep mine exceeds the navigation search radius. Follow the saved parent links one room at a time.
        UUID entrance = ((Mineshaft) target.getType()).entrance();
        IVillageZone here = roomAt(zones, entrance, feet);
        if (approach == null) {
            return here == null ? null : outside(here, (Mineshaft) here.getType());
        }
        if (here == target || feet.equals(approach)) {
            return approach;
        }
        Map<UUID, IVillageZone> rooms = new HashMap<>();
        for (IVillageZone zone : zones) {
            if (zone.getType() instanceof Mineshaft shaft && shaft.entrance().equals(entrance)) {
                rooms.put(zone.getUUID(), zone);
            }
        }
        UUID from = here == null ? entrance : here.getUUID();
        for (IVillageZone next = target; next != null;) {
            Mineshaft shaft = (Mineshaft) next.getType();
            if (shaft.parent().equals(from)) {
                BlockPos goal = next == target ? approach : inside(next, shaft);
                return here == null ? viaEntrance(level, next, shaft, feet, goal) : goal;
            }
            next = rooms.get(shaft.parent());
        }
        return here == null ? null : outside(here, (Mineshaft) here.getType());
    }

    private static BlockPos viaEntrance(BlockGetter level, IVillageZone room, Mineshaft shaft, BlockPos feet, BlockPos goal) {
        BlockPos top = MineLayout.top(MineLayout.origin(room), shaft.travel());
        BlockPos entry = level.getBlockState(top).getBlock() instanceof StairBlock ? top.above() : outside(room, shaft);
        return feet.equals(entry) ? goal : entry;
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
