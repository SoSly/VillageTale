package org.sosly.villagetale.entity.ai.behavior;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.SleepInBed;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.HomeBeds;

public class SleepInAssignedBed extends SleepInBed {
    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, LivingEntity entity) {
        if (!(entity instanceof Villager villager) || villager.isSleeping()) {
            return false;
        }
        BlockPos bed = villager.getHome();
        if (bed == null) {
            return false;
        }
        if (!HomeBeds.isHead(level.getBlockState(bed))) {
            HomeBeds.resolve(level, villager);
            return false;
        }
        return super.checkExtraStartConditions(level, villager);
    }

    @Override
    protected boolean canStillUse(ServerLevel level, LivingEntity entity, long gameTime) {
        return entity.isSleeping() && super.canStillUse(level, entity, gameTime);
    }
}
