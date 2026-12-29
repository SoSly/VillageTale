package org.sosly.villagetale.entity.ai;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.zone.VillageStorage;
import org.sosly.villagetale.zone.VillageStorage.Use;
import org.sosly.villagetale.zone.type.Storage;

public final class StorageRoute {
    private StorageRoute() {
    }

    public record Stop(IVillageZone zone, List<BlockPos> containers) {
        public BlockPos approach() {
            return communal() ? zone.getStartPosition() : containers.get(0);
        }

        public boolean reached(BlockPos pos) {
            if (communal()) {
                return pos.closerThan(approach().atY(pos.getY()), CommonConfig.interactionDistance);
            }
            return zone.containsPosition(pos) || pos.closerThan(approach(), CommonConfig.interactionDistance);
        }

        public List<BlockPos> unreachable() {
            return communal() ? containers : List.of(approach());
        }

        private boolean communal() {
            return Storage.ID.equals(zone.getType().getID());
        }
    }

    public static IVillageCapability village(ServerLevel level, Villager villager) {
        UUID villageId = villager.getBrain().getMemory(MemoryModuleTypes.VILLAGE.get()).orElse(null);
        return villageId == null ? null : VillagesHelper.getVillageCapability(level, villageId);
    }

    public static VillageStorage storage(ServerLevel level, Villager villager) {
        IVillageCapability village = village(level, villager);
        return village == null ? null : village.getStorage();
    }

    public static Stop next(ServerLevel level, Villager villager, Use use) {
        VillageStorage storage = storage(level, villager);
        if (storage == null) {
            return null;
        }
        BlockPos origin = villager.blockPosition();
        Set<BlockPos> visited = villager.getBrain().getMemory(memory(use)).orElse(Set.of());
        return storage.zones(villager.getUUID(), origin, use)
                .map(zone -> new Stop(zone, VillageStorage.containers(level, zone).stream()
                        .filter(pos -> !visited.contains(pos)).sorted(Comparator.comparingDouble(origin::distSqr)).toList()))
                .filter(stop -> !stop.containers().isEmpty()).findFirst().orElse(null);
    }

    public static void visited(Villager villager, Use use, Collection<BlockPos> positions) {
        var brain = villager.getBrain();
        var memory = memory(use);
        Set<BlockPos> visited = new HashSet<>(brain.getMemory(memory).orElse(Set.of()));
        visited.addAll(positions);
        brain.setMemoryWithExpiry(memory, visited, use == Use.RETRIEVE ? 2400L : 1200L);
    }

    private static MemoryModuleType<Set<BlockPos>> memory(Use use) {
        return use == Use.RETRIEVE ? MemoryModuleTypes.ALREADY_SCANNED_STORAGES.get() : MemoryModuleTypes.DEPOSIT_ATTEMPTS.get();
    }
}
