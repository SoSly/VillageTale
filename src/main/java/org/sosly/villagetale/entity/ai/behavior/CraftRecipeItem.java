package org.sosly.villagetale.entity.ai.behavior;

import com.google.common.collect.ImmutableMap;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.NotNull;
import org.sosly.villagetale.api.IProfession;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.data.CraftingMethod;
import org.sosly.villagetale.data.RecipeManager;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.CraftingOrder;
import org.sosly.villagetale.helper.ContainerHelper;
import org.sosly.villagetale.helper.ItemMatcher;
import org.sosly.villagetale.helper.VillagePlayer;
import org.sosly.villagetale.helper.VillagesHelper;

public class CraftRecipeItem extends VillagerBehavior {
    private static final int TRAVEL_TICKS = 200;
    private static final float DIRECT_CRAFTING_EXHAUSTION = 0.3F;
    private static final float WORKSTATION_LOADING_EXHAUSTION = 0.2F;
    private static final double MAX_SUCCESS_PERCENT = 99.0;
    private boolean claimed;
    private CraftingOrder order;
    private IProfession profession;
    private List<? extends Predicate<ItemStack>> ingredients;
    private Predicate<BlockState> workstationFilter;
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

        CraftingOrder selected = CraftingOrder.current(villager);
        if (selected == null || !selected.authorized(villager, level.getGameTime())) {
            CraftingOrder.cancel(villager);
            return false;
        }
        Recipe<?> recipe = selected.recipe();

        BlockPos pos = villager.getBrain().getMemory(MemoryModuleTypes.NEAREST_WORKSTATION.get())
                .orElse(null);
        if (pos == null) {
            return false;
        }

        this.workstationFilter = villager.getProfession().getWorkstationFilter(recipe);
        if (!workstationFilter.test(level.getBlockState(pos))) {
            return false;
        }

        this.order = selected;
        this.ingredients = recipe instanceof SmithingTransformRecipe upgrade
                ? ItemMatcher.smithingInputs(upgrade)
                : recipe.getIngredients().stream().filter(ingredient -> !ingredient.isEmpty()).toList();
        this.workstation = pos;
        this.workplace = zone;
        this.craftingMethod = RecipeManager.getInstance().getCraftingMethod(recipe);

