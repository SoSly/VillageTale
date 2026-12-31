package org.sosly.villagetale.entity.ai.behavior;

import com.google.common.collect.ImmutableMap;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import org.sosly.villagetale.api.IWantedItem;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.ItemMatcher;

public class EatFood extends VillagerBehavior {
    private static final int EATING_DURATION = 32;
    private static final int EATING_THRESHOLD = 18;

    private ItemStack foodToEat = ItemStack.EMPTY;

    public EatFood() {
        super("eat_food", ImmutableMap.of(
            MemoryModuleTypes.CAN_EAT.get(), MemoryStatus.VALUE_PRESENT,
            MemoryModuleTypes.BUSY.get(), MemoryStatus.VALUE_ABSENT
        ), EATING_DURATION + 1);
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, Villager villager) {

        Boolean canEat = villager.getBrain().getMemory(MemoryModuleTypes.CAN_EAT.get()).orElse(false);
        if (!canEat) {
            return false;
        }

        int foodLevel = villager.getFoodData().getFoodLevel();
        if (foodLevel >= EATING_THRESHOLD) {
            return false;
        }

        this.foodToEat = findBestFood(villager);
        return !this.foodToEat.isEmpty();
    }

    @Override
    protected void onStart(ServerLevel level, Villager villager, long gameTime) {
        if (!villager.equipWorkItem(this.foodToEat)) {
            return;
        }
        villager.getBrain().setMemoryWithExpiry(MemoryModuleTypes.BUSY.get(), true, EATING_DURATION + 1L);
        villager.startUsingItem(InteractionHand.MAIN_HAND);
    }

    @Override
    protected boolean canStillUse(ServerLevel level, Villager villager, long gameTime) {
        return villager.isUsingItem() && villager.getMainHandItem() == this.foodToEat;
    }

    @Override
    protected void onStop(ServerLevel level, Villager villager, long gameTime) {
        villager.stopUsingItem();
        villager.getBrain().eraseMemory(MemoryModuleTypes.BUSY.get());
        this.foodToEat = ItemStack.EMPTY;
    }

    private ItemStack findBestFood(Villager villager) {
        Container inventory = villager.getInventory();
        List<IWantedItem> foodMatchers = ItemMatcher.FOOD.getFor(villager);

        ItemStack bestFood = ItemStack.EMPTY;
        float bestSaturation = 0.0f;

        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack item = inventory.getItem(i);
            if (item.isEmpty()) {
                continue;
            }

            boolean isFood = foodMatchers.stream()
                .anyMatch(food -> food.getMatcher().test(item));

            if (!isFood) {
                continue;
            }

            FoodProperties foodProperties = item.get(DataComponents.FOOD);
            if (foodProperties == null) {
                continue;
            }

            float saturation = foodProperties.nutrition() == 0 ? 0 : foodProperties.saturation() / (foodProperties.nutrition() * 2.0F);
            if (saturation > bestSaturation) {
                bestFood = item;
                bestSaturation = saturation;
            }
        }

        return bestFood;
    }
}
