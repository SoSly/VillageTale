package org.sosly.villagetale.entity.ai.behavior;

import com.google.common.collect.ImmutableMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.data.CullingTarget;
import org.sosly.villagetale.data.Production;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.GatheringOrder;
import org.sosly.villagetale.entity.ai.goal.FollowWhenLeashed;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.zone.PenPopulation;
import org.sosly.villagetale.zone.type.Pen;

public class BringAnimalToButchery extends VillagerBehavior {
    private static final int BEHAVIOR_DURATION = 1200;
    private static final float WORK_EXHAUSTION = 0.8f;
    private static final double MAX_LEASH_DISTANCE = 10.0;
    private static final double LEASH_ATTACH_DISTANCE = 3.0;

    private enum Phase {
        APPROACHING,
        LEASHING,
        LEADING,
        RELEASING,
        DELIVERED
    }

    private boolean claimed;
    private Animal targetAnimal;
    private UUID animalId;
    private IVillageZone butchery;
    private Phase currentPhase;
    private BlockPos butcheryCenter;
    private int phaseTicks;
    private boolean hasLeadAttached;
    private Goal followGoal;

    public BringAnimalToButchery() {
        super("bring_animal_to_butchery", ImmutableMap.of(
                MemoryModuleTypes.WORK_ZONE.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleTypes.FOUND_ENTITY.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleTypes.GATHERING_ORDER.get(), MemoryStatus.VALUE_ABSENT,
                MemoryModuleTypes.BUSY.get(), MemoryStatus.VALUE_ABSENT
        ), BEHAVIOR_DURATION);
    }

    @Override
    protected boolean checkExtraStartConditions(@NotNull ServerLevel level, @NotNull Villager villager) {
        if (InventoryHelper.getItem(villager, stack -> stack.is(Items.LEAD)).isEmpty()) {
            return false;
        }

        IVillageZone zone = VillagesHelper.getWorkplaceZone(level, villager);
        if (zone == null) {
            return false;
        }

        CullingTarget target = villager.getBrain().getMemory(MemoryModuleTypes.FOUND_ENTITY.get()).orElse(null);
        if (target == null) {
            return false;
        }

        Animal animal = target.animal();
        if (!animal.isAlive() || animal.isBaby() || animal.getLeashHolder() != null || zone.containsPosition(animal.blockPosition())
                || !zone.getEntityTypeFilter().contains(EntityType.getKey(animal.getType()))) {
            villager.getBrain().eraseMemory(MemoryModuleTypes.FOUND_ENTITY.get());
            return false;
        }

        this.butchery = zone;
        return true;
    }

    @Override
    protected void onStart(@NotNull ServerLevel level, Villager villager, long gameTime) {
        CullingTarget target = villager.getBrain().getMemory(MemoryModuleTypes.FOUND_ENTITY.get()).orElse(null);
        if (target == null) {
            return;
        }

        Animal animal = target.animal();

        if (!GatheringOrder.claimSlaughter(level, villager, butchery, animal, Production.CLAIM_DURATION)) {
            villager.getBrain().eraseMemory(MemoryModuleTypes.FOUND_ENTITY.get());
            return;
        }

        targetAnimal = animal;
        animalId = animal.getUUID();
        claimed = true;
        currentPhase = Phase.APPROACHING;
        phaseTicks = 0;
        hasLeadAttached = false;

        butcheryCenter = butchery.getStartPosition();

        ItemStack lead = InventoryHelper.getItem(villager, stack -> stack.is(Items.LEAD));
        if (lead.isEmpty()) {
            GatheringOrder.cancel(villager);
            butchery.release(animalId);
            claimed = false;
            return;
        }

        villager.getBrain().setMemoryWithExpiry(MemoryModuleTypes.BUSY.get(), true, BEHAVIOR_DURATION);
        villager.equipWorkItem(lead);

        villager.getBrain().setMemory(MemoryModuleType.WALK_TARGET,
                new WalkTarget(targetAnimal.blockPosition(), 0.5f, 0));
    }

