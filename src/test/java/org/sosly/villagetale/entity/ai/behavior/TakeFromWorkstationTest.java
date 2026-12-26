package org.sosly.villagetale.entity.ai.behavior;

import java.lang.reflect.Field;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.data.LivingEntityFoodData;
import org.sosly.villagetale.data.RecipeManager;
import org.sosly.villagetale.data.VillagerStats;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.VillagerInventory;
import org.sosly.villagetale.helper.ContainerHelper;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TakeFromWorkstationTest {
    private final TakeFromWorkstation behavior = mock(TakeFromWorkstation.class, CALLS_REAL_METHODS);
    private final ServerLevel level = mock(ServerLevel.class);
    private final Villager villager = mock(Villager.class);
    private final VillagerInventory inventory = mock(VillagerInventory.class);
    private final LivingEntityFoodData food = mock(LivingEntityFoodData.class);
    private final VillagerStats stats = new VillagerStats();
    private final double originalDistance = CommonConfig.interactionDistance;
    private final int originalBase = CommonConfig.baseItemHandlingDuration;

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        CommonConfig.interactionDistance = 4.5;
        when(villager.blockPosition()).thenReturn(BlockPos.ZERO);
        when(villager.getStats()).thenReturn(stats);
        when(villager.getInventory()).thenReturn(inventory);
        when(villager.getFoodData()).thenReturn(food);
        when(villager.getLookControl()).thenReturn(mock(LookControl.class));
        doReturn(mock(Brain.class)).when(villager).getBrain();
        when(level.getBlockState(BlockPos.ZERO)).thenReturn(Blocks.FURNACE.defaultBlockState());
        doNothing().when(behavior).markBusy(any(), anyInt());
        doReturn(true).when(behavior).canStillUse(any(), any(), anyLong());
        doNothing().when(behavior).onStop(any(), any(), anyLong());
        setField("targetWorkstation", BlockPos.ZERO);
    }

    @AfterEach
    void restoreConfig() {
        CommonConfig.interactionDistance = originalDistance;
        CommonConfig.baseItemHandlingDuration = originalBase;
    }

    @Test
    void collectsTheWholeOutputAfterOneAction() throws ReflectiveOperationException {
        stats.setIntellect(20);
        assertCollectionAfter(20);
    }

    @Test
    void configuredHandlingTimeCanExceedTheOldTimeout() throws ReflectiveOperationException {
        CommonConfig.baseItemHandlingDuration = 150;
        stats.setIntellect(10);
        assertCollectionAfter(140);
    }

    private void assertCollectionAfter(int ticks) throws ReflectiveOperationException {
        behavior.onStart(level, villager, 0);
        setField("workstationClaimed", true);
        try (MockedStatic<RecipeManager> managers = mockStatic(RecipeManager.class);
                MockedStatic<ContainerHelper> containers = mockStatic(ContainerHelper.class)) {
            RecipeManager manager = mock(RecipeManager.class);
            managers.when(RecipeManager::getInstance).thenReturn(manager);
            when(manager.getOutputSlotsForBlock(Blocks.FURNACE)).thenReturn(new int[] {2});
            containers.when(() -> ContainerHelper.takeFromSlot(level, BlockPos.ZERO, 2, inventory)).thenReturn(3);
            for (int tick = 1; tick < ticks; tick++) {
                behavior.tickOrStop(level, villager, tick);
            }
            containers.verifyNoInteractions();
            behavior.tickOrStop(level, villager, ticks);
            containers.verify(() -> ContainerHelper.takeFromSlot(level, BlockPos.ZERO, 2, inventory));
        }
        verify(behavior).recordItemTransfer(villager, 3);
        verify(food).addExhaustion(0.1F);
        verify(behavior).doStop(level, villager, ticks);
    }

    private void setField(String name, Object value) throws ReflectiveOperationException {
        Field field = TakeFromWorkstation.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(behavior, value);
    }
}
