package org.sosly.villagetale.entity.ai.behavior;

import com.google.common.collect.ImmutableMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.jetbrains.annotations.NotNull;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.IWantedItem;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.entity.EntityTypes;
import org.sosly.villagetale.entity.FishingBobber;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.ToolReplacements;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.helper.VillagesHelper;

public class CatchFish extends PhysicalWork {
    private static final int MIN_BITE_TICKS = 120;
    private static final int MAX_BITE_TICKS = 680;
    private static final float WORK_EXHAUSTION = 0.5f;

    private enum Phase {
        CASTING,
        WAITING_FOR_BITE,
        REELING_IN,
        FINISHED
    }

    private BlockPos fishingSpot;
    private BlockPos standingSpot;
    private Phase currentPhase = Phase.FINISHED;
    private int phaseTicks;
    private int actionDuration;
    private int biteDelay;
    private ItemStack rod = ItemStack.EMPTY;
    private IVillageZone workplace;
    private FishingBobber bobber;

    public CatchFish() {
        super("catch_fish", ImmutableMap.of(
                MemoryModuleTypes.WORK_ZONE.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleTypes.NEAREST_FISHING_SPOT.get(), MemoryStatus.VALUE_PRESENT,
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

        this.rod = tool;
        this.workplace = zone;
        this.fishingSpot = villager.getBrain().getMemory(MemoryModuleTypes.NEAREST_FISHING_SPOT.get())
                .orElseThrow();
        this.standingSpot = findBestStandingSpot(level, villager);

        if (this.standingSpot == null) {
            return false;
        }

        return true;
    }

    @Override
    protected void onStart(@NotNull ServerLevel level, Villager villager, long gameTime) {
        actionDuration = Math.min(actionTicks(villager), (MAX_WORK_TICKS - MAX_BITE_TICKS) / 2);
        biteDelay = level.getRandom().nextIntBetweenInclusive(MIN_BITE_TICKS, MAX_BITE_TICKS);
        int reservation = startWork(gameTime, 2 * actionDuration + biteDelay);
        beginPhase(Phase.CASTING);
        markBusy(villager, reservation);
        villager.equipWorkItem(rod);

        if (!villager.blockPosition().closerThan(this.standingSpot, 2)) {
            villager.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET,
                new WalkTarget(this.standingSpot, 0.5F, 0), TRAVEL_TICKS);
        }
    }

    @Override
    protected void onStop(@NotNull ServerLevel level, Villager villager, long gameTime) {
        villager.getBrain().eraseMemory(MemoryModuleTypes.BUSY.get());
        villager.getBrain().eraseMemory(MemoryModuleTypes.NEAREST_FISHING_SPOT.get());
        villager.setFishingPos(null);

        if (this.bobber != null && !this.bobber.isRemoved()) {
            this.bobber.discard();
        }

        beginPhase(Phase.FINISHED);
        this.fishingSpot = null;
        this.standingSpot = null;
        this.rod = ItemStack.EMPTY;
        this.workplace = null;
        this.bobber = null;
    }

    @Override
    protected boolean canStillUse(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        return currentPhase != Phase.FINISHED && (bobber == null || !bobber.isRemoved());
    }

    @Override
    protected void tick(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        if (!villager.blockPosition().closerThan(this.standingSpot, 2)) {
            villager.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET,
                    new WalkTarget(this.standingSpot, 0.5F, 0), TRAVEL_TICKS);
            return;
        }

        villager.getLookControl().setLookAt(
                fishingSpot.getX() + 0.5,
                fishingSpot.getY() + 0.5,
                fishingSpot.getZ() + 0.5
        );

        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        phaseTicks++;
        switch (currentPhase) {
            case CASTING -> tickCasting(level, villager);
            case WAITING_FOR_BITE -> tickWaitingForBite(level);
            case REELING_IN -> tickReelingIn(level, villager);
            default -> { }
        }
    }

