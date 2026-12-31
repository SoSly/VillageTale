package org.sosly.villagetale.entity.ai.behavior;

import java.util.Map;
import java.util.OptionalDouble;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.ToolReplacements;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.structure.ConstructionSite;
import org.sosly.villagetale.structure.StructurePlan;

public class BuildBlock extends PhysicalWork {
    private static final float WORK_EXHAUSTION = 0.5F;
    private static final int SWING_INTERVAL = 10;
    private final BiFunction<ServerLevel, Villager, ? extends ConstructionSite> resolve;
    private ConstructionSite site;
    private BlockPos pos;
    private BlockState original;
    private BlockState result;
    private ItemStack held;

    public BuildBlock(BiFunction<ServerLevel, Villager, ? extends ConstructionSite> resolve) {
        super("build_block", Map.of(
                MemoryModuleTypes.CURRENT_STRUCTURE.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleTypes.WHICH_BLOCK_TO_BUILD.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleTypes.BUSY.get(), MemoryStatus.VALUE_ABSENT,
                MemoryModuleTypes.WANTED_ITEM.get(), MemoryStatus.VALUE_ABSENT,
                MemoryModuleTypes.ITEMS_TO_DEPOSIT.get(), MemoryStatus.VALUE_ABSENT,
                MemoryModuleType.WALK_TARGET, MemoryStatus.VALUE_ABSENT));
        this.resolve = resolve;
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, Villager villager) {
        pos = villager.getBrain().getMemory(MemoryModuleTypes.WHICH_BLOCK_TO_BUILD.get()).orElseThrow();
        if (!villager.blockPosition().closerThan(pos, CommonConfig.interactionDistance)) {
            return false;
        }
        site = resolve.apply(level, villager);
        if (site == null || site.plan().expected(pos) == null) {
            return false;
        }
        original = level.getBlockState(pos);
        BlockState target = site.plan().expected(pos);
        if (StructurePlan.matches(original, target)) {
            villager.getBrain().eraseMemory(MemoryModuleTypes.WHICH_BLOCK_TO_BUILD.get());
            return false;
        }
        result = original.isAir() ? target : Blocks.AIR.defaultBlockState();
        held = original.isAir() ? InventoryHelper.getItem(villager, stack -> stack.is(target.getBlock().asItem()))
                : site.tool(villager, original);
        if (held.isEmpty() || !site.safe(villager, pos, result)) {
            return false;
        }
        return claimWork(level, villager);
    }

    boolean claimWork(ServerLevel level, Villager villager) {
        if (original.isAir()) {
            duration = actionTicks(villager);
        } else {
            OptionalDouble ticks = playerBreakTicks(level, pos, original, held);
            if (ticks.isEmpty()) {
                return false;
            }
            duration = breakDuration(villager, ticks.getAsDouble());
        }
        return site.zone().claim(pos, villager.getUUID(), duration + 2, level.getGameTime());
    }

    @Override
    protected void onStart(ServerLevel level, Villager villager, long gameTime) {
        markBusy(villager, startWork(gameTime, duration));
        villager.equipWorkItem(held);
    }

    @Override
    protected boolean canStillUse(ServerLevel level, Villager villager, long gameTime) {
        return workTicks < duration && !held.isEmpty() && villager.getMainHandItem() == held
                && level.getBlockState(pos) == original && villager.blockPosition().closerThan(pos, CommonConfig.interactionDistance);
    }

    @Override
    protected void tick(ServerLevel level, Villager villager, long gameTime) {
        villager.getLookControl().setLookAt(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        workTicks++;
        if (workTicks % Math.min(duration, SWING_INTERVAL) == 0) {
            villager.swing(InteractionHand.MAIN_HAND);
            if (!original.isAir()) {
                level.playSound(null, pos, original.getSoundType().getHitSound(), SoundSource.BLOCKS, 1, 1);
            }
        }
        if (workTicks < duration) {
            if (!original.isAir()) {
                level.destroyBlockProgress(villager.getId(), pos, workTicks * 10 / duration);
            }
            return;
        }
        ConstructionSite current = resolve.apply(level, villager);
        if (current == null || current.zone() != site.zone() || current.plan().expected(pos) != site.plan().expected(pos)
                || !current.safe(villager, pos, result)) {
            return;
        }
        if (original.isAir()) {
            place(level, villager);
        } else {
            excavate(level, villager);
        }
    }

    private void place(ServerLevel level, Villager villager) {
        boolean success = succeeds(villager, CommonConfig.treeDifficultyMultiplier);
        if (success && !level.setBlockAndUpdate(pos, result)) {
            return;
        }
        held.shrink(1);
        applyWorkExhaustion(villager, WORK_EXHAUSTION);
        if (success) {
            level.playSound(null, pos, result.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1, 1);
        }
    }

    private void excavate(ServerLevel level, Villager villager) {
        BlockEntity entity = level.getBlockEntity(pos);
        if (!level.destroyBlock(pos, false, villager)) {
            return;
        }
        if (level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) {
            Block.getDrops(original, level, pos, entity, villager, held).forEach(villager::storeWorkOutput);
            original.spawnAfterBreak(level, pos, held, false);
        }
        held.hurtAndBreak(1, villager, EquipmentSlot.MAINHAND);
        ToolReplacements.afterUse(level, villager, held);
        applyWorkExhaustion(villager, WORK_EXHAUSTION);
        if (!succeeds(villager, CommonConfig.treeDifficultyMultiplier)) {
            villager.hurt(level.damageSources().generic(), 1);
            VillagerPanicTrigger.panic(villager);
        }
    }

    @Override
    protected void onStop(ServerLevel level, Villager villager, long gameTime) {
        if (!original.isAir()) {
            level.destroyBlockProgress(villager.getId(), pos, -1);
        }
        site.zone().release(pos);
        villager.getBrain().eraseMemory(MemoryModuleTypes.BUSY.get());
        villager.getBrain().eraseMemory(MemoryModuleTypes.WHICH_BLOCK_TO_BUILD.get());
        site = null;
        held = ItemStack.EMPTY;
    }
}
