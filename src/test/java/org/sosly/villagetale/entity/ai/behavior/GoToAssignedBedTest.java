package org.sosly.villagetale.entity.ai.behavior;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.sosly.villagetale.entity.Villager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class GoToAssignedBedTest {
    private final GoToAssignedBed behavior = new GoToAssignedBed(0.6F);
    private final ServerLevel level = mock(ServerLevel.class);
    private final Villager owner = mock(Villager.class);
    private final Brain<Villager> brain = mock(Brain.class);
    private final LookControl look = mock(LookControl.class);
    private final BlockPos bed = BlockPos.ZERO;
    private final BlockPos stand = bed.south(2);
    private final BlockState occupied = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.PART, BedPart.HEAD)
            .setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.OCCUPIED, true);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void setUp() {
        when(owner.getBrain()).thenReturn(brain);
        when(brain.isActive(Activity.REST)).thenReturn(true);
        when(owner.getHome()).thenReturn(bed);
        when(owner.blockPosition()).thenReturn(stand);
        when(owner.getLookControl()).thenReturn(look);
        RandomSource random = mock(RandomSource.class);
        when(owner.getRandom()).thenReturn(random);
        when(random.nextIntBetweenInclusive(100, 200)).thenReturn(150);
        when(level.getBlockState(any())).thenReturn(Blocks.AIR.defaultBlockState());
        when(level.getBlockState(bed)).thenReturn(occupied);
        when(level.getBlockState(stand.below())).thenReturn(Blocks.STONE.defaultBlockState());
        behavior.onStart(level, owner, 0);
    }

    private void sleeper(LivingEntity occupant, BlockPos location) {
        when(occupant.getSleepingPos()).thenReturn(Optional.of(location));
        when(level.getEntitiesOfClass(eq(LivingEntity.class), eq(new AABB(bed)), any())).thenAnswer(call -> {
            Predicate<LivingEntity> filter = call.getArgument(2);
            return filter.test(occupant) ? List.of(occupant) : List.of();
        });
    }

    @Test
    void approachesTheFootAndGoesBackToBedWhenFree() {
        when(owner.blockPosition()).thenReturn(bed.north(5));
        behavior.tick(level, owner, 1);
        when(level.getBlockState(bed)).thenReturn(occupied.setValue(BedBlock.OCCUPIED, false));
        behavior.tick(level, owner, 2);
        ArgumentCaptor<WalkTarget> targets = ArgumentCaptor.forClass(WalkTarget.class);
        verify(brain, times(2)).setMemoryWithExpiry(eq(MemoryModuleType.WALK_TARGET), targets.capture(), eq(200L));
        assertEquals(stand, targets.getAllValues().get(0).getTarget().currentBlockPosition());
        assertEquals(bed, targets.getValue().getTarget().currentBlockPosition());
        verifyNoInteractions(look);
    }

    @Test
    void judgesTheMayorOnArrivalAndAtTheChosenIntervalUntilVacated() {
        Player mayor = mock(Player.class);
        sleeper(mayor, bed);
        behavior.tick(level, owner, 1);
        behavior.tick(level, owner, 150);
        verify(owner).playSound(SoundEvents.VINDICATOR_AMBIENT, 1, 1);
        behavior.tick(level, owner, 151);
        when(level.getBlockState(bed)).thenReturn(occupied.setValue(BedBlock.OCCUPIED, false));
        behavior.tick(level, owner, 301);
        verify(look, times(3)).setLookAt(mayor);
        verify(owner, times(2)).playSound(SoundEvents.VINDICATOR_AMBIENT, 1, 1);
        verify(mayor, never()).stopSleeping();
    }

    @Test
    void onlyObjectsToVanillaVillagersInTheActualBed() {
        LivingEntity sleeper = mock(LivingEntity.class);
        doReturn(EntityType.VILLAGER).when(sleeper).getType();
        sleeper(sleeper, bed.east());
        behavior.tick(level, owner, 1);
        verifyNoInteractions(look);
        when(sleeper.getSleepingPos()).thenReturn(Optional.of(bed));
        behavior.tick(level, owner, 2);
        verify(look).setLookAt(sleeper);
        verify(owner).playSound(SoundEvents.VINDICATOR_AMBIENT, 1, 1);
        assertTrue(behavior.canStillUse(level, owner, 2));
        when(owner.getHome()).thenReturn(null);
        assertFalse(behavior.canStillUse(level, owner, 3));
    }
}
