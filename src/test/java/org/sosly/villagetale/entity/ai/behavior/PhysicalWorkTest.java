package org.sosly.villagetale.entity.ai.behavior;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.capability.VillageAttachments;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.data.LivingEntityFoodData;
import org.sosly.villagetale.data.Production.Demand;
import org.sosly.villagetale.data.Tree;
import org.sosly.villagetale.data.VillagerStats;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.CraftingTest;
import org.sosly.villagetale.entity.ai.GatheringOrder;
import org.sosly.villagetale.helper.Tilling;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.structure.ConstructionSite;
import org.sosly.villagetale.structure.StructurePlan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PhysicalWorkTest extends CraftingTest {
    private MockedStatic<VillagesHelper> villages;
    private final LivingEntityFoodData food = mock(LivingEntityFoodData.class);
    private final VillagerStats stats = new VillagerStats();
    private final RandomSource roll = mock(RandomSource.class);
    private final RandomSource worldRandom = mock(RandomSource.class);
    private final DamageSources sources = mock(DamageSources.class);
    private final DamageSource injury = mock(DamageSource.class);
    private final double originalDistance = CommonConfig.interactionDistance;
    private final int originalRate = CommonConfig.physiqueSpeedRate;
    private final int originalBase = CommonConfig.baseActionDuration;
    private final int originalDifficulty = CommonConfig.simpleTaskDifficulty;
    private final int originalMultiplier = CommonConfig.treeDifficultyMultiplier;

    @BeforeEach
    void setUp() {
        villages = mockStatic(VillagesHelper.class);
        villages.when(() -> VillagesHelper.getVillageCapability(level, villageId)).thenReturn(village);
        CommonConfig.interactionDistance = 4.5;
        when(villager.getStats()).thenReturn(stats);
        when(villager.getRandom()).thenReturn(roll);
        when(villager.getFoodData()).thenReturn(food);
        when(villager.blockPosition()).thenReturn(BlockPos.ZERO);
        when(villager.getLookControl()).thenReturn(mock(LookControl.class));
        doReturn(spy(brain)).when(villager).getBrain();
        when(villager.damageSources()).thenReturn(sources);
        when(level.damageSources()).thenReturn(sources);
        when(level.getRandom()).thenReturn(worldRandom);
        when(sources.mobAttack(any())).thenReturn(injury);
        when(sources.generic()).thenReturn(injury);
    }

    @AfterEach
    void restoreConfig() {
        villages.close();
        CommonConfig.interactionDistance = originalDistance;
        CommonConfig.physiqueSpeedRate = originalRate;
        CommonConfig.baseActionDuration = originalBase;
        CommonConfig.simpleTaskDifficulty = originalDifficulty;
        CommonConfig.treeDifficultyMultiplier = originalMultiplier;
    }

    @Test
    void difficultyUsesExactPercentBoundariesAndNeverGuaranteesSuccess() {
        when(roll.nextInt(100)).thenReturn(89, 90, 98, 99, 0);
        assertTrue(PhysicalWork.succeeds(villager));
        assertFalse(PhysicalWork.succeeds(villager));
        stats.setPhysique(20);
        assertTrue(PhysicalWork.succeeds(villager));
        assertFalse(PhysicalWork.succeeds(villager));
        CommonConfig.simpleTaskDifficulty = 119;
        assertFalse(PhysicalWork.succeeds(villager));
    }

    @Test
    void actionTimingHonorsConfigurationAndTaskSpecificFloors() {
        assertEquals(39, PhysicalWork.actionTicks(villager));
        stats.setPhysique(20);
        assertEquals(20, PhysicalWork.actionTicks(villager));
        CommonConfig.baseActionDuration = 55;
        CommonConfig.physiqueSpeedRate = 2;
        assertEquals(15, PhysicalWork.actionTicks(villager));
        CommonConfig.physiqueSpeedRate = Integer.MAX_VALUE;
        assertEquals(10, PhysicalWork.actionTicks(villager));
        assertEquals(40, PhysicalWork.multiActionTicks(villager, 100, 40));
    }

    @Test
    void miningUsesHardnessToolSpeedAndPhysiqueInsteadOfTheActionFloor() {
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockState deepslate = Blocks.DEEPSLATE.defaultBlockState();
        ItemStack tool = mock(ItemStack.class);
        when(tool.isCorrectToolForDrops(any())).thenReturn(true);
        when(tool.getDestroySpeed(stone)).thenReturn(4.0F);
        when(tool.getDestroySpeed(deepslate)).thenReturn(4.0F);
        double stoneTicks = PhysicalWork.playerBreakTicks(level, BlockPos.ZERO, stone, tool).orElseThrow();
        assertEquals(44, PhysicalWork.breakDuration(villager, stoneTicks));
        stats.setPhysique(10);
        assertEquals(29, PhysicalWork.breakDuration(villager, stoneTicks));
        stats.setPhysique(20);
        assertEquals(12, PhysicalWork.breakDuration(villager, stoneTicks));
        double deepslateTicks = PhysicalWork.playerBreakTicks(level, BlockPos.ZERO, deepslate, tool).orElseThrow();
        assertEquals(23, PhysicalWork.breakDuration(villager, deepslateTicks));
        when(tool.getDestroySpeed(stone)).thenReturn(8.0F);
        double fasterTicks = PhysicalWork.playerBreakTicks(level, BlockPos.ZERO, stone, tool).orElseThrow();
        assertEquals(6, PhysicalWork.breakDuration(villager, fasterTicks));
        assertEquals(1, PhysicalWork.breakDuration(villager, 0));
    }

    @Test
    void excavationRejectsInsufficientToolsAndUnbreakableBlocksBeforeClaiming() throws ReflectiveOperationException {
        ItemStack tool = mock(ItemStack.class);
        when(tool.getDestroySpeed(any())).thenReturn(8.0F);
        BlockState ore = Blocks.DIAMOND_ORE.defaultBlockState();
        BuildBlock work = prepareBuild(ore, Blocks.AIR.defaultBlockState(), tool);
        assertFalse(work.claimWork(level, villager));
        when(tool.isCorrectToolForDrops(ore)).thenReturn(true);
        assertTrue(work.claimWork(level, villager));
        BlockState bedrock = Blocks.BEDROCK.defaultBlockState();
        when(tool.isCorrectToolForDrops(bedrock)).thenReturn(true);
        assertFalse(prepareBuild(bedrock, Blocks.AIR.defaultBlockState(), tool).claimWork(level, villager));
    }

    @Test
    void treeTimingRoundsOnceAndOnlyCountsHarvestableLogs() throws ReflectiveOperationException {
        BlockState log = logState();
        when(level.getBlockState(any())).thenReturn(log);
        BlockState protectedLog = logState();
        when(protectedLog.requiresCorrectToolForDrops()).thenReturn(true);
        when(level.getBlockState(BlockPos.ZERO.above(6))).thenReturn(protectedLog);
        when(level.getBlockState(BlockPos.ZERO.above(7))).thenReturn(Blocks.OAK_LEAVES.defaultBlockState());
        ItemStack axe = mock(ItemStack.class);
        when(axe.getDestroySpeed(any())).thenReturn(2.0F);
        when(axe.getMaxDamage()).thenReturn(59);
        ChopTree work = chopTree(8, axe, 693);
        var oak = GatheringOrder.item(Items.OAK_LOG);
        production.add(Map.of(oak, 6));
        work.onStart(level, villager, 0L);
        assertEquals(693, work.duration);
        assertEquals(Demand.SATISFIED, production.demand(oak, 0));
        production.edit(oak, 7);
        assertEquals(Demand.NEEDED, production.demand(oak, 0));
        when(level.getBlockState(BlockPos.ZERO.above(5))).thenReturn(protectedLog);
        when(level.destroyBlock(any(), eq(true))).thenReturn(true);
        tick(work, 1, 693);
        assertFalse(production.hasClaim(oak, villager.getUUID(), 693));
        verify(level, times(5)).destroyBlock(any(), eq(true));
        verify(level, never()).destroyBlock(BlockPos.ZERO.above(5), true);
        verify(level, never()).destroyBlock(BlockPos.ZERO.above(6), true);
    }

    @Test
    void trainedVillagerUsesAxeSpeedAndKeepsTheTreeMinimum() throws ReflectiveOperationException {
        BlockState log = logState();
        when(level.getBlockState(any())).thenReturn(log);
        stats.setPhysique(20);
        ChopTree work = chopTree(6, new ItemStack(Items.DIAMOND_AXE), 45);
        work.onStart(level, villager, 0L);
        assertEquals(45, work.duration);
        ChopTree shortTree = chopTree(4, new ItemStack(Items.DIAMOND_AXE), 40);
        shortTree.onStart(level, villager, 0L);
        assertEquals(40, shortTree.duration);
    }

    @Test
    void longTreeAttemptAllowsTravelAndStillFellsTreeOnFailure() throws ReflectiveOperationException {
        BlockState log = logState();
        when(level.getBlockState(any())).thenReturn(log);
        when(level.destroyBlock(any(), eq(true))).thenReturn(true);
        ItemStack axe = new ItemStack(Items.WOODEN_AXE);
        ChopTree work = chopTree(16, axe, 1200);
        CommonConfig.treeDifficultyMultiplier = 2;
        when(roll.nextInt(100)).thenReturn(68);

        work.onStart(level, villager, 0L);
        verify(work).markBusy(villager, 1402);
        assertFalse(work.timedOut(1400));
        assertTrue(work.timedOut(1401));
        tick(work, 201, 1399);
        verifyNoInteractions(roll);
        verify(level, never()).destroyBlock(any(), eq(true));
        work.tickOrStop(level, villager, 1400);
        verify(level, times(16)).destroyBlock(any(), eq(true));
        verify(villager).hurt(injury, 16.0F);
        verify(villager.getBrain()).setActiveActivityIfPossible(Activity.PANIC);
        verify(food).addExhaustion(8.0F);
        assertEquals(16, axe.getDamageValue());
        assertFalse(work.canStillUse(level, villager, 1401));
    }

    @Test
    void fishingWaitsForCastBiteAndRetrievalBeforeFailure() throws ReflectiveOperationException {
        CatchFish work = mock(CatchFish.class, CALLS_REAL_METHODS);
        ItemStack rod = new ItemStack(Items.FISHING_ROD);
        set(work, "standingSpot", BlockPos.ZERO);
        set(work, "fishingSpot", BlockPos.ZERO.east());
        set(work, "rod", rod);
        doNothing().when(work).markBusy(any(), anyInt());
        doNothing().when(work).cast(level, villager);
        when(worldRandom.nextIntBetweenInclusive(120, 680)).thenReturn(680, 120);
        when(roll.nextInt(100)).thenReturn(99);

        work.onStart(level, villager, 0L);
        verify(work).markBusy(villager, 960);
        tick(work, 1, 38);
        verify(work, never()).cast(level, villager);
        work.tickOrStop(level, villager, 39);
        verify(work).cast(level, villager);
        work.tickOrStop(level, villager, 40);
        verify(level).playSound(isNull(), eq(BlockPos.ZERO.east()), eq(SoundEvents.FISHING_BOBBER_SPLASH),
                eq(SoundSource.NEUTRAL), eq(0.25F), anyFloat());
        tick(work, 41, 718);
        verify(level, never()).playSound(isNull(), eq(BlockPos.ZERO.east()), eq(SoundEvents.FISHING_BOBBER_SPLASH),
                eq(SoundSource.NEUTRAL), eq(0.5F), anyFloat());
        work.tickOrStop(level, villager, 719);
        verify(level).playSound(isNull(), eq(BlockPos.ZERO.east()), eq(SoundEvents.FISHING_BOBBER_SPLASH),
                eq(SoundSource.NEUTRAL), eq(0.5F), anyFloat());
        tick(work, 720, 757);
        verifyNoInteractions(roll, food);
        work.tickOrStop(level, villager, 758);
        verify(roll).nextInt(100);
        verify(level, never()).getServer();
        verify(food).addExhaustion(0.5F);
        assertEquals(1, rod.getDamageValue());
        assertFalse(work.canStillUse(level, villager, 759));

        stats.setPhysique(20);
        work.onStart(level, villager, 800L);
        assertEquals(160, work.duration);
        tick(work, 801, 819);
        verify(work).cast(level, villager);
        work.tickOrStop(level, villager, 820);
        verify(work, times(2)).cast(level, villager);
        tick(work, 821, 960);
        verify(roll, times(2)).nextInt(100);
        assertEquals(2, rod.getDamageValue());
        assertFalse(work.canStillUse(level, villager, 961));
    }

    @Test
    void failedHarvestRemovesCropBeforeRevertingFarmlandWithoutDrops() {
        HarvestCrop work = mock(HarvestCrop.class, CALLS_REAL_METHODS);
        work.claimed = true;
        work.pos = BlockPos.ZERO;
        work.tool = new ItemStack(Items.IRON_HOE);
        work.startWork(0, PhysicalWork.actionTicks(villager));
        CropBlock wheat = (CropBlock) Blocks.WHEAT;
        when(level.getBlockState(work.pos.above())).thenReturn(wheat.getStateForAge(wheat.getMaxAge()));
        when(level.getBlockState(work.pos)).thenReturn(Blocks.FARMLAND.defaultBlockState());
        when(roll.nextInt(100)).thenReturn(90);
        tick(work, 1, 38);
        verifyNoInteractions(roll);
        work.tickOrStop(level, villager, 39);
        verify(level).destroyBlock(work.pos.above(), false);
        verify(level).setBlockAndUpdate(work.pos, Blocks.DIRT.defaultBlockState());
        verify(food).addExhaustion(0.6F);
        assertEquals(1, work.tool.getDamageValue());
    }

    @Test
    void failedTillingOnlySimulatesToolUseAndStillChargesCosts() {
        TillSoil work = mock(TillSoil.class, CALLS_REAL_METHODS);
        work.claimed = true;
        work.pos = BlockPos.ZERO;
        work.tool = new ItemStack(Items.IRON_HOE);
        work.startWork(0, PhysicalWork.actionTicks(villager));
        BlockState dirt = mock(BlockState.class);
        when(level.getBlockState(work.pos)).thenReturn(dirt);
        try (var tilling = mockStatic(Tilling.class)) {
            tilling.when(() -> Tilling.result(level, work.pos, dirt, work.tool, true)).thenReturn(Blocks.FARMLAND.defaultBlockState());
            when(roll.nextInt(100)).thenReturn(90);
            tick(work, 1, 39);
            verify(level, never()).setBlock(any(), any(), anyInt());
            verify(food).addExhaustion(0.8F);
            assertEquals(1, work.tool.getDamageValue());
        }
    }

    @Test
    void slaughterUsesCurrentHealthRoundedUpToHalfHearts() {
        Animal animal = mock(Animal.class);
        stats.setPhysique(10);
        when(animal.getHealth()).thenReturn(7.5F, 5F, 2.5F, 0.25F, 100F);
        assertEquals(120, SlaughterAnimal.slaughterTicks(villager, animal));
        assertEquals(75, SlaughterAnimal.slaughterTicks(villager, animal));
        assertEquals(45, SlaughterAnimal.slaughterTicks(villager, animal));
        assertEquals(20, SlaughterAnimal.slaughterTicks(villager, animal));
        assertEquals(600, SlaughterAnimal.slaughterTicks(villager, animal));
    }

    @Test
    void failedSlaughterHalvesRemainingHealthAndStopsEvenThoughAnimalLives() throws ReflectiveOperationException {
        Animal animal = mock(Animal.class);
        ItemStack axe = mock(ItemStack.class);
        when(axe.getItem()).thenReturn(Items.IRON_AXE);
        when(animal.getHealth()).thenReturn(2.5F);
        SlaughterAnimal work = animalWork(SlaughterAnimal.class, animal, axe);
        stats.setPhysique(10);
        work.startWork(0, SlaughterAnimal.slaughterTicks(villager, animal));
        when(roll.nextInt(100)).thenReturn(99);
        tick(work, 1, 44);
        verifyNoInteractions(roll);
        work.tickOrStop(level, villager, 45);
        verify(animal).setHealth(1.25F);
        verify(animal, never()).hurt(any(), anyFloat());
        verify(axe).hurtAndBreak(eq(1), eq(villager), any());
        verify(food).addExhaustion(0.6F);
        verify(villager).hurt(injury, 4.0F);
        verify(villager.getBrain()).setActiveActivityIfPossible(Activity.PANIC);
        assertFalse(work.canStillUse(level, villager, 46));
    }

    @Test
    void feedingConsumesFoodOnFailureWithoutBreeding() throws ReflectiveOperationException {
        Animal animal = mock(Animal.class);
        ItemStack wheat = new ItemStack(Items.WHEAT, 2);
        when(animal.isFood(wheat)).thenReturn(true);
        FeedAnimal work = animalWork(FeedAnimal.class, animal, wheat);
        when(roll.nextInt(100)).thenReturn(90);
        tick(work, 1, 39);
        assertEquals(1, wheat.getCount());
        verify(animal, never()).setInLove(any());
        verifyTendingFailure();
    }

    @Test
    void successfulFeedingBreedsWithoutInjury() throws ReflectiveOperationException {
        Animal animal = mock(Animal.class);
        ItemStack wheat = new ItemStack(Items.WHEAT, 2);
        when(animal.isFood(wheat)).thenReturn(true);
        stats.setPhysique(20);
        FeedAnimal work = animalWork(FeedAnimal.class, animal, wheat);
        when(roll.nextInt(100)).thenReturn(98);
        tick(work, 1, 19);
        verifyNoInteractions(roll);
        work.tickOrStop(level, villager, 20);
        assertEquals(1, wheat.getCount());
        verify(animal).setInLove(null);
        verify(villager, never()).hurt(any(), anyFloat());
        verify(food).addExhaustion(0.4F);
    }

    @Test
    void failedShearingCostsDurabilityButLeavesWoolOnSheep() throws ReflectiveOperationException {
        Sheep sheep = mock(Sheep.class);
        ItemStack shears = mock(ItemStack.class);
        when(shears.getItem()).thenReturn(Items.SHEARS);
        ShearAnimal work = animalWork(ShearAnimal.class, sheep, shears);
        when(roll.nextInt(100)).thenReturn(90);
        tick(work, 1, 39);
        verify(shears).hurtAndBreak(eq(1), eq(villager), any());
        verify(sheep, never()).setSheared(true);
        verifyTendingFailure();
    }

    @Test
    void failedMilkingKeepsBucketAndSkipsCooldown() throws ReflectiveOperationException {
        Animal animal = mock(Animal.class);
        ItemStack bucket = new ItemStack(Items.BUCKET);
        MilkAnimal work = animalWork(MilkAnimal.class, animal, bucket);
        when(roll.nextInt(100)).thenReturn(90);
        try (var attachments = mockStatic(VillageAttachments.class)) {
            tick(work, 1, 39);
            assertEquals(1, bucket.getCount());
            attachments.verify(() -> VillageAttachments.cooldowns(animal), never());
        }
        verifyTendingFailure();
    }

    @Test
    void failedPluckingSkipsLootAndCooldown() throws ReflectiveOperationException {
        Animal animal = mock(Animal.class);
        PluckAnimal work = animalWork(PluckAnimal.class, animal, ItemStack.EMPTY);
        when(roll.nextInt(100)).thenReturn(90);
        try (var attachments = mockStatic(VillageAttachments.class)) {
            tick(work, 1, 39);
            verify(level, never()).getServer();
            attachments.verify(() -> VillageAttachments.cooldowns(animal), never());
        }
        verifyTendingFailure();
    }

    @Test
    void placementMishapConsumesOneItemWithoutPlacingOrInjuring() throws ReflectiveOperationException {
        ItemStack planks = new ItemStack(Items.OAK_PLANKS, 8);
        BuildBlock work = build(Blocks.AIR.defaultBlockState(), Blocks.OAK_PLANKS.defaultBlockState(), planks);
        when(roll.nextInt(100)).thenReturn(99);
        tick(work, 1, 38);
        verifyNoInteractions(roll);
        work.tickOrStop(level, villager, 39);
        assertEquals(7, planks.getCount());
        verify(level, never()).setBlockAndUpdate(any(), any());
        verify(villager, never()).hurt(any(), anyFloat());
        verify(villager.getBrain(), never()).setActiveActivityIfPossible(Activity.PANIC);
        assertFalse(work.canStillUse(level, villager, 40));
    }

    @Test
    void successfulPlacementConsumesOneItemAndUsesPlannedState() throws ReflectiveOperationException {
        ItemStack stairs = new ItemStack(Items.OAK_STAIRS, 3);
        BlockState expected = Blocks.OAK_STAIRS.defaultBlockState();
        BuildBlock work = build(Blocks.AIR.defaultBlockState(), expected, stairs);
        when(roll.nextInt(100)).thenReturn(98);
        when(level.setBlockAndUpdate(BlockPos.ZERO, expected)).thenReturn(true);
        tick(work, 1, 39);
        verify(level).setBlockAndUpdate(BlockPos.ZERO, expected);
        assertEquals(2, stairs.getCount());
    }

    @Test
    void excavationMishapStillBreaksOneBlockAndCostsOneHealth() throws ReflectiveOperationException {
        ItemStack tool = mock(ItemStack.class);
        stats.setPhysique(20);
        BlockState stone = Blocks.STONE.defaultBlockState();
        when(tool.isCorrectToolForDrops(stone)).thenReturn(true);
        when(tool.getDestroySpeed(stone)).thenReturn(8.0F);
        BuildBlock work = build(stone, Blocks.AIR.defaultBlockState(), tool);
        verify(work).markBusy(villager, 208);
        when(roll.nextInt(100)).thenReturn(99);
        when(level.destroyBlock(BlockPos.ZERO, false, villager)).thenReturn(true);
        when(level.getGameRules()).thenReturn(mock(GameRules.class));
        tick(work, 1, 5);
        verify(level, never()).destroyBlock(BlockPos.ZERO, false, villager);
        work.tickOrStop(level, villager, 6);
        verify(villager).swing(InteractionHand.MAIN_HAND);
        verify(level).destroyBlock(BlockPos.ZERO, false, villager);
        verify(tool).hurtAndBreak(eq(1), eq(villager), any());
        verify(villager).hurt(injury, 1.0F);
        verify(villager.getBrain()).setActiveActivityIfPossible(Activity.PANIC);
        verify(food).addExhaustion(0.5F);
    }

    private BlockState logState() {
        BlockState log = mock(BlockState.class);
        when(log.getBlock()).thenReturn(Blocks.OAK_LOG);
        when(log.is(BlockTags.LOGS)).thenReturn(true);
        when(log.is(BlockTags.MINEABLE_WITH_AXE)).thenReturn(true);
        when(log.is(any(HolderSet.class))).thenReturn(true);
        when(log.getDestroySpeed(eq(level), any())).thenReturn(2.0F);
        return log;
    }

    private ChopTree chopTree(int count, ItemStack axe, int ticks) throws ReflectiveOperationException {
        ChopTree work = mock(ChopTree.class, CALLS_REAL_METHODS);
        IVillageZone zone = mock(IVillageZone.class);
        UUID id = UUID.randomUUID();
        when(villager.getUUID()).thenReturn(id);
        when(villager.getMainHandItem()).thenReturn(axe);
        when(zone.claim(BlockPos.ZERO, id, ticks + 202, 0L)).thenReturn(true);
        Set<BlockPos> logs = IntStream.range(0, count).mapToObj(BlockPos.ZERO::above).collect(Collectors.toSet());
        set(work, "tree", new Tree(logs, BlockPos.ZERO));
        set(work, "workplace", zone);
        set(work, "axe", axe);
        doNothing().when(work).markBusy(any(), anyInt());
        return work;
    }

    private BuildBlock build(BlockState original, BlockState result, ItemStack held) throws ReflectiveOperationException {
        BuildBlock work = prepareBuild(original, result, held);
        assertTrue(work.claimWork(level, villager));
        work.onStart(level, villager, 0L);
        return work;
    }

    private BuildBlock prepareBuild(BlockState original, BlockState result, ItemStack held) throws ReflectiveOperationException {
        BuildBlock work = mock(BuildBlock.class, CALLS_REAL_METHODS);
        ConstructionSite site = mock(ConstructionSite.class);
        IVillageZone zone = mock(IVillageZone.class);
        UUID id = UUID.randomUUID();
        when(villager.getUUID()).thenReturn(id);
        when(site.zone()).thenReturn(zone);
        when(zone.claim(eq(BlockPos.ZERO), eq(id), anyInt(), eq(0L))).thenReturn(true);
        doNothing().when(work).markBusy(any(), anyInt());
        StructurePlan plan = mock(StructurePlan.class);
        when(plan.expected(BlockPos.ZERO)).thenReturn(result);
        when(site.plan()).thenReturn(plan);
        when(site.safe(villager, BlockPos.ZERO, result)).thenReturn(true);
        when(villager.getMainHandItem()).thenReturn(held);
        when(level.getBlockState(BlockPos.ZERO)).thenReturn(original);
        BiFunction<ServerLevel, Villager, ConstructionSite> resolve = (world, worker) -> site;
        set(work, "resolve", resolve);
        set(work, "site", site);
        set(work, "pos", BlockPos.ZERO);
        set(work, "original", original);
        set(work, "result", result);
        set(work, "held", held);
        return work;
    }

    private void verifyTendingFailure() {
        verify(villager).hurt(injury, 2.0F);
        verify(villager, never()).storeWorkOutput(any());
        verify(food).addExhaustion(0.4F);
    }

    private <T extends AnimalWork> T animalWork(Class<T> type, Animal animal, ItemStack item) throws ReflectiveOperationException {
        T work = mock(type, CALLS_REAL_METHODS);
        IVillageZone zone = mock(IVillageZone.class);
        when(zone.containsPosition(BlockPos.ZERO)).thenReturn(true);
        when(animal.isAlive()).thenReturn(true);
        when(villager.getMainHandItem()).thenReturn(item);
        set(work, "claimed", true);
        set(work, work instanceof ShearAnimal ? "targetSheep" : "targetAnimal", animal);
        set(work, work instanceof SlaughterAnimal ? "butchery" : "workplace", zone);
        work.startWork(0, PhysicalWork.actionTicks(villager));
        return work;
    }

    private void tick(PhysicalWork work, int start, int end) {
        for (int time = start; time <= end; time++) {
            work.tickOrStop(level, villager, time);
        }
    }

    private void set(PhysicalWork work, String name, Object value) throws ReflectiveOperationException {
        Field field = work.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(work, value);
    }
}
