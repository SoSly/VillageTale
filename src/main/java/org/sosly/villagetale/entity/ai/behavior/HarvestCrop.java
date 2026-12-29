package org.sosly.villagetale.entity.ai.behavior;

import com.google.common.collect.ImmutableMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.GatheringOrder;
import org.sosly.villagetale.entity.ai.ToolReplacements;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.helper.VillagesHelper;

public class HarvestCrop extends PhysicalWork {
    private static final float WORK_EXHAUSTION = 0.6f;

    boolean claimed;
    BlockPos pos;

    ItemStack tool = ItemStack.EMPTY;
    IVillageZone workplace;

    public HarvestCrop() {
        super("harvest_crop", ImmutableMap.of(
                MemoryModuleTypes.WORK_ZONE.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleTypes.NEAREST_HARVESTABLE_CROP.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleTypes.BUSY.get(), MemoryStatus.VALUE_ABSENT
        ));
    }

    @Override
    protected boolean checkExtraStartConditions(@NotNull ServerLevel level, @NotNull Villager villager) {
        ItemStack tool = InventoryHelper.getItem(villager, stack -> stack.is(ItemTags.HOES));
        if (tool.isEmpty()) {
            return false;
        }

        IVillageZone zone = VillagesHelper.getWorkplaceZone(level, villager);
        if (zone == null) {
            return false;
        }

        if (!zone.containsPosition(villager.blockPosition())) {
            return false;
        }

        this.tool = tool;
        this.workplace = zone;
        return true;
    }

    @Override
    protected void onStart(@NotNull ServerLevel level, Villager villager, long gameTime) {
        pos = villager.getBrain().getMemory(MemoryModuleTypes.NEAREST_HARVESTABLE_CROP.get()).orElse(null);
        if (pos == null) {
            return;
        }

        BlockState state = level.getBlockState(pos.above());
        if (!(state.getBlock() instanceof CropBlock crop) || !crop.isMaxAge(state)) {
            return;
        }
        int reservation = startWork(gameTime, actionTicks(villager));
        if (!workplace.claim(pos, villager.getUUID(), reservation, gameTime)) {
            return;
        }
        claimed = GatheringOrder.claim(level, villager, GatheringOrder.crop(crop));
        if (!claimed) {
            workplace.release(pos);
            return;
        }

        markBusy(villager, reservation);
        villager.equipWorkItem(tool);

        if (villager.blockPosition().closerThan(pos, CommonConfig.interactionDistance)) {
            return;
        }

        villager.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET,
            new WalkTarget(pos, 0.5F, 1), TRAVEL_TICKS);
    }

    @Override
    protected void onStop(@NotNull ServerLevel level, Villager villager, long gameTime) {
        villager.getBrain().eraseMemory(MemoryModuleTypes.BUSY.get());
        villager.getBrain().eraseMemory(MemoryModuleTypes.NEAREST_HARVESTABLE_CROP.get());

        if (claimed) {
            GatheringOrder.cancel(villager);
            workplace.release(pos);
            claimed = false;
        }
        this.pos = null;
        this.tool = ItemStack.EMPTY;
        this.workplace = null;
    }

    @Override
    protected boolean canStillUse(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        return claimed && workTicks < duration;
    }

    @Override
    protected void tick(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        if (!claimed || pos == null) {
            return;
        }

        if (!villager.blockPosition().closerThan(pos, CommonConfig.interactionDistance)) {
            return;
        }

        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        if (++workTicks < duration) {
            if (workTicks % 10 == 0) {
                villager.getLookControl().setLookAt(
                    pos.getX() + 0.5,
                    pos.getY() + 0.5,
                    pos.getZ() + 0.5
                );
                villager.swing(InteractionHand.MAIN_HAND);
            }
            return;
        }

        GatheringOrder.cancel(villager);
        BlockPos cropPos = pos.above();
        BlockState cropState = level.getBlockState(cropPos);
        if (!(cropState.getBlock() instanceof CropBlock cropBlock) || !cropBlock.isMaxAge(cropState)) {
            return;
        }

        boolean success = succeeds(villager);
        level.destroyBlock(cropPos, success);
        if (!success && level.getBlockState(pos).is(Blocks.FARMLAND)) {
            level.setBlockAndUpdate(pos, Blocks.DIRT.defaultBlockState());
        }
        level.playSound(null, cropPos, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
        applyWorkExhaustion(villager, WORK_EXHAUSTION);

        tool.setDamageValue(tool.getDamageValue() + 1);
        if (tool.getDamageValue() >= tool.getMaxDamage()) {
            tool.shrink(1);
            level.playSound(null, cropPos, SoundEvents.ITEM_BREAK, SoundSource.NEUTRAL, 1.0F, 1.0F);
        }
        ToolReplacements.afterUse(level, villager, tool);
    }
}