    @Override
    protected boolean canStillUse(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        if (!claimed || targetAnimal == null || !targetAnimal.isAlive()) {
            return false;
        }

        if (currentPhase == Phase.DELIVERED) {
            return false;
        }

        if (villager.distanceToSqr(targetAnimal) > 225) {
            return false;
        }

        return phaseTicks < BEHAVIOR_DURATION;
    }

    @Override
    protected void tick(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        if (!claimed || targetAnimal == null) {
            return;
        }

        phaseTicks++;

        switch (currentPhase) {
            case APPROACHING -> tickApproaching(level, villager);
            case LEASHING -> tickLeashing(level, villager);
            case LEADING -> tickLeading(level, villager);
            case RELEASING -> tickReleasing(level, villager);
            default -> { }
        }
    }

    private void tickApproaching(ServerLevel level, Villager villager) {
        if (villager.distanceToSqr(targetAnimal) > LEASH_ATTACH_DISTANCE * LEASH_ATTACH_DISTANCE) {
            villager.getBrain().setMemory(MemoryModuleType.WALK_TARGET,
                    new WalkTarget(targetAnimal.blockPosition(), 0.5f, 2));
            return;
        }

        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        currentPhase = Phase.LEASHING;
        phaseTicks = 0;
    }

    private boolean canStillCull(ServerLevel level, Villager villager) {
        CullingTarget target = villager.getBrain().getMemory(MemoryModuleTypes.FOUND_ENTITY.get()).orElse(null);
        if (target == null || target.animal() != targetAnimal || villager.getVillage().isEmpty()) {
            return false;
        }
        IVillageZone pen = VillagesHelper.getZoneById(level, villager.getVillage().get(), target.penId());
        if (pen == null || !Pen.ID.equals(pen.getType().getID()) || !pen.containsPosition(targetAnimal.blockPosition())) {
            return false;
        }
        PenPopulation population = new PenPopulation(level, pen);
        if (!population.animals().contains(targetAnimal) || pen.getActiveEntityClaims(level.getGameTime()).containsKey(animalId)) {
            return false;
        }
        return population.canCull(targetAnimal) || (villager.getBrain().hasMemoryValue(MemoryModuleTypes.GATHERING_ORDER.get())
                && population.canRemove(targetAnimal));
    }

    private void tickLeashing(ServerLevel level, Villager villager) {
        villager.getLookControl().setLookAt(targetAnimal);

        if (phaseTicks == 10) {
            if (!canStillCull(level, villager)) {
                villager.getBrain().eraseMemory(MemoryModuleTypes.FOUND_ENTITY.get());
                phaseTicks = BEHAVIOR_DURATION;
                return;
            }
            villager.swing(InteractionHand.MAIN_HAND);

            ItemStack lead = findLead(villager);
            if (!villager.equipWorkItem(lead)) {
                phaseTicks = BEHAVIOR_DURATION;
                return;
            }

            targetAnimal.setLeashedTo(villager, true);
            hasLeadAttached = true;
            lead.shrink(1);

            villager.getBrain().eraseMemory(MemoryModuleTypes.ALREADY_SCANNED_PENS.get());
            villager.getBrain().eraseMemory(MemoryModuleTypes.FOUND_ENTITY.get());

            followGoal = new FollowWhenLeashed(targetAnimal, 1.0);
            targetAnimal.goalSelector.addGoal(1, followGoal);

            level.playSound(null, targetAnimal.blockPosition(),
                    SoundEvents.LEASH_KNOT_PLACE, SoundSource.NEUTRAL, 0.5F, 1.0F);

            currentPhase = Phase.LEADING;
            phaseTicks = 0;
        }
    }

    private ItemStack findLead(Villager villager) {
        ItemStack held = villager.getMainHandItem();
        return held.is(Items.LEAD) ? held : InventoryHelper.getItem(villager, stack -> stack.is(Items.LEAD));
    }

