package org.sosly.villagetale.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

abstract class LedgerBase extends Item {
    LedgerBase(Properties properties) {
        super(properties);
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return true;
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        return stack.copy();
    }
}
