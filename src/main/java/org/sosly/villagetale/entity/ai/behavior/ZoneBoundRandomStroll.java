package org.sosly.villagetale.entity.ai.behavior;

import com.google.common.collect.ImmutableMap;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.VillagesHelper;

public class ZoneBoundRandomStroll extends VillagerBehavior {
    private static final int MAX_ATTEMPTS = 10;
    private static final int STROLL_DISTANCE = 10;
    private static final int BEHAVIOR_DURATION = 200;
    private final float speedModifier;
    private final int maxHorizontalDistance;
    private final int maxVerticalDistance;

    public ZoneBoundRandomStroll(float speedModifier) {
        this(speedModifier, STROLL_DISTANCE, 3);
    }

    public ZoneBoundRandomStroll(float speedModifier, int maxHorizontalDistance, int maxVerticalDistance) {
        super("zone_bound_random_stroll", ImmutableMap.of(
                MemoryModuleTypes.VILLAGE.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleTypes.WORK_ZONE.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleType.WALK_TARGET, MemoryStatus.VALUE_ABSENT,
                MemoryModuleTypes.BUSY.get(), MemoryStatus.VALUE_ABSENT
        ), BEHAVIOR_DURATION);
        this.speedModifier = speedModifier;
        this.maxHorizontalDistance = maxHorizontalDistance;
        this.maxVerticalDistance = maxVerticalDistance;
    }

    public static ZoneBoundRandomStroll create(float speedModifier) {
        return new ZoneBoundRandomStroll(speedModifier);
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, Villager villager) {
        IVillageZone zone = VillagesHelper.getWorkplaceZone(level, villager);
        return zone != null && zone.containsPosition(villager.blockPosition());
    }

    @Override
    protected void onStart(ServerLevel level, Villager villager, long gameTime) {
        IVillageZone zone = VillagesHelper.getWorkplaceZone(level, villager);
        if (zone != null) {
            stroll(villager, zone);
        }
    }

    WalkTarget stroll(Villager villager, IVillageZone zone) {
        Optional<BlockPos> targetPos = findValidStrollPosition(villager, zone);
        BlockPos destination = targetPos.orElseGet(zone::getStartPosition);
        if (targetPos.isEmpty() && villager.blockPosition().equals(destination)) {
            return null;
        }
        WalkTarget target = new WalkTarget(destination, speedModifier, targetPos.isPresent() ? 0 : 2);
        villager.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, target, BEHAVIOR_DURATION);
        return target;
    }

    private Optional<BlockPos> findValidStrollPosition(Villager villager, IVillageZone zone) {
        for (int i = 0; i < MAX_ATTEMPTS; i++) {
            Vec3 randomPos = LandRandomPos.getPos(villager, maxHorizontalDistance, maxVerticalDistance);
            if (randomPos != null) {
                BlockPos targetPos = BlockPos.containing(randomPos);
                if (zone.containsPosition(targetPos)) {
                    return Optional.of(targetPos);
                }
            }
        }
        return Optional.empty();
    }
}
