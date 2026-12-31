package org.sosly.villagetale.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

abstract class LedgerBase extends Item {
    LedgerBase(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack getRecipeRemainder(ItemStack stack) {
        return stack.copy();
    }
}