    private void tickLeading(ServerLevel level, Villager villager) {
        if (!hasLeadAttached || targetAnimal.getLeashHolder() != villager) {
            if (villager.distanceToSqr(targetAnimal) <= LEASH_ATTACH_DISTANCE * LEASH_ATTACH_DISTANCE) {
                ItemStack lead = findLead(villager);
                if (villager.equipWorkItem(lead)) {
                    targetAnimal.setLeashedTo(villager, true);
                    hasLeadAttached = true;
                    lead.shrink(1);

                    if (followGoal == null) {
                        followGoal = new FollowWhenLeashed(targetAnimal, 1.0);
                        targetAnimal.goalSelector.addGoal(1, followGoal);
                    }
                }
            } else {
                currentPhase = Phase.APPROACHING;
                phaseTicks = 0;
                return;
            }
        }

        if (villager.distanceToSqr(targetAnimal) > MAX_LEASH_DISTANCE * MAX_LEASH_DISTANCE) {
            villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            return;
        }

        if (butchery.containsPosition(targetAnimal.blockPosition())) {
            currentPhase = Phase.RELEASING;
            phaseTicks = 0;
            villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            return;
        }

        if (!villager.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET) || phaseTicks % 40 == 0) {
            BlockPos targetPos = findBestPathToButchery(villager.blockPosition(), butcheryCenter);
            villager.getBrain().setMemory(MemoryModuleType.WALK_TARGET,
                    new WalkTarget(targetPos, 0.5f, 1));
        }
    }

    private void tickReleasing(ServerLevel level, Villager villager) {
        if (phaseTicks == 10) {
            if (hasLeadAttached && targetAnimal.getLeashHolder() == villager) {
                targetAnimal.setLeashedTo(null, true);

                if (followGoal != null) {
                    targetAnimal.goalSelector.removeGoal(followGoal);
                    followGoal = null;
                }

                ItemStack leadDrop = new ItemStack(Items.LEAD);
                villager.storeWorkOutput(leadDrop);

                level.playSound(null, targetAnimal.blockPosition(),
                        SoundEvents.LEASH_KNOT_BREAK, SoundSource.NEUTRAL, 0.5F, 1.0F);
            }

            applyWorkExhaustion(villager, WORK_EXHAUSTION);

            if (villager.getBrain().hasMemoryValue(MemoryModuleTypes.GATES_TO_CLOSE.get())) {
                villager.getBrain().eraseMemory(MemoryModuleTypes.BUSY.get());
            }

            currentPhase = Phase.DELIVERED;
        }
    }

    private BlockPos findBestPathToButchery(BlockPos from, BlockPos butcheryCenter) {
        double distance = from.distSqr(butcheryCenter);
        if (distance < 16) {
            return butcheryCenter;
        }

        double ratio = Math.sqrt(16 / distance);
        int targetX = from.getX() + (int) ((butcheryCenter.getX() - from.getX()) * ratio);
        int targetZ = from.getZ() + (int) ((butcheryCenter.getZ() - from.getZ()) * ratio);

        return new BlockPos(targetX, from.getY(), targetZ);
    }

    @Override
    protected void onStop(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        if (hasLeadAttached && targetAnimal != null && targetAnimal.getLeashHolder() == villager) {
            targetAnimal.setLeashedTo(null, true);

            if (followGoal != null) {
                targetAnimal.goalSelector.removeGoal(followGoal);
            }

            ItemStack leadDrop = new ItemStack(Items.LEAD);
            villager.storeWorkOutput(leadDrop);
        }

        if (claimed && currentPhase == Phase.DELIVERED && targetAnimal.isAlive() && butchery.containsPosition(targetAnimal.blockPosition())
                && villager.getBrain().hasMemoryValue(MemoryModuleTypes.GATHERING_ORDER.get())) {
            GatheringOrder.deliver(villager, butchery, targetAnimal, gameTime);
        } else if (claimed) {
            GatheringOrder.cancel(villager);
            butchery.release(animalId);
        }

        claimed = false;
        targetAnimal = null;
        animalId = null;
        currentPhase = null;
        phaseTicks = 0;
        hasLeadAttached = false;
        followGoal = null;
        butcheryCenter = null;

        villager.getBrain().eraseMemory(MemoryModuleTypes.BUSY.get());
        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
    }
}
