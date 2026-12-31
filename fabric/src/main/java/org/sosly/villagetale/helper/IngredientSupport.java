package org.sosly.villagetale.helper;

import net.minecraft.world.item.crafting.Ingredient;

final class IngredientSupport {
    private IngredientSupport() {}

    static boolean simple(Ingredient ingredient) {
        return !ingredient.requiresTesting();
    }
}
