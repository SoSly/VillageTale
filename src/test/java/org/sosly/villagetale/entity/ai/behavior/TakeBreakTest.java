package org.sosly.villagetale.entity.ai.behavior;

import com.google.common.collect.ImmutableList;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.RegistryObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.data.VillagerStats;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.zone.type.MineEntrance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class TakeBreakTest {
    private static final List<RegistryObject<? extends MemoryModuleType<?>>> TEMPORARY_MEMORIES = new ArrayList<>();
    private static List<RegistryObject<? extends MemoryModuleType<?>>> memories;
    private final ServerLevel level = mock(ServerLevel.class);
    private final Villager villager = mock(Villager.class);
    private final IVillageZone zone = mock(IVillageZone.class);
    private Brain<Villager> brain;
    private TakeBreak behavior;

    @BeforeAll
    static void bootstrap() throws ReflectiveOperationException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        memories = List.of(MemoryModuleTypes.LAST_BREAK, MemoryModuleTypes.BREAK_END, MemoryModuleTypes.BUSY,
                MemoryModuleTypes.VILLAGE, MemoryModuleTypes.WORK_ZONE, MemoryModuleTypes.FOLLOWING_PLAYER);
        Field value = RegistryObject.class.getDeclaredField("value");
        value.setAccessible(true);
        for (var memory : memories) {
            if (!memory.isPresent()) {
                value.set(memory, new MemoryModuleType<>(Optional.empty()));
                TEMPORARY_MEMORIES.add(memory);
            }
        }
    }

    @AfterAll
    static void clearRegistrations() throws ReflectiveOperationException {
        Field value = RegistryObject.class.getDeclaredField("value");
        value.setAccessible(true);
        for (var memory : TEMPORARY_MEMORIES) {
            value.set(memory, null);
        }
        TEMPORARY_MEMORIES.clear();
    }

    @BeforeEach
    void setUp() {
        var types = ImmutableList.<MemoryModuleType<?>>builder().add(MemoryModuleType.WALK_TARGET);
        memories.forEach(memory -> types.add(memory.get()));
        brain = new Brain<>(types.build(), List.of(), ImmutableList.of(), () -> null);
        for (Activity activity : List.of(Activity.WORK, Activity.PANIC, Activity.REST)) {
            brain.addActivity(activity, ImmutableList.of());
        }
        brain.setActiveActivityIfPossible(Activity.WORK);
        when(villager.getBrain()).thenReturn(brain);
        when(villager.getUUID()).thenReturn(UUID.randomUUID());
        when(villager.getStats()).thenReturn(new VillagerStats());
        when(villager.blockPosition()).thenReturn(BlockPos.ZERO);
        when(level.getRandom()).thenReturn(RandomSource.create(0));
        when(zone.containsPosition(BlockPos.ZERO)).thenReturn(true);
        when(zone.getStartPosition()).thenReturn(BlockPos.ZERO);
        behavior = new TakeBreak(0.3F);
        TakeBreak.updateSession(brain, 100);
    }

    private boolean start(long time) {
        when(level.getGameTime()).thenReturn(time);
        try (MockedStatic<VillagesHelper> villages = mockStatic(VillagesHelper.class)) {
            villages.when(() -> VillagesHelper.getWorkplaceZone(level, villager)).thenReturn(zone);
            return behavior.tryStart(level, villager, time);
        }
    }

    @Test
    void waitsForStrictIntervalAndCurrentTaskThenStrollsUntilCompletion() {
        assertEquals(100L, brain.getMemory(MemoryModuleTypes.LAST_BREAK.get()).orElseThrow());
        assertFalse(start(700));
        brain.setMemory(MemoryModuleTypes.BUSY.get(), true);
        assertFalse(start(701));
        brain.eraseMemory(MemoryModuleTypes.BUSY.get());
        assertTrue(start(720));
        assertTrue(brain.hasMemoryValue(MemoryModuleTypes.BUSY.get()));
        BlockPos target = BlockPos.ZERO.east();
        when(zone.containsPosition(target)).thenReturn(true);
        try (MockedStatic<VillagesHelper> villages = mockStatic(VillagesHelper.class);
                MockedStatic<LandRandomPos> positions = mockStatic(LandRandomPos.class)) {
            villages.when(() -> VillagesHelper.getWorkplaceZone(level, villager)).thenReturn(zone);
            positions.when(() -> LandRandomPos.getPos(villager, 10, 3)).thenReturn(Vec3.atCenterOf(target));
            behavior.tickOrStop(level, villager, 720);
        }
        WalkTarget walk = brain.getMemory(MemoryModuleType.WALK_TARGET).orElseThrow();
        assertEquals(target, walk.getTarget().currentBlockPosition());
        behavior.tickOrStop(level, villager, 1019);
        assertTrue(brain.hasMemoryValue(MemoryModuleTypes.BUSY.get()));
        assertEquals(100L, brain.getMemory(MemoryModuleTypes.LAST_BREAK.get()).orElseThrow());
        behavior.tickOrStop(level, villager, 1020);
        assertFalse(brain.hasMemoryValue(MemoryModuleTypes.BUSY.get()));
        assertFalse(brain.hasMemoryValue(MemoryModuleType.WALK_TARGET));
        assertEquals(1020L, brain.getMemory(MemoryModuleTypes.LAST_BREAK.get()).orElseThrow());
        assertFalse(start(1620));
        assertTrue(start(1621));
    }

    @Test
    void sessionClockRunsWhileBusyAndUsesCurrentEndurance() {
        brain.setActiveActivityIfPossible(Activity.REST);
        TakeBreak.updateSession(brain, 101);
        brain.setMemory(MemoryModuleTypes.BUSY.get(), true);
        brain.setActiveActivityIfPossible(Activity.WORK);
        TakeBreak.updateSession(brain, 200);
        assertEquals(200L, brain.getMemory(MemoryModuleTypes.LAST_BREAK.get()).orElseThrow());
        villager.getStats().setEndurance(5);
        brain.eraseMemory(MemoryModuleTypes.BUSY.get());
        assertFalse(start(801));
        assertFalse(start(2564));
        assertTrue(start(2565));
    }

    @Test
    void panicCountsAsCompletionAndDoesNotReplaceTheEscapeTarget() {
        assertTrue(start(701));
        VillagerPanicTrigger.panic(villager);
        WalkTarget escape = new WalkTarget(BlockPos.ZERO.north(), 1.0F, 0);
        brain.setMemory(MemoryModuleType.WALK_TARGET, escape);
        behavior.tickOrStop(level, villager, 710);
        TakeBreak.updateSession(brain, 710);
        assertEquals(escape, brain.getMemory(MemoryModuleType.WALK_TARGET).orElseThrow());
        assertFalse(brain.hasMemoryValue(MemoryModuleTypes.BUSY.get()));
        brain.setActiveActivityIfPossible(Activity.WORK);
        TakeBreak.updateSession(brain, 800);
        assertEquals(710L, brain.getMemory(MemoryModuleTypes.LAST_BREAK.get()).orElseThrow());
        brain.setActiveActivityIfPossible(Activity.REST);
        TakeBreak.updateSession(brain, 900);
        brain.setActiveActivityIfPossible(Activity.WORK);
        TakeBreak.updateSession(brain, 24000);
        assertEquals(24000L, brain.getMemory(MemoryModuleTypes.LAST_BREAK.get()).orElseThrow());
    }

    @Test
    void minerTravelDoesNotConsumeBreakTimeAndReloadKeepsTheDeadline() {
        when(zone.getType()).thenReturn(new MineEntrance());
        when(villager.blockPosition()).thenReturn(BlockPos.ZERO.below(50));
        assertFalse(start(701));
        when(villager.blockPosition()).thenReturn(BlockPos.ZERO.above());
        assertTrue(start(1300));
        assertEquals(1600L, brain.getMemory(MemoryModuleTypes.BREAK_END.get()).orElseThrow());
        behavior = new TakeBreak(0.3F);
        assertTrue(start(1450));
        behavior.tickOrStop(level, villager, 1600);
        assertEquals(1600L, brain.getMemory(MemoryModuleTypes.LAST_BREAK.get()).orElseThrow());
        assertFalse(brain.hasMemoryValue(MemoryModuleTypes.BREAK_END.get()));
    }
}