    private void beginPhase(Phase phase) {
        currentPhase = phase;
        phaseTicks = 0;
    }

    private void tickCasting(ServerLevel level, Villager villager) {
        if (phaseTicks < actionDuration) {
            return;
        }
        cast(level, villager);
        beginPhase(Phase.WAITING_FOR_BITE);
    }

    private void tickWaitingForBite(ServerLevel level) {
        if (phaseTicks == 1) {
            splash(level, 0.25F, 1.0F);
        }
        if (phaseTicks < biteDelay) {
            return;
        }
        splash(level, 0.5F, 1.2F);
        beginPhase(Phase.REELING_IN);
    }

    private void tickReelingIn(ServerLevel level, Villager villager) {
        if (phaseTicks < actionDuration) {
            return;
        }
        retrieve(level, villager);
        beginPhase(Phase.FINISHED);
    }

    private void splash(ServerLevel level, float volume, float pitch) {
        float variation = (level.getRandom().nextFloat() - level.getRandom().nextFloat()) * 0.4F;
        level.playSound(null, fishingSpot, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.NEUTRAL, volume, pitch + variation);
    }

    void cast(ServerLevel level, Villager villager) {
        villager.setFishingPos(fishingSpot);
        bobber = new FishingBobber(EntityTypes.FISHING_BOBBER.get(), level);
        bobber.setOwner(villager);
        bobber.setPos(fishingSpot.getX() + 0.5, fishingSpot.getY() + 0.9, fishingSpot.getZ() + 0.5);
        level.addFreshEntity(bobber);
        level.playSound(null, villager.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.NEUTRAL, 0.5F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
    }

    private void retrieve(ServerLevel level, Villager villager) {
        villager.setFishingPos(null);
        if (succeeds(villager)) {
            generateFishingLoot(level, villager);
        }
        level.playSound(null, villager.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.NEUTRAL, 1.0F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));

        applyWorkExhaustion(villager, WORK_EXHAUSTION);
        rod.setDamageValue(rod.getDamageValue() + 1);
        if (rod.getDamageValue() >= rod.getMaxDamage()) {
            rod.shrink(1);
            float volume = 0.9F + level.getRandom().nextFloat() * 0.2F;
            float pitch = 0.9F + level.getRandom().nextFloat() * 0.2F;
            level.playSound(null, villager.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.NEUTRAL, volume, pitch);
        }
        ToolReplacements.afterUse(level, villager, rod);
    }

    private void generateFishingLoot(ServerLevel level, Villager villager) {
        LootTable lootTable = level.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.FISHING);
        LootParams lootParams = new LootParams.Builder(level)
            .withParameter(LootContextParams.ORIGIN, villager.position())
            .withParameter(LootContextParams.TOOL, rod)
            .withLuck(0)
            .create(LootContextParamSets.FISHING);

        List<ItemStack> loot = lootTable.getRandomItems(lootParams);
        for (ItemStack stack : loot) {
            villager.storeWorkOutput(stack);
        }
    }

    private BlockPos findBestStandingSpot(ServerLevel level, Villager villager) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        int searchRadius = (int) CommonConfig.scanRadius;

        for (int xOffset = -searchRadius; xOffset <= searchRadius; xOffset++) {
            for (int zOffset = -searchRadius; zOffset <= searchRadius; zOffset++) {
                for (int yOffset = -2; yOffset <= 2; yOffset++) {
                    BlockPos candidate = fishingSpot.offset(xOffset, yOffset, zOffset);
                    if (!level.getBlockState(candidate.below()).isSolid()) {
                        continue;
                    }
                    if (!level.getBlockState(candidate).isAir()) {
                        continue;
                    }
                    if (!this.workplace.containsPosition(candidate)) {
                        continue;
                    }

                    double distance = candidate.distSqr(fishingSpot);
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = candidate;
                    }
                }
            }
        }

        return best;
    }
}
