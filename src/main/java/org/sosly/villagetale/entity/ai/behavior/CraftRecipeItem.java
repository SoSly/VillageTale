package org.sosly.villagetale.entity.ai.behavior;

import com.google.common.collect.ImmutableMap;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.data.CraftingMethod;
import org.sosly.villagetale.data.RecipeManager;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.ContainerHelper;
import org.sosly.villagetale.helper.VillagerHelper;
import org.sosly.villagetale.helper.VillagesHelper;

public class CraftRecipeItem extends VillagerBehavior {
    private static final int TRAVEL_TICKS = 200;
    private static final float DIRECT_CRAFTING_EXHAUSTION = 0.3F;
    private static final float WORKSTATION_LOADING_EXHAUSTION = 0.2F;
    private static final double MAX_SUCCESS_PERCENT = 99.0;
    private boolean claimed;
    private Recipe<?> recipe;
    private List<Ingredient> ingredients;
    private BlockPos workstation;
    private IVillageZone workplace;
    private CraftingMethod craftingMethod;
    private WorkstationTiming timing;
    private int craftingTicks;

    public CraftRecipeItem() {
        super("craft_recipe_item", ImmutableMap.of(
                MemoryModuleTypes.WORK_ZONE.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleTypes.NEAREST_WORKSTATION.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleTypes.CURRENT_RECIPE.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleTypes.BUSY.get(), MemoryStatus.VALUE_ABSENT
        ));
    }

    @Override
    protected boolean checkExtraStartConditions(@NotNull ServerLevel level, @NotNull Villager villager) {
        IVillageZone zone = VillagesHelper.getWorkplaceZone(level, villager);
        if (zone == null) {
            return false;
        }

        if (!zone.containsPosition(villager.blockPosition())) {
            return false;
        }

        Recipe<?> recipe = VillagerHelper.getCurrentRecipe(level, villager);
        if (recipe == null) {
            return false;
        }

        BlockPos pos = villager.getBrain().getMemory(MemoryModuleTypes.NEAREST_WORKSTATION.get())
                .orElse(null);
        if (pos == null) {
            return false;
        }

        this.recipe = recipe;
        this.ingredients = recipe.getIngredients().stream().filter(ingredient -> !ingredient.isEmpty()).toList();
        this.workstation = pos;
        this.workplace = zone;
        this.craftingMethod = RecipeManager.getInstance().getCraftingMethod(recipe);

        return hasAllIngredients(villager.getInventory());
    }

