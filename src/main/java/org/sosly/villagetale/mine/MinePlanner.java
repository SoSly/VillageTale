package org.sosly.villagetale.mine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.helper.ZoneValidationHelper;
import org.sosly.villagetale.structure.StructurePlan;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.type.MineEntrance;
import org.sosly.villagetale.zone.type.Mineshaft;

public final class MinePlanner {
    private final ServerLevel level;
    private final VillageInfo info;
    private final IVillageCapability village;
    private final IVillageZone entrance;
    private final List<IVillageZone> rooms = new ArrayList<>();
    private final List<AABB> occupied = new ArrayList<>();

    public MinePlanner(ServerLevel level, VillageInfo info, IVillageCapability village, IVillageZone entrance) {
        this.level = level;
        this.info = info;
        this.village = village;
        this.entrance = entrance;
        for (IVillageZone zone : village.getZones()) {
            if (!(zone.getType() instanceof Mineshaft shaft)) {
                continue;
            }
            occupied.add(zone.getShape().getBounds());
            if (entrance.getUUID().equals(shaft.entrance())) {
                rooms.add(zone);
            }
        }
        rooms.sort(Comparator.comparingInt(zone -> shaft(zone).sequence()));
    }

    public record Assignment(IVillageZone room, String reason) {}

    private record Reservation(boolean successful, String reason) {
        private static final Reservation SUCCESS = new Reservation(true, null);

        private static Reservation refused(String reason) {
            return new Reservation(false, reason);
        }
    }

    public Assignment assign() {
        if (rooms.isEmpty()) {
            Direction descent = MineEntrance.DIRECTIONS.get(entrance.getConfiguration(MineEntrance.DIRECTION));
            BlockPos origin = entrance.getStartPosition().subtract(MineLayout.top(BlockPos.ZERO, descent));
            Reservation initial = reserve(entrance.getUUID(), origin, descent, true);
            if (!initial.successful()) {
                return new Assignment(null, initial.reason());
            }
            ((MineEntrance) entrance.getType()).lock();
        }
        IVillageZone current = rooms.stream().filter(room -> !shaft(room).complete()).findFirst().orElse(null);
        if (current == null) {
            if (!expandHorizontally()) {
                return new Assignment(null, "exhausted");
            }
            current = rooms.get(rooms.size() - 1);
        }
        if (current == rooms.get(rooms.size() - 1)) {
            planNext(current);
        }
        MineLayout layout = MineLayout.get(level, current, entrance);
        if (layout == null) {
            return new Assignment(null, "template");
        }
        if (!layout.plan().matches(level)) {
            return new Assignment(current, "working");
        }
        shaft(current).finish();
        village.getChunk().setUnsaved(true);
        return new Assignment(null, current == rooms.get(rooms.size() - 1) ? "exhausted" : "complete");
    }

    private void planNext(IVillageZone current) {
        BlockPos origin = MineLayout.origin(current);
        if (origin.getY() > entrance.getConfiguration(MineEntrance.Y_LEVEL)) {
            BlockPos below = origin.below(MineLayout.HEIGHT);
            int offset = level.getRandom().nextInt(MineEntrance.DIRECTIONS.size());
            for (int i = 0; i < MineEntrance.DIRECTIONS.size(); i++) {
                Direction direction = MineEntrance.DIRECTIONS.get((offset + i) % MineEntrance.DIRECTIONS.size());
                if (reserve(current.getUUID(), below, direction, true).successful()) {
                    shaft(current).descend(direction);
                    return;
                }
            }
        }
        expandHorizontally();
    }

    private boolean expandHorizontally() {
        for (int i = rooms.size() - 1; i >= 0; i--) {
            IVillageZone parent = rooms.get(i);
            for (Direction direction : MineEntrance.DIRECTIONS) {
                BlockPos next = MineLayout.origin(parent).relative(direction, MineLayout.WIDTH);
                if (reserve(parent.getUUID(), next, direction, false).successful()) {
                    return true;
                }
            }
        }
        return false;
    }

    private Reservation reserve(UUID parent, BlockPos origin, Direction travel, boolean descending) {
        AABB bounds = MineLayout.bounds(origin);
        if (!ZoneValidationHelper.isBoxWithinBoundary(info, bounds)) {
            return Reservation.refused("boundary");
        }
        if (occupied.stream().anyMatch(bounds::intersects)) {
            return Reservation.refused("overlap");
        }
        Mineshaft shaft = new Mineshaft(entrance.getUUID(), parent, rooms.size(), travel, descending);
        Zone room = new Zone(level, UUID.randomUUID(), village, rooms.size(), new Box(bounds), shaft);
        MineLayout layout = MineLayout.get(level, room, entrance);
        if (layout == null) {
            return Reservation.refused("template");
        }
        String obstruction = MineSurvey.obstruction(level, bounds, layout.plan(), entrance.getStartPosition().getY());
        if (obstruction != null) {
            return Reservation.refused(obstruction);
        }
        if (descending) {
            StructureTemplate stairs = level.getStructureManager().get(MineLayout.STAIRS).orElseThrow();
            StructurePlan footprint = MineLayout.staircase(stairs, MineLayout.top(origin, travel), travel);
            for (BlockPos pos : footprint.positions()) {
                if (level.getBlockState(pos).isAir()) {
                    return Reservation.refused("stair_gap");
                }
            }
        }
        rooms.add(room);
        occupied.add(bounds);
        village.addZone(room);
        return Reservation.SUCCESS;
    }

    private static Mineshaft shaft(IVillageZone zone) {
        return (Mineshaft) zone.getType();
    }
}
