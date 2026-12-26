package org.sosly.villagetale.entity.ai.behavior;

import com.google.common.collect.ImmutableMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.IWantedItem;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.data.Tree;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.helper.VillagesHelper;

public class ChopTree extends PhysicalWork {
    private static final int MINIMUM_DURATION = 40;
    private static final float WORK_EXHAUSTION = 0.5f;

    private boolean claimed;
    private Tree tree;
    private List<BlockPos> logs;
    private ItemStack axe = ItemStack.EMPTY;
    private IVillageZone workplace;

    public ChopTree() {
        super("chop_tree", ImmutableMap.of(
                MemoryModuleTypes.WORK_ZONE.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleTypes.NEAREST_TREE.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleTypes.BUSY.get(), MemoryStatus.VALUE_ABSENT
        ));
    }

    @Override
    protected boolean checkExtraStartConditions(@NotNull ServerLevel level, @NotNull Villager villager) {
        List<IWantedItem> tools = villager.getProfession().getTools();
        if (tools.isEmpty()) {
            return false;
        }

        ItemStack tool = InventoryHelper.getItem(villager, stack -> tools.get(0).getMatcher().test(stack));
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

        this.axe = tool;
        this.workplace = zone;
        this.tree = villager.getBrain().getMemory(MemoryModuleTypes.NEAREST_TREE.get())
                .orElseThrow();

        return true;
    }

    @Override
    protected void onStart(@NotNull ServerLevel level, Villager villager, long gameTime) {
        logs = tree.getBlocks().stream()
                .filter(pos -> level.getBlockState(pos).is(BlockTags.LOGS))
                .toList();
        if (logs.isEmpty()) {
            return;
        }

        int reservation = startWork(gameTime, multiActionTicks(villager, logs.size(), MINIMUM_DURATION));
        claimed = workplace.claim(tree.getBase(), villager.getUUID(), reservation, gameTime);
        if (!claimed) {
            return;
        }

        markBusy(villager, reservation);
        villager.equipWorkItem(axe);

        if (!villager.blockPosition().closerThan(tree.getBase(), CommonConfig.interactionDistance)) {
            villager.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET,
                new WalkTarget(tree.getBase(), 0.5F, 0), TRAVEL_TICKS);
        }
    }

    @Override
    protected void onStop(@NotNull ServerLevel level, Villager villager, long gameTime) {
        villager.getBrain().eraseMemory(MemoryModuleTypes.BUSY.get());
        villager.getBrain().eraseMemory(MemoryModuleTypes.NEAREST_TREE.get());

        if (claimed) {
            workplace.release(tree.getBase());
            level.destroyBlockProgress(villager.getId(), tree.getBase(), -1);
        }

        this.logs = List.of();
        this.tree = null;
        this.axe = ItemStack.EMPTY;
        this.workplace = null;
        this.claimed = false;
    }

    @Override
    protected boolean canStillUse(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        return claimed && workTicks < duration;
    }

    @Override
    protected void tick(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        if (!claimed) {
            return;
        }

        if (!villager.blockPosition().closerThan(tree.getBase(), CommonConfig.interactionDistance)) {
            villager.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET,
                new WalkTarget(tree.getBase(), 0.5F, 0), TRAVEL_TICKS);
            return;
        }

        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);

        if (++workTicks < duration) {
            if (workTicks % 10 == 0) {
                villager.getLookControl().setLookAt(
                    tree.getBase().getX() + 0.5,
                    tree.getBase().getY() + 0.5,
                    tree.getBase().getZ() + 0.5
                );
                villager.swing(InteractionHand.MAIN_HAND);
                level.playSound(null, tree.getBase(), SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 1.0F, 1.0F);
            }

            int progress = (int) ((workTicks / (float) duration) * 10);
            level.destroyBlockProgress(villager.getId(), tree.getBase(), progress);
            return;
        }

        level.destroyBlockProgress(villager.getId(), tree.getBase(), -1);

        int logCount = fellTree(level);
        if (logCount == 0) {
            return;
        }
        applyWorkExhaustion(villager, WORK_EXHAUSTION * logCount);
        axe.setDamageValue(axe.getDamageValue() + logCount);
        if (axe.getDamageValue() >= axe.getMaxDamage()) {
            axe.shrink(1);
            float volume = 0.9F + level.getRandom().nextFloat() * 0.2F;
            float pitch = 0.9F + level.getRandom().nextFloat() * 0.2F;
            level.playSound(null, tree.getBase(), SoundEvents.ITEM_BREAK, SoundSource.NEUTRAL, volume, pitch);
        }

        if (!succeeds(villager, (long) logCount * CommonConfig.treeDifficultyMultiplier)) {
            villager.hurt(level.damageSources().generic(), logCount);
            VillagerPanicTrigger.panic(villager);
        }
    }

    private int fellTree(ServerLevel level) {
        int logCount = 0;
        for (BlockPos log : logs) {
            if (!level.getBlockState(log).is(BlockTags.LOGS) || !level.destroyBlock(log, true)) {
                continue;
            }
            logCount++;
            float volume = 0.9F + level.getRandom().nextFloat() * 0.2F;
            float pitch = 0.9F + level.getRandom().nextFloat() * 0.2F;
            level.playSound(null, log, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, volume, pitch);
        }
        return logCount;
    }
}
