package org.sosly.villagetale.entity.ai.sensor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import org.sosly.villagetale.data.WantedItem;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.mine.MineTarget;
import org.sosly.villagetale.mine.MineWork;

public class WhatShouldIMine extends VillagerSensor {
    private BlockState upgradeFor;

    public WhatShouldIMine() {
        super("what_should_i_mine");
    }

    @Override
    protected void doTick(ServerLevel level, Villager villager) {
        var brain = villager.getBrain();
        if (!brain.isActive(Activity.WORK) || !brain.hasMemoryValue(MemoryModuleTypes.CURRENT_STRUCTURE.get())
                || brain.hasMemoryValue(MemoryModuleTypes.BUSY.get()) || brain.hasMemoryValue(MemoryModuleTypes.WANTED_ITEM.get())
                || brain.hasMemoryValue(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get()) || brain.hasMemoryValue(MemoryModuleType.WALK_TARGET)) {
            return;
        }
        MineWork work = MineWork.current(level, villager);
        if (work == null || InventoryHelper.getItem(villager, stack -> stack.is(ItemTags.PICKAXES)).isEmpty()) {
            brain.eraseMemory(MemoryModuleTypes.WHICH_BLOCK_TO_BUILD.get());
            return;
        }
        if (returnReplacedTools(work, villager)) {
            return;
        }
        MineTarget target = MineTarget.select(work, villager);
        if (target.pos() == null) {
            brain.eraseMemory(MemoryModuleTypes.WHICH_BLOCK_TO_BUILD.get());
            if (target.missingToolFor() != null) {
                requestPickaxe(level, villager, target.missingToolFor());
            } else if (!work.plan().matches(level)) {
                observe(level, villager, "blocked");
            }
            return;
        }
        resetObservation();
        BlockPos pos = target.pos();
        brain.setMemoryWithExpiry(MemoryModuleTypes.WHICH_BLOCK_TO_BUILD.get(), pos, 2400);
        brain.setMemoryWithExpiry(MemoryModuleTypes.WORK_POS.get(), GlobalPos.of(level.dimension(), target.approach()), 2400);
        BlockState expected = work.plan().expected(pos);
        if (level.getBlockState(pos).isAir() && MineTarget.material(villager, expected).isEmpty()) {
            Item material = expected.getBlock().asItem();
            request(villager, new WantedItem(stack -> stack.is(material), 1, 0));
        }
    }

    private boolean returnReplacedTools(MineWork work, Villager villager) {
        if (upgradeFor == null || work.tool(villager, upgradeFor).isEmpty()) {
            return false;
        }
        Map<ResourceLocation, Integer> obsolete = new HashMap<>();
        var inventory = villager.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack tool = inventory.getItem(i);
            if (tool.is(ItemTags.PICKAXES) && !tool.isCorrectToolForDrops(upgradeFor)) {
                obsolete.merge(BuiltInRegistries.ITEM.getKey(tool.getItem()), 1, Integer::sum);
            }
        }
        upgradeFor = null;
        if (obsolete.isEmpty()) {
            return false;
        }
        villager.getBrain().setMemoryWithExpiry(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get(), obsolete, 1200);
        return true;
    }

    private void requestPickaxe(ServerLevel level, Villager villager, BlockState state) {
        upgradeFor = state;
        var canHarvest = MineWork.pickaxeFor(state);
        Item tool = List.of(Items.WOODEN_PICKAXE, Items.STONE_PICKAXE, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE)
                .stream().filter(item -> canHarvest.test(item.getDefaultInstance())).findFirst().orElse(null);
        if (tool != null) {
            observeNamed(level, villager, "upgrade", tool.getDescriptionId());
        } else {
            observeNamed(level, villager, "tool", state.getBlock().getDescriptionId());
        }
        request(villager, new WantedItem(canHarvest, 1, 0));
    }

    private void request(Villager villager, WantedItem want) {
        var brain = villager.getBrain();
        brain.setMemoryWithExpiry(MemoryModuleTypes.WANTED_ITEM.get(), want, 2400);
        brain.eraseMemory(MemoryModuleTypes.ALREADY_SCANNED_STORAGES.get());
        brain.eraseMemory(MemoryModuleTypes.FOUND_ITEM.get());
    }

    @Override
    public Set<MemoryModuleType<?>> requires() {
        return Set.of(MemoryModuleTypes.CURRENT_STRUCTURE.get(), MemoryModuleTypes.WHICH_BLOCK_TO_BUILD.get(),
                MemoryModuleTypes.WORK_POS.get(), MemoryModuleTypes.WANTED_ITEM.get(), MemoryModuleTypes.BUSY.get(),
                MemoryModuleTypes.ITEMS_TO_DEPOSIT.get(), MemoryModuleTypes.ALREADY_SCANNED_STORAGES.get(),
                MemoryModuleTypes.FOUND_ITEM.get(), MemoryModuleType.WALK_TARGET);
    }
}
