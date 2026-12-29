package org.sosly.villagetale.entity.ai.behavior;

import com.google.common.collect.ImmutableMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.HomeBeds;

public class GoToAssignedBed extends VillagerBehavior {
    private static final int MIN_GRUMBLE_TICKS = 100;
    private static final int MAX_GRUMBLE_TICKS = 200;
    private final float speedModifier;
    private BlockPos bed;
    private WalkTarget walk;
    private long nextGrumble;

    public GoToAssignedBed(float speedModifier) {
        super("go_to_assigned_bed", ImmutableMap.of(
            MemoryModuleType.HOME, MemoryStatus.VALUE_PRESENT,
            MemoryModuleType.WALK_TARGET, MemoryStatus.VALUE_ABSENT
        ));
        this.speedModifier = speedModifier;
    }

    public static BehaviorControl<Villager> create(float speedModifier) {
        return new GoToAssignedBed(speedModifier);
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, Villager villager) {
        return !villager.isSleeping() && villager.getBrain().getMemory(MemoryModuleType.HOME)
                .filter(home -> home.dimension() == level.dimension()).isPresent();
    }

    @Override
    protected void onStart(ServerLevel level, Villager villager, long gameTime) {
        bed = villager.getHome();
    }

    @Override
    protected boolean timedOut(long gameTime) {
        return false;
    }

    @Override
    protected boolean canStillUse(ServerLevel level, Villager villager, long gameTime) {
        return !villager.isSleeping() && villager.getBrain().isActive(Activity.REST) && bed.equals(villager.getHome());
    }

    @Override
    protected void tick(ServerLevel level, Villager villager, long gameTime) {
        BlockState state = level.getBlockState(bed);
        if (!HomeBeds.isHead(state)) {
            stopWalking(villager);
            return;
        }
        if (!state.getValue(BedBlock.OCCUPIED)) {
            nextGrumble = 0;
            approach(villager, bed, 1);
            return;
        }
        Direction outward = state.getValue(BedBlock.FACING).getOpposite();
        BlockPos foot = bed.relative(outward);
        BlockPos stand = standingPosition(level, foot, outward);
        if (!villager.blockPosition().equals(stand)) {
            approach(villager, stand, 0);
            return;
        }
        stopWalking(villager);
        level.getEntitiesOfClass(LivingEntity.class, new AABB(bed), this::isIntruder).stream().findFirst()
                .ifPresent(sleeper -> objectToSleeper(villager, sleeper, gameTime));
    }

    private BlockPos standingPosition(ServerLevel level, BlockPos foot, Direction outward) {
        for (Direction direction : new Direction[]{outward, outward.getClockWise(), outward.getCounterClockWise()}) {
            BlockPos pos = foot.relative(direction);
            if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                    && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                    && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
                return pos;
            }
        }
        return foot.relative(outward);
    }

    private boolean isIntruder(LivingEntity sleeper) {
        return (sleeper instanceof Player || sleeper.getType() == EntityType.VILLAGER)
                && sleeper.getSleepingPos().filter(bed::equals).isPresent();
    }

    private void objectToSleeper(Villager villager, LivingEntity sleeper, long gameTime) {
        villager.getLookControl().setLookAt(sleeper);
        if (gameTime >= nextGrumble) {
            villager.playSound(SoundEvents.VINDICATOR_AMBIENT, 1.0F, 1.0F);
            nextGrumble = gameTime + villager.getRandom().nextIntBetweenInclusive(MIN_GRUMBLE_TICKS, MAX_GRUMBLE_TICKS);
        }
    }

    private void approach(Villager villager, BlockPos destination, int precision) {
        if (walk != null && !walk.getTarget().currentBlockPosition().equals(destination)) {
            stopWalking(villager);
        }
        if (villager.blockPosition().distManhattan(destination) <= precision || villager.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET)) {
            return;
        }
        walk = new WalkTarget(destination, speedModifier, precision);
        villager.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, walk, 200L);
    }

    private void stopWalking(Villager villager) {
        if (walk != null && villager.getBrain().getMemory(MemoryModuleType.WALK_TARGET).orElse(null) == walk) {
            villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            villager.getNavigation().stop();
        }
        walk = null;
    }

    @Override
    protected void onStop(ServerLevel level, Villager villager, long gameTime) {
        stopWalking(villager);
        nextGrumble = 0;
    }
}