    @Override
    protected void onStart(@NotNull ServerLevel level, Villager villager, long gameTime) {
        craftingTicks = 0;
        int actions = craftingMethod == CraftingMethod.FAKE ? ingredients.size() + 1 : 1;
        timing = WorkstationTiming.start(gameTime, TRAVEL_TICKS, actions, villager.getStats().getIntellect());
        claimed = workplace.claim(workstation, villager.getUUID(), timing.reservationTicks(), gameTime);
        if (!claimed) {
            return;
        }

        markBusy(villager, timing.reservationTicks());

        if (villager.blockPosition().closerThan(workstation, CommonConfig.interactionDistance)) {
            return;
        }

        villager.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET,
                new WalkTarget(workstation, 0.5f, 1), TRAVEL_TICKS);
    }

    @Override
    protected void onStop(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        villager.getBrain().eraseMemory(MemoryModuleTypes.BUSY.get());
        villager.getBrain().eraseMemory(MemoryModuleTypes.NEAREST_WORKSTATION.get());
        villager.getBrain().eraseMemory(MemoryModuleTypes.CURRENT_RECIPE.get());

        if (this.claimed && this.workplace != null && this.workstation != null) {
            this.workplace.release(this.workstation);
        }

        this.claimed = false;
        this.recipe = null;
        this.ingredients = null;
        this.workstation = null;
        this.workplace = null;
        this.craftingMethod = null;
    }

    @Override
    protected boolean timedOut(long gameTime) {
        return timing.timedOut(gameTime);
    }

    @Override
    protected boolean canStillUse(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        return claimed;
    }

    @Override
    protected void tick(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        if (!claimed || workstation == null) {
            return;
        }

        if (!villager.blockPosition().closerThan(workstation, CommonConfig.interactionDistance)) {
            return;
        }

        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);

        craftingTicks++;
        if (craftingMethod == CraftingMethod.FAKE) {
            animateCrafting(level, villager);
        }
        if (craftingTicks < timing.handlingTicks()) {
            return;
        }

        if (!hasAllIngredients(villager.getInventory())) {
            doStop(level, villager, gameTime);
            return;
        }

        completeCraft(level, villager, gameTime);
    }

    private void completeCraft(ServerLevel level, Villager villager, long gameTime) {
        int[] inputSlots = craftingMethod == CraftingMethod.CONTAINER
                ? RecipeManager.getInstance().getInputSlots(recipe) : null;
        if (inputSlots != null && inputSlots.length == 0) {
            return;
        }

        RandomSource random = villager.getRandom();
        if (random.nextDouble() * 100 >= successChance(villager.getStats().getIntellect())) {
            consumeIngredient(villager.getInventory(), ingredients.get(random.nextInt(ingredients.size())));
            applyWorkExhaustion(villager, craftingMethod == CraftingMethod.FAKE
                    ? DIRECT_CRAFTING_EXHAUSTION : WORKSTATION_LOADING_EXHAUSTION);
            doStop(level, villager, gameTime);
            return;
        }

        if (inputSlots != null) {
            handleContainerCrafting(level, villager, inputSlots);
            return;
        }
        if (craftingMethod == CraftingMethod.INTERACTION) {
            handleInteractionCrafting(level, villager);
            return;
        }

        consumeIngredients(villager.getInventory());
        produceResult(level, villager);
        craftingTicks = 0;
        if (timedOut(gameTime + timing.handlingTicks()) || !hasAllIngredients(villager.getInventory())) {
            doStop(level, villager, gameTime);
        }
    }

    private double successChance(int intellect) {
        long unique = ingredients.stream().map(Ingredient::getStackingIds).distinct().count();
        long difficulty = ingredients.size() + unique * CommonConfig.uniqueMultiplier;
        return Math.min(MAX_SUCCESS_PERCENT, MAX_SUCCESS_PERCENT - difficulty + intellect * CommonConfig.intellectMultiplier);
    }

    private void animateCrafting(ServerLevel level, Villager villager) {
        if (craftingTicks % 10 != 0) {
            return;
        }

        villager.getLookControl().setLookAt(
            workstation.getX() + 0.5,
            workstation.getY() + 0.5,
            workstation.getZ() + 0.5
        );
        villager.swing(InteractionHand.MAIN_HAND);

        ResourceLocation soundLocation = RecipeManager.getInstance().getCraftingSound(recipe).orElse(null);
        if (soundLocation == null) {
            return;
        }

        SoundEvent soundEvent = ForgeRegistries.SOUND_EVENTS.getValue(soundLocation);
        if (soundEvent == null) {
            return;
        }

        float pitch = 1.0F + (level.random.nextFloat() - 0.5F) * 0.4F;
        level.playSound(null, workstation, soundEvent, SoundSource.BLOCKS, 0.8F, pitch);
    }

    private void handleContainerCrafting(ServerLevel level, Villager villager, int[] inputSlots) {
        Container inventory = villager.getInventory();
        ContainerHelper.openContainer(level, workstation);

        int maxSlots = Math.min(inputSlots.length, ingredients.size());
        boolean loaded = false;
        for (int i = 0; i < maxSlots; i++) {
            Ingredient ingredient = ingredients.get(i);
            int slot = inputSlots[i];

            ItemStack ingredientStack = findIngredientInInventory(inventory, ingredient);
            if (ingredientStack.isEmpty()) {
                continue;
            }

            ItemStack toPlace = ingredientStack.copy();
            toPlace.setCount(1);

            int placed = ContainerHelper.placeItemInSlot(level, workstation, slot, toPlace);
            if (placed > 0) {
                ingredientStack.shrink(placed);
                loaded = true;
            }
        }

        if (loaded) {
            applyWorkExhaustion(villager, WORKSTATION_LOADING_EXHAUSTION);
        }

        workplace.release(workstation);
        this.claimed = false;
    }

    private void handleInteractionCrafting(ServerLevel level, Villager villager) {
        Container inventory = villager.getInventory();

        FakePlayer fakePlayer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "[VillageTale]"));
        fakePlayer.setPos(villager.getX(), villager.getY(), villager.getZ());

        boolean loaded = false;
        for (Ingredient ingredient : ingredients) {
            ItemStack ingredientStack = findIngredientInInventory(inventory, ingredient);
            if (ingredientStack.isEmpty()) {
                continue;
            }

            fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, ingredientStack.copy());

            BlockState state = level.getBlockState(workstation);
            InteractionResult result = state.use(level, fakePlayer, InteractionHand.MAIN_HAND,
                level.clip(new ClipContext(
                    fakePlayer.getEyePosition(),
                    workstation.getCenter(),
                    ClipContext.Block.OUTLINE,
                    ClipContext.Fluid.NONE,
                    fakePlayer
                )));

            loaded |= result.consumesAction();
            ingredientStack.shrink(1);
        }

        if (loaded) {
            applyWorkExhaustion(villager, WORKSTATION_LOADING_EXHAUSTION);
        }

        workplace.release(workstation);
        this.claimed = false;
    }

    private ItemStack findIngredientInInventory(Container inventory, Ingredient ingredient) {
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && ingredient.test(stack)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private boolean hasAllIngredients(Container inventory) {
        return !ingredients.isEmpty() && ingredients.stream()
                .allMatch(ingredient -> !findIngredientInInventory(inventory, ingredient).isEmpty());
    }

    private void consumeIngredients(Container inventory) {
        for (Ingredient ingredient : ingredients) {
            consumeIngredient(inventory, ingredient);
        }
    }

    private void consumeIngredient(Container inventory, Ingredient ingredient) {
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty() || !ingredient.test(stack)) {
                continue;
            }

            stack.shrink(1);
            inventory.setItem(i, stack);
            return;
        }
    }

    private void produceResult(ServerLevel level, Villager villager) {
        ItemStack result = recipe.getResultItem(level.registryAccess());
        if (result.isEmpty()) {
            return;
        }

        villager.storeWorkOutput(result);
        applyWorkExhaustion(villager, DIRECT_CRAFTING_EXHAUSTION);
    }
}
