package org.sosly.villagetale.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodConstants;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.GameRules;
import org.sosly.villagetale.config.CommonConfig;

public class LivingEntityFoodData extends FoodData {
    private static final String FOOD_TICK_TIMER = "foodTickTimer";

    private final VillagerStats stats;
    private int tickTimer;

    public LivingEntityFoodData(VillagerStats stats) {
        this.stats = stats;
    }

    @Override
    public void addExhaustion(float exhaustion) {
        this.addUnscaledExhaustion((float) (exhaustion * CommonConfig.exhaustionMultiplierFor(this.stats.getEndurance())));
    }

    public void addUnscaledExhaustion(float exhaustion) {
        super.addExhaustion(exhaustion);
    }

    public void tick(LivingEntity entity) {
        this.drainExhaustion();
        if (this.getFoodLevel() <= FoodConstants.STARVE_LEVEL) {
            this.tickStarvation(entity);
            return;
        }
        if (!this.canRegenerate(entity)) {
            this.tickTimer = 0;
            return;
        }

        this.tickRegeneration(entity);
    }

    private void drainExhaustion() {
        if (this.getExhaustionLevel() <= FoodConstants.EXHAUSTION_DROP) {
            return;
        }

        this.setExhaustion(this.getExhaustionLevel() - FoodConstants.EXHAUSTION_DROP);
        if (this.getSaturationLevel() > 0.0F) {
            this.setSaturation(Math.max(this.getSaturationLevel() - 1.0F, 0.0F));
            return;
        }

        this.setFoodLevel(Math.max(this.getFoodLevel() - 1, 0));
    }

    private boolean canRegenerate(LivingEntity entity) {
        return this.getFoodLevel() >= FoodConstants.HEAL_LEVEL
            && entity.getHealth() > 0.0F && entity.getHealth() < entity.getMaxHealth()
            && entity.level().getGameRules().getBoolean(GameRules.RULE_NATURAL_REGENERATION);
    }

    private void tickRegeneration(LivingEntity entity) {
        boolean saturated = this.getFoodLevel() >= FoodConstants.MAX_FOOD && this.getSaturationLevel() > 0.0F;
        int interval = saturated ? FoodConstants.HEALTH_TICK_COUNT_SATURATED : FoodConstants.HEALTH_TICK_COUNT;
        if (++this.tickTimer < interval) {
            return;
        }

        float cost = saturated ? Math.min(this.getSaturationLevel(), FoodConstants.EXHAUSTION_HEAL) : FoodConstants.EXHAUSTION_HEAL;
        entity.heal(cost / FoodConstants.EXHAUSTION_HEAL);
        this.addUnscaledExhaustion(cost);
        this.tickTimer = 0;
    }

    private void tickStarvation(LivingEntity entity) {
        if (++this.tickTimer < FoodConstants.HEALTH_TICK_COUNT) {
            return;
        }
        this.tickTimer = 0;

        Difficulty difficulty = entity.level().getDifficulty();
        if (entity.getHealth() > 10.0F || difficulty == Difficulty.HARD
                || (difficulty == Difficulty.NORMAL && entity.getHealth() > 1.0F)) {
            entity.hurt(entity.damageSources().starve(), 1.0F);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt(FOOD_TICK_TIMER, this.tickTimer);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.tickTimer = tag.getInt(FOOD_TICK_TIMER);
    }
}