        return ingredientSlots(villager.getInventory()).length > 0;
    }

    @Override
    protected void onStart(@NotNull ServerLevel level, Villager villager, long gameTime) {
        profession = villager.getProfession();
        craftingTicks = 0;
        int actions = craftingMethod == CraftingMethod.FAKE ? ingredients.size() + 1 : 1;
        timing = WorkstationTiming.start(gameTime, TRAVEL_TICKS, actions, villager.getStats().getIntellect());
        claimed = workplace.claim(workstation, villager.getUUID(), timing.reservationTicks(), gameTime);
        if (!claimed) {
            doStop(level, villager, gameTime);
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
        if (CraftingOrder.current(villager) == order) {
            CraftingOrder.cancel(villager);
        }

        if (this.claimed && this.workplace != null && this.workstation != null) {
            this.workplace.release(this.workstation);
        }

        this.claimed = false;
        this.order = null;
        this.profession = null;
        this.ingredients = null;
        this.workstation = null;
        this.workstationFilter = null;
        this.workplace = null;
        this.craftingMethod = null;
    }

    @Override
    protected boolean timedOut(long gameTime) {
        return timing.timedOut(gameTime);
    }

    @Override
    protected boolean canStillUse(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        return claimed && CraftingOrder.current(villager) == order && order.authorized(villager, gameTime);
    }

    @Override
    protected void tick(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        if (!claimed || workstation == null) {
            return;
        }

        if (!villager.blockPosition().closerThan(workstation, CommonConfig.interactionDistance)) {
            return;
        }

        if (!workstationFilter.test(level.getBlockState(workstation))) {
            doStop(level, villager, gameTime);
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

        int[] slots = ingredientSlots(villager.getInventory());
        if (slots.length == 0 || !order.stillAssigned(level, villager)) {
            doStop(level, villager, gameTime);
            return;
        }

        completeCraft(level, villager, gameTime, slots);
    }

    private void completeCraft(ServerLevel level, Villager villager, long gameTime, int[] slots) {
        int[] inputSlots = craftingMethod == CraftingMethod.CONTAINER
                ? RecipeManager.getInstance().getInputSlots(order.recipe()) : null;
        if (inputSlots != null && inputSlots.length == 0) {
            doStop(level, villager, gameTime);
            return;
        }

        RandomSource random = villager.getRandom();
        if (random.nextDouble() * 100 >= successChance(villager.getStats().getIntellect())) {
            consumeIngredient(villager.getInventory(), slots[random.nextInt(slots.length)]);
            applyWorkExhaustion(villager, craftingMethod == CraftingMethod.FAKE
                    ? DIRECT_CRAFTING_EXHAUSTION : WORKSTATION_LOADING_EXHAUSTION);
            doStop(level, villager, gameTime);
            return;
        }

        if (inputSlots != null) {
            handleContainerCrafting(level, villager, inputSlots, slots);
        } else if (craftingMethod == CraftingMethod.INTERACTION) {
            handleInteractionCrafting(level, villager, slots);
        } else {
            handleDirectCrafting(level, villager, gameTime, slots);
            return;
        }
        doStop(level, villager, gameTime);
    }

    private void handleDirectCrafting(ServerLevel level, Villager villager, long gameTime, int[] slots) {
        Container inventory = villager.getInventory();
        ItemStack result = assembleResult(level, inventory, slots);
        if (result.isEmpty()) {
            doStop(level, villager, gameTime);
            return;
        }
        for (int slot : slots) {
            consumeIngredient(inventory, slot);
        }
        villager.storeWorkOutput(result);
        applyWorkExhaustion(villager, DIRECT_CRAFTING_EXHAUSTION);
        craftingTicks = 0;
        if (timedOut(gameTime + timing.handlingTicks()) || ingredientSlots(inventory).length == 0 || !order.renew(villager, gameTime)) {
            doStop(level, villager, gameTime);
        }
    }

    private double successChance(int intellect) {
        long unique = ingredients.stream()
                .map(input -> input instanceof Ingredient ingredient ? ingredient.getStackingIds() : input)
                .distinct().count();
        long difficulty = ingredients.size() + unique * CommonConfig.uniqueMultiplier;
        return Math.min(MAX_SUCCESS_PERCENT, MAX_SUCCESS_PERCENT - difficulty + intellect * CommonConfig.intellectMultiplier);
    }

    private void animateCrafting(ServerLevel level, Villager villager) {
        if (!profession.shouldAnimateCrafting(craftingTicks, timing.handlingTicks(), ingredients.size())) {
            return;
        }

        villager.getLookControl().setLookAt(
            workstation.getX() + 0.5,
            workstation.getY() + 0.5,
            workstation.getZ() + 0.5
        );
        villager.swing(InteractionHand.MAIN_HAND);

        ResourceLocation soundLocation = profession.getCraftingSound(order.recipe()).orElse(null);
        if (soundLocation == null) {
            return;
        }

        SoundEvent soundEvent = BuiltInRegistries.SOUND_EVENT.get(soundLocation);
        if (soundEvent == null) {
            return;
        }

        float pitch = 1.0F + (level.random.nextFloat() - 0.5F) * 0.4F;
        level.playSound(null, workstation, soundEvent, SoundSource.BLOCKS, 0.8F, pitch);
    }

    private void handleContainerCrafting(ServerLevel level, Villager villager, int[] inputSlots, int[] slots) {
        Container inventory = villager.getInventory();
        ContainerHelper.openContainer(level, workstation);

        int maxSlots = Math.min(inputSlots.length, ingredients.size());
        boolean loaded = false;
        for (int i = 0; i < maxSlots; i++) {
            int slot = inputSlots[i];
            ItemStack ingredientStack = inventory.getItem(slots[i]);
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
    }

    private void handleInteractionCrafting(ServerLevel level, Villager villager, int[] slots) {
        Container inventory = villager.getInventory();

        VillagePlayer fakePlayer = new VillagePlayer(level, new GameProfile(UUID.randomUUID(), "[VillageTale]"));
        fakePlayer.setPos(villager.getX(), villager.getY(), villager.getZ());

        boolean loaded = false;
        for (int slot : slots) {
            ItemStack ingredientStack = inventory.getItem(slot);
            if (ingredientStack.isEmpty()) {
                continue;
            }

            fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, ingredientStack.copy());

            BlockState state = level.getBlockState(workstation);
            BlockHitResult hit = level.clip(new ClipContext(
                    fakePlayer.getEyePosition(),
                    workstation.getCenter(),
                    ClipContext.Block.OUTLINE,
                    ClipContext.Fluid.NONE,
                    fakePlayer
                ));
            ItemInteractionResult result = state.useItemOn(fakePlayer.getMainHandItem(), level, fakePlayer, InteractionHand.MAIN_HAND, hit);
            loaded |= result == ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
                    ? state.useWithoutItem(level, fakePlayer, hit).consumesAction() : result.consumesAction();
            ingredientStack.shrink(1);
        }

        if (loaded) {
            applyWorkExhaustion(villager, WORKSTATION_LOADING_EXHAUSTION);
        }
    }

    private int[] ingredientSlots(Container inventory) {
        int[] slots = new int[ingredients.size()];
        int[] reserved = new int[inventory.getContainerSize()];
        for (int i = 0; i < ingredients.size(); i++) {
            int slot = findAvailableSlot(inventory, ingredients.get(i), reserved);
            if (slot < 0) {
                return new int[0];
            }
            reserved[slot]++;
            slots[i] = slot;
        }
        return slots;
    }

    private int findAvailableSlot(Container inventory, Predicate<ItemStack> ingredient, int[] reserved) {
        for (int slot = 0; slot < reserved.length; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.getCount() > reserved[slot] && ingredient.test(stack)) {
                return slot;
            }
        }
        return -1;
    }

    private void consumeIngredient(Container inventory, int slot) {
        ItemStack stack = inventory.getItem(slot);
        stack.shrink(1);
        inventory.setItem(slot, stack);
    }

    private ItemStack assembleResult(ServerLevel level, Container inventory, int[] slots) {
        if (!(order.recipe() instanceof SmithingTransformRecipe upgrade)) {
            return order.recipe().getResultItem(level.registryAccess());
        }

        SmithingRecipeInput inputs = new SmithingRecipeInput(inventory.getItem(slots[0]).copyWithCount(1),
                inventory.getItem(slots[1]).copyWithCount(1), inventory.getItem(slots[2]).copyWithCount(1));
        return upgrade.matches(inputs, level) ? upgrade.assemble(inputs, level.registryAccess()) : ItemStack.EMPTY;
    }
}
