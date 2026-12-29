package org.sosly.villagetale.entity;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Dynamic;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.memory.ExpirableValue;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.sensing.Sensor;
import net.minecraft.world.entity.ai.sensing.SensorType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.IProfession;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.api.capability.IVillagesCapability;
import org.sosly.villagetale.capability.Capabilities;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.data.LivingEntityFoodData;
import org.sosly.villagetale.data.RecipeKnowledge;
import org.sosly.villagetale.data.Resident;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.data.VillagerActivityTotals;
import org.sosly.villagetale.data.VillagerEventLog;
import org.sosly.villagetale.data.VillagerStatProgression;
import org.sosly.villagetale.data.VillagerStatProgression.Gain;
import org.sosly.villagetale.data.VillagerStats;
import org.sosly.villagetale.entity.ai.CraftingOrder;
import org.sosly.villagetale.entity.ai.GatheringOrder;
import org.sosly.villagetale.entity.ai.SensorTypes;
import org.sosly.villagetale.entity.ai.behavior.TakeBreak;
import org.sosly.villagetale.entity.ai.goals.VillagerGoalPackages;
import org.sosly.villagetale.entity.ai.navigation.VillagerGroundPathNavigation;
import org.sosly.villagetale.entity.ai.navigation.VillagerMoveControl;
import org.sosly.villagetale.event.VillagerInteractionHandler;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.network.packets.clientbound.VillagerEquipmentSync;
import org.sosly.villagetale.network.packets.clientbound.VillagerProfessionSync;
import org.sosly.villagetale.network.packets.clientbound.VillagerRecipesSync;
import org.sosly.villagetale.profession.ProfessionRegistry;
import org.sosly.villagetale.profession.professions.Commoner;
import org.sosly.villagetale.profession.professions.Miner;

public class Villager extends PathfinderMob {
    private static final double BASE_MAX_HEALTH = 20.0D;
    private static final float HEALTH_PER_ENDURANCE = 1.0F;

    private static final EntityDataAccessor<Byte> DATA_VILLAGER_ARM_POSE = SynchedEntityData.defineId(Villager.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Optional<BlockPos>> DATA_FISHING_POS = SynchedEntityData.defineId(Villager.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);

    private final LivingEntityFoodData foodData;
    private final VillagerInventory inventory;
    private final List<ItemStack> pendingInventoryDrops = new ArrayList<>();
    private final RecipeKnowledge recipeKnowledge;
    private long lastRecipeCapacity;
    private boolean restoreAssignments;
    @Nullable
    private ResourceLocation learnedAs;
    private final VillagerStats stats;
    private final VillagerStatProgression statProgression = new VillagerStatProgression();
    private final VillagerEventLog eventLog = new VillagerEventLog();
    private ImmutableList<MemoryModuleType<?>> memoryTypes;

    private ImmutableList<SensorType<? extends Sensor<? super Villager>>> sensorTypes;
    private VillagerArmPose armPose = VillagerArmPose.NEUTRAL;

    public enum VillagerArmPose {
        CROSSED,
        ATTACKING,
        SPELLCASTING,
        BOW_AND_ARROW,
        CROSSBOW_HOLD,
        CROSSBOW_CHARGE,
        CELEBRATING,
        NEUTRAL;
    }

    public Villager(EntityType<? extends Villager> entityType, Level level) {
        super(entityType, level);
        this.moveControl = new VillagerMoveControl(this);
        this.stats = new VillagerStats();
        this.foodData = new LivingEntityFoodData(this.stats);
        this.recipeKnowledge = new RecipeKnowledge(this.stats);
        this.lastRecipeCapacity = this.recipeKnowledge.getRecipeCapacity();
        this.updateMaxHealth();
        this.setHealth(this.getMaxHealth());
        this.inventory = new VillagerInventory(this::getMainHandItem, stack -> this.setItemSlot(EquipmentSlot.MAINHAND, stack));
        this.inventory.resize(this.stats.getPhysique(), CommonConfig.inventoryScale, this.pendingInventoryDrops::add);
        this.setGuaranteedDrop(EquipmentSlot.MAINHAND);
        ((GroundPathNavigation) this.getNavigation()).setCanOpenDoors(true);
        this.getNavigation().setCanFloat(true);
        this.setCanPickUpLoot(true);
        this.setPathfindingMalus(BlockPathTypes.DANGER_FIRE, 16.0F);
        this.setPathfindingMalus(BlockPathTypes.DAMAGE_FIRE, -1.0F);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new VillagerGroundPathNavigation(this, level);
    }

    @Override
    public boolean isDescending() {
        return super.isDescending() || navigation instanceof VillagerGroundPathNavigation ground && ground.isDescendingScaffolding();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_VILLAGER_ARM_POSE, (byte) VillagerArmPose.NEUTRAL.ordinal());
        this.entityData.define(DATA_FISHING_POS, Optional.empty());
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
            .add(Attributes.MOVEMENT_SPEED, 0.5D)
            .add(Attributes.FOLLOW_RANGE, 48.0D)
            .add(Attributes.MAX_HEALTH, BASE_MAX_HEALTH);
    }

    private void updateMaxHealth() {
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(BASE_MAX_HEALTH + this.stats.getEndurance() * HEALTH_PER_ENDURANCE);
    }

    @Override
    protected Brain.@NotNull Provider<Villager> brainProvider() {
        if (this.memoryTypes == null) {
            this.memoryTypes = DefaultVillagerBrain.getMemoryModules();
        }
        if (this.sensorTypes == null) {
            this.sensorTypes = DefaultVillagerBrain.getSensors();
        }
        return Brain.provider(this.memoryTypes, this.sensorTypes);
    }

    @Override
    protected @NotNull Brain<?> makeBrain(@NotNull Dynamic<?> dynamic) {
        Brain<Villager> brain = this.brainProvider().makeBrain(dynamic);
        return brain;
    }

    @SuppressWarnings("unchecked")
    public @NotNull Brain<Villager> getBrain() {
        return (Brain<Villager>) super.getBrain();
    }

    public void rebuildBrainWithProfession() {
        Map<MemoryModuleType<?>, Optional<? extends ExpirableValue<?>>> savedMemories =
                new HashMap<>(this.brain.getMemories());

        this.memoryTypes = ImmutableList.<MemoryModuleType<?>>builder()
            .addAll(DefaultVillagerBrain.getMemoryModules())
            .addAll(this.getProfession().getMemoryModules())
            .build();
        this.sensorTypes = ImmutableList.<SensorType<? extends Sensor<? super Villager>>>builder()
            .addAll(DefaultVillagerBrain.getSensors())
            .addAll(this.getProfession().getSensors())
            .build();

        NbtOps nbtops = NbtOps.INSTANCE;
        this.brain = this.makeBrain(new Dynamic<>(nbtops, nbtops.createMap(ImmutableMap.of(nbtops.createString("memories"), nbtops.emptyMap()))));

        for (Map.Entry<MemoryModuleType<?>, Optional<? extends ExpirableValue<?>>> entry : savedMemories.entrySet()) {
            if (entry.getValue().isPresent() && this.brain.getMemories().containsKey(entry.getKey())) {
                this.brain.getMemories().put(entry.getKey(), entry.getValue());
            }
        }
    }

    public void refreshBrain(ServerLevel serverLevel) {
        this.getBrain().stopAll(serverLevel, this);
        GatheringOrder.cancel(this);
        this.rebuildBrainWithProfession();
        this.registerBrainGoals(this.getBrain());
    }

    private void registerBrainGoals(Brain<Villager> brain) {
        brain.setSchedule(this.getProfession().getSchedule());

        brain.addActivity(Activity.CORE, VillagerGoalPackages.getCorePackage());
        brain.addActivity(Activities.MORNING_IDLE.get(), VillagerGoalPackages.getMorningIdlePackage(0.3F));
        brain.addActivity(Activities.EVENING_IDLE.get(), VillagerGoalPackages.getEveningIdlePackage(0.3F));
        brain.addActivity(Activity.REST, VillagerGoalPackages.getRestPackage(0.6F));
        brain.addActivity(Activity.PANIC, VillagerGoalPackages.getPanicPackage(0.6F));

        brain.addActivity(Activity.WORK, getCombinedWorkPackage());

        brain.setCoreActivities(ImmutableSet.of(Activity.CORE));
        brain.setDefaultActivity(Activities.MORNING_IDLE.get());
        brain.setActiveActivityIfPossible(Activities.MORNING_IDLE.get());
        brain.updateActivityFromSchedule(this.level().getDayTime(), this.level().getGameTime());
    }

    private ImmutableList<Pair<Integer, ? extends BehaviorControl<? super Villager>>> getCombinedWorkPackage() {
        ImmutableList.Builder<Pair<Integer, ? extends BehaviorControl<? super Villager>>> builder = ImmutableList.builder();
        builder.add(Pair.of(1, new TakeBreak(0.3F)));
        if (!(this.getProfession() instanceof Miner)) {
            builder.addAll(VillagerGoalPackages.getWorkPackage(0.3F));
        }
        builder.addAll(this.getProfession().getWorkPackage(0.3F));
        return builder.build();
    }

    @Override
    public void tick() {
        if (restoreAssignments && level() instanceof ServerLevel server) {
            getVillage().map(id -> VillagesHelper.getVillageCapability(server, id))
                    .map(village -> village.getResidents().get(getUUID()))
                    .ifPresentOrElse(resident -> applyAssignments(server, resident), this::clearVillage);
        }
        if (!this.level().isClientSide()) {
            this.refreshRecipeCapacity();
            this.resizeInventory();
            this.dropPendingInventoryItems();
        }
        super.tick();
    }

    private void refreshRecipeCapacity() {
        long capacity = this.recipeKnowledge.getRecipeCapacity();
        if (capacity == this.lastRecipeCapacity) {
            return;
        }

        this.lastRecipeCapacity = capacity;
        this.recipeKnowledge.pruneToCapacity(this.random);
        VillagerRecipesSync.sendToNearbyPlayers(this);
    }

    private void resizeInventory() {
        this.inventory.resize(this.stats.getPhysique(), CommonConfig.inventoryScale, this.pendingInventoryDrops::add);
    }

    private void dropPendingInventoryItems() {
        this.pendingInventoryDrops.forEach(this::spawnAtLocation);
        this.pendingInventoryDrops.clear();
    }

    @Override
    protected void customServerAiStep() {
        this.level().getProfiler().push("villageTaleVillagerBrain");
        if (!this.getBrain().isActive(Activity.CORE)) {
            this.registerBrainGoals(this.getBrain());
        }
        this.getBrain().tick((ServerLevel) this.level(), this);
        TakeBreak.updateSession(this.getBrain(), this.level().getGameTime());
        GatheringOrder.checkDelivery(this, this.level().getGameTime());
        CraftingOrder order = CraftingOrder.current(this);
        if (order != null && !order.authorized(this, level().getGameTime())) {
            CraftingOrder.cancel(this);
        }
        this.level().getProfiler().pop();
        this.foodData.tick(this);
        super.customServerAiStep();
    }

    public VillagerArmPose getArmPose() {
        if (this.level().isClientSide()) {
            return VillagerArmPose.values()[this.entityData.get(DATA_VILLAGER_ARM_POSE)];
        }
        return this.armPose;
    }

    public void setArmPose(VillagerArmPose pose) {
        this.armPose = pose;
        if (!this.level().isClientSide()) {
            this.entityData.set(DATA_VILLAGER_ARM_POSE, (byte) pose.ordinal());
        }
    }

    public Optional<BlockPos> getFishingPos() {
        return this.entityData.get(DATA_FISHING_POS);
    }

    public void setFishingPos(@Nullable BlockPos pos) {
        this.entityData.set(DATA_FISHING_POS, Optional.ofNullable(pos));
    }

    public RecipeKnowledge getRecipeKnowledge() {
        return this.recipeKnowledge;
    }

    public VillagerEventLog getEventLog() {
        return eventLog;
    }

    public VillagerActivityTotals getActivityTotals() {
        return statProgression.getActivityTotals();
    }

    public VillagerStats getStats() {
        return this.stats;
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        this.foodData.addAdditionalSaveData(tag);
        ListTag generalSlots = this.inventory.saveGeneralSlots();
        if (!generalSlots.isEmpty()) {
            tag.put("Inventory", generalSlots);
        }
        if (!this.pendingInventoryDrops.isEmpty()) {
            ListTag overflow = new ListTag();
            for (ItemStack stack : this.pendingInventoryDrops) {
                overflow.add(stack.save(new CompoundTag()));
            }
            tag.put("InventoryOverflow", overflow);
        }

        CompoundTag recipes = recipeKnowledge.serializeNBT();
        if (getVillage().isPresent()) {
            CompoundTag memories = tag.getCompound("Brain").getCompound("memories");
            memories.remove(MemoryModuleTypes.PROFESSION.getId().toString());
            memories.remove("minecraft:home");
            if (!recipes.getList("recipes", Tag.TAG_STRING).isEmpty()) {
                ResourceLocation job = learnedAs == null ? getProfession().getID() : learnedAs;
                recipes.putString("LearnedAs", job.toString());
            }
        }
        tag.put("RecipeKnowledge", recipes);
        tag.put("Stats", this.stats.serializeNBT());
        tag.put("StatProgression", this.statProgression.serializeNBT());
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.foodData.readAdditionalSaveData(tag);
        restoreAssignments = getVillage().isPresent();
        if (tag.contains("RecipeKnowledge")) {
            CompoundTag recipes = tag.getCompound("RecipeKnowledge");
            learnedAs = recipes.contains("LearnedAs") ? ResourceLocation.tryParse(recipes.getString("LearnedAs")) : null;
            this.recipeKnowledge.deserializeInto(recipes);
        } else if (tag.contains("forge:recipe_knowledge")) {
            this.recipeKnowledge.deserializeInto(tag.getCompound("forge:recipe_knowledge"));
        }

        this.stats.deserializeNBT(tag.getCompound("Stats"), this.random);
        this.updateMaxHealth();
        this.statProgression.deserializeNBT(tag.getCompound("StatProgression"));
        this.loadInventory(tag);

        if (this.level() instanceof ServerLevel serverLevel) {
            this.lastRecipeCapacity = this.recipeKnowledge.getRecipeCapacity();
            this.recipeKnowledge.pruneToCapacity(this.random);
            if (restoreAssignments) {
                return;
            }
            this.refreshBrain(serverLevel);
            VillagerProfessionSync.sendToNearbyPlayers(this);
        }
    }

    private void loadInventory(CompoundTag tag) {
        this.pendingInventoryDrops.clear();
        this.inventory.loadGeneralSlots(tag.getList("Inventory", Tag.TAG_COMPOUND),
            this.stats.getPhysique(), CommonConfig.inventoryScale, this.pendingInventoryDrops::add);
        ListTag overflow = tag.getList("InventoryOverflow", Tag.TAG_COMPOUND);
        for (int i = 0; i < overflow.size(); i++) {
            ItemStack stack = ItemStack.of(overflow.getCompound(i));
            if (!stack.isEmpty()) {
                this.pendingInventoryDrops.add(stack);
            }
        }
    }

    @Override
    public void setLastHurtByMob(@Nullable LivingEntity livingEntity) {
        if (livingEntity != null && this.level() instanceof ServerLevel) {
            VillageTale.LOGGER.info("Villager {} was hurt by {}", this, livingEntity);
        }
        super.setLastHurtByMob(livingEntity);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void onRemovedFromWorld() {
        CraftingOrder.cancel(this);
        GatheringOrder.cancel(this);
        super.onRemovedFromWorld();
    }

    @Override
    public void remove(@NotNull RemovalReason reason) {
        if (reason.shouldDestroy()) {
            clearVillage();
        }
        super.remove(reason);
    }

    @Override
    @Nullable
    protected SoundEvent getAmbientSound() {
        return isSleeping() ? null : SoundEvents.VILLAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(@NotNull DamageSource damageSource) {
        return SoundEvents.VILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.VILLAGER_DEATH;
    }

    @Override
    public void startSleeping(@NotNull BlockPos pos) {
        VillageTale.LOGGER.info("Villager {} attempting to sleep at {}", this.getDisplayName().getString(), pos);
        boolean wasSleeping = this.isSleeping();
        super.startSleeping(pos);
        this.brain.setMemoryWithExpiry(MemoryModuleType.LAST_SLEPT, this.level().getGameTime(), 24000L);
        this.brain.eraseMemory(MemoryModuleType.WALK_TARGET);
        this.brain.eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
        if (!wasSleeping && this.isSleeping() && this.level() instanceof ServerLevel serverLevel) {
            this.statProgression.evaluate(serverLevel.getDayTime(), this.stats, this.random)
                    .ifPresent(gain -> this.applyStatGain(serverLevel, gain));
            this.resizeInventory();
        }
    }

    private void applyStatGain(ServerLevel level, Gain gain) {
        if (gain == Gain.ENDURANCE) {
            this.updateMaxHealth();
            this.setHealth(this.getHealth() + HEALTH_PER_ENDURANCE);
        }
        VillagerStatGainFeedback.show(level, this, gain);
    }

    @Override
    protected float getStandingEyeHeight(@NotNull Pose pose, @NotNull EntityDimensions dimensions) {
        return pose == Pose.SLEEPING ? 0.2F : super.getStandingEyeHeight(pose, dimensions);
    }

    public void rememberBed(@Nullable BlockPos bed) {
        if (isSleeping() && !Objects.equals(getSleepingPos().orElse(null), bed)) {
            stopSleeping();
        }
        BlockPos previous = getHome();
        if (previous != null && !previous.equals(bed) && brain.getMemory(MemoryModuleType.WALK_TARGET)
                .filter(walk -> previous.equals(walk.getTarget().currentBlockPosition())).isPresent()) {
            brain.eraseMemory(MemoryModuleType.WALK_TARGET);
            getNavigation().stop();
        }
        brain.setMemory(MemoryModuleType.HOME, Optional.ofNullable(bed).map(pos -> GlobalPos.of(level().dimension(), pos)));
    }

    public BlockPos getHome() {
        return this.brain.getMemory(MemoryModuleType.HOME)
            .map(GlobalPos::pos)
            .orElse(null);
    }

    public IProfession getProfession() {
        ResourceLocation professionId = this.brain.getMemory(MemoryModuleTypes.PROFESSION.get()).orElse(Commoner.ID);
        return ProfessionRegistry.INSTANCE.getProfession(professionId).orElse(new Commoner());
    }

    public void setProfession(ResourceLocation professionId) {
        if (getVillage().isEmpty()) {
            changeProfession(professionId);
        } else if (ProfessionRegistry.INSTANCE.getProfession(professionId).isPresent()) {
            updateResident(resident -> resident.withProfession(professionId));
        }
    }

    private void changeProfession(ResourceLocation professionId) {
        IProfession profession = ProfessionRegistry.INSTANCE.getProfession(professionId).orElse(null);
        if (profession == null) {
            return;
        }

        boolean professionChanged = !professionId.equals(getProfession().getID());
        if (professionChanged) {
            this.recipeKnowledge.forgetAll();
        }

        this.brain.eraseMemory(MemoryModuleTypes.WORK_ZONE.get());
        this.brain.eraseMemory(MemoryModuleTypes.WORK_POS.get());
        this.brain.eraseMemory(MemoryModuleTypes.CURRENT_STRUCTURE.get());
        this.brain.eraseMemory(MemoryModuleTypes.WHICH_BLOCK_TO_BUILD.get());
        CraftingOrder.cancel(this);
        this.brain.eraseMemory(MemoryModuleTypes.NEAREST_WORKSTATION.get());
        this.brain.eraseMemory(MemoryModuleTypes.WANTED_ITEM.get());
        this.brain.eraseMemory(MemoryModuleTypes.FOUND_ITEM.get());
        this.brain.eraseMemory(MemoryModuleTypes.NEAREST_EMPTY_FARMLAND.get());
        this.brain.eraseMemory(MemoryModuleTypes.NEAREST_HARVESTABLE_CROP.get());
        this.brain.eraseMemory(MemoryModuleTypes.NEAREST_TILLABLE_SOIL.get());
        this.brain.eraseMemory(MemoryModuleTypes.BUSY.get());

        this.brain.setMemory(MemoryModuleTypes.PROFESSION.get(), professionId);

        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        this.refreshBrain(serverLevel);
        VillagerProfessionSync.sendToNearbyPlayers(this);
        if (professionChanged) {
            VillagerRecipesSync.sendToNearbyPlayers(this);
        }
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        if (isAddedToWorld() && !restoreAssignments) {
            updateResident(resident -> resident.withName(getName().getString()));
        }
    }

    private void updateResident(UnaryOperator<Resident> edit) {
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        IVillageCapability village = getVillage().map(id -> VillagesHelper.getVillageCapability(server, id)).orElse(null);
        Resident stored = village == null ? null : village.getResidents().get(getUUID());
        if (stored == null) {
            return;
        }
        village.putResident(edit.apply(stored));
    }

    private Resident resident() {
        return new Resident(getUUID(), getName().getString(), getProfession().getID(),
                brain.getMemory(MemoryModuleTypes.HOME_ZONE.get()).orElse(null),
                brain.getMemory(MemoryModuleTypes.WORK_ZONE.get()).orElse(null));
    }

    private void restoreResident(ServerLevel server, Resident resident) {
        restoreAssignments = false;
        if (learnedAs != null && !learnedAs.equals(resident.profession())) {
            recipeKnowledge.forgetAll();
            VillagerRecipesSync.sendToNearbyPlayers(this);
        }
        learnedAs = null;
        brain.setMemory(MemoryModuleTypes.PROFESSION.get(), resident.profession());
        brain.setMemory(MemoryModuleTypes.HOME_ZONE.get(), Optional.ofNullable(resident.home()));
        brain.setMemory(MemoryModuleTypes.WORK_ZONE.get(), Optional.ofNullable(resident.workplace()));
        rememberBed(resident.bed());
        refreshBrain(server);
        VillagerProfessionSync.sendToNearbyPlayers(this);
    }

    public void applyAssignments(ServerLevel server, Resident resident) {
        if (restoreAssignments) {
            restoreResident(server, resident);
            return;
        }
        Resident current = resident().withBed(resident.bed());
        boolean changedProfession = !current.profession().equals(resident.profession());
        if (changedProfession) {
            changeProfession(resident.profession());
        }
        if (!Objects.equals(current.home(), resident.home())) {
            brain.eraseMemory(MemoryModuleType.LAST_SLEPT);
            brain.setMemory(MemoryModuleTypes.HOME_ZONE.get(), Optional.ofNullable(resident.home()));
        }
        if (changedProfession || !Objects.equals(current.workplace(), resident.workplace())) {
            brain.eraseMemory(MemoryModuleTypes.WORK_POS.get());
            CraftingOrder.cancel(this);
            brain.eraseMemory(MemoryModuleTypes.NEAREST_WORKSTATION.get());
            brain.eraseMemory(MemoryModuleTypes.NEAREST_EMPTY_FARMLAND.get());
            brain.eraseMemory(MemoryModuleTypes.NEAREST_HARVESTABLE_CROP.get());
            brain.eraseMemory(MemoryModuleTypes.NEAREST_TILLABLE_SOIL.get());
            brain.eraseMemory(MemoryModuleTypes.FOUND_ITEM.get());
            brain.eraseMemory(MemoryModuleTypes.ALREADY_SCANNED_STORAGES.get());
            brain.eraseMemory(MemoryModuleTypes.DEPOSIT_ATTEMPTS.get());
            brain.setMemory(MemoryModuleTypes.WORK_ZONE.get(), Optional.ofNullable(resident.workplace()));
        }
        rememberBed(resident.bed());
        if (!current.equals(resident)) {
            refreshBrain(server);
        }
    }

    public Optional<UUID> getVillage() {
        return this.brain.getMemory(MemoryModuleTypes.VILLAGE.get());
    }

    public void setVillage(UUID villageId) {
        if (villageId == null) {
            clearVillage();
            return;
        }

        Optional<UUID> currentVillageId = getVillage();
        if (currentVillageId.isPresent() && currentVillageId.get().equals(villageId)) {
            return;
        }

        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        IVillagesCapability villages = serverLevel.getCapability(Capabilities.VILLAGES_CAPABILITY).orElse(null);
        if (villages == null) {
            return;
        }

        if (currentVillageId.isPresent()) {
            VillageInfo oldVillage = villages.getVillageById(currentVillageId.get());
            if (oldVillage == null) {
                return;
            }

            ChunkPos oldVillageChunk = oldVillage.getVillageStartingChunk();
            LevelChunk oldChunk = serverLevel.getChunk(oldVillageChunk.x, oldVillageChunk.z);
            IVillageCapability oldVillageCapability = oldChunk.getCapability(Capabilities.VILLAGE_CAPABILITY).orElse(null);
            if (oldVillageCapability == null) {
                return;
            }

            oldVillageCapability.removeVillagerByUUID(this.getUUID());
        }

        VillageInfo newVillage = villages.getVillageById(villageId);
        if (newVillage == null) {
            return;
        }

        ChunkPos newVillageChunk = newVillage.getVillageStartingChunk();
        LevelChunk newChunk = serverLevel.getChunk(newVillageChunk.x, newVillageChunk.z);
        IVillageCapability newVillageCapability = newChunk.getCapability(Capabilities.VILLAGE_CAPABILITY).orElse(null);
        if (newVillageCapability == null) {
            return;
        }

        CraftingOrder.cancel(this);
        GatheringOrder.cancel(this);
        this.brain.eraseMemory(MemoryModuleTypes.HOME_ZONE.get());
        this.brain.eraseMemory(MemoryModuleTypes.WORK_ZONE.get());
        this.brain.eraseMemory(MemoryModuleTypes.WORK_POS.get());

        rememberBed(null);
        this.brain.setMemory(MemoryModuleTypes.VILLAGE.get(), villageId);
        newVillageCapability.putResident(resident());
        VillageTale.LOGGER.info("Villager {} assigned to village {}", this.getUUID(), villageId);
    }

    public void clearVillage() {
        Optional<UUID> currentVillageId = getVillage();
        if (currentVillageId.isEmpty()) {
            return;
        }

        restoreAssignments = false;
        learnedAs = null;
        CraftingOrder.cancel(this);
        GatheringOrder.cancel(this);
        rememberBed(null);
        this.brain.eraseMemory(MemoryModuleTypes.VILLAGE.get());
        this.brain.eraseMemory(MemoryModuleTypes.HOME_ZONE.get());
        this.brain.eraseMemory(MemoryModuleTypes.WORK_ZONE.get());
        this.brain.eraseMemory(MemoryModuleTypes.WORK_POS.get());

        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        IVillagesCapability villages = serverLevel.getCapability(Capabilities.VILLAGES_CAPABILITY).orElse(null);
        if (villages == null) {
            return;
        }

        VillageInfo village = villages.getVillageById(currentVillageId.get());
        if (village == null) {
            this.brain.eraseMemory(MemoryModuleTypes.VILLAGE.get());
            return;
        }

        ChunkPos villageChunk = village.getVillageStartingChunk();
        LevelChunk chunk = serverLevel.getChunk(villageChunk.x, villageChunk.z);
        IVillageCapability villageCapability = chunk.getCapability(Capabilities.VILLAGE_CAPABILITY).orElse(null);
        if (villageCapability != null) {
            villageCapability.removeVillagerByUUID(this.getUUID());
        }

        this.brain.eraseMemory(MemoryModuleTypes.VILLAGE.get());
        VillageTale.LOGGER.info("Villager {} village assignment cleared", this.getUUID());
    }

    public Optional<UUID> getFollowingPlayer() {
        return this.brain.getMemory(MemoryModuleTypes.FOLLOWING_PLAYER.get());
    }

    public void setFollowingPlayer(@Nullable UUID playerId) {
        if (playerId == null) {
            this.brain.eraseMemory(MemoryModuleTypes.FOLLOWING_PLAYER.get());
            return;
        }

        this.brain.setMemory(MemoryModuleTypes.FOLLOWING_PLAYER.get(), playerId);
    }

    public LivingEntityFoodData getFoodData() {
        return this.foodData;
    }

    @Override
    public @NotNull ItemStack eat(@NotNull Level level, @NotNull ItemStack stack) {
        FoodProperties food = stack.getFoodProperties(this);
        if (!level.isClientSide() && food != null) {
            this.foodData.eat(food.getNutrition(), food.getSaturationModifier());
        }
        return super.eat(level, stack);
    }

    public VillagerInventory getInventory() {
        return this.inventory;
    }

    public boolean equipWorkItem(ItemStack stack) {
        ItemStack held = this.getMainHandItem();
        if (!this.inventory.equip(stack)) {
            return false;
        }
        if (held != stack) {
            VillagerEquipmentSync.sendToNearbyPlayers(this, InteractionHand.MAIN_HAND, stack);
        }
        return true;
    }

    public void storeWorkOutput(ItemStack stack) {
        this.spawnAtLocation(this.inventory.addItem(stack));
    }

    @Override
    public boolean wantsToPickUp(ItemStack stack) {
        return this.inventory.canAddItem(stack);
    }

    @Override
    protected void pickUpItem(@NotNull ItemEntity itemEntity) {
        if (!VillagerInteractionHandler.paused(this)) {
            this.collectItem(itemEntity);
        }
    }

    public int collectItem(ItemEntity itemEntity) {
        if (itemEntity.isRemoved() || itemEntity.hasPickUpDelay()) {
            return 0;
        }
        ItemStack stack = itemEntity.getItem();
        ItemStack remaining = this.inventory.addItem(stack);
        int count = stack.getCount() - remaining.getCount();
        if (count <= 0) {
            return 0;
        }
        this.onItemPickup(itemEntity);
        this.take(itemEntity, count);
        if (remaining.isEmpty()) {
            itemEntity.discard();
        } else {
            itemEntity.setItem(remaining);
        }
        return count;
    }

    @Override
    protected void dropCustomDeathLoot(@NotNull DamageSource damageSource, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(damageSource, looting, recentlyHit);
        this.dropPendingInventoryItems();
        for (int i = 0; i < this.inventory.getGeneralSlotCount(); i++) {
            ItemStack stack = this.inventory.removeItemNoUpdate(i);
            if (!stack.isEmpty()) {
                this.spawnAtLocation(stack);
            }
        }
    }

    @Override
    public boolean canBeLeashed(@NotNull Player player) {
        return false;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        VillagerProfessionSync.sendToPlayer(this, player);
    }

    @Override
    public @NotNull Vec3 getRopeHoldPosition(float partialTicks) {
        float f = Mth.lerp(partialTicks, this.yBodyRotO, this.yBodyRot) * ((float) Math.PI / 180F);
        Vec3 vec3 = new Vec3(0.0D, this.getBoundingBox().getYsize() - 1.0D, 0.2D);
        return this.getPosition(partialTicks).add(vec3.yRot(-f));
    }

    protected static class DefaultVillagerBrain {
        protected static ImmutableList<MemoryModuleType<?>> getMemoryModules() {
            return ImmutableList.of(
                MemoryModuleType.HOME,
                MemoryModuleType.NEAREST_LIVING_ENTITIES,
                MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES,
                MemoryModuleType.NEAREST_PLAYERS,
                MemoryModuleType.NEAREST_VISIBLE_PLAYER,
                MemoryModuleType.WALK_TARGET,
                MemoryModuleType.LOOK_TARGET,
                MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE,
                MemoryModuleType.PATH,
                MemoryModuleType.DOORS_TO_CLOSE,
                MemoryModuleType.HURT_BY,
                MemoryModuleType.HURT_BY_ENTITY,
                MemoryModuleType.NEAREST_HOSTILE,
                MemoryModuleType.LAST_SLEPT,
                MemoryModuleType.LAST_WOKEN,
                MemoryModuleTypes.LAST_BREAK.get(),
                MemoryModuleTypes.BREAK_END.get(),
                MemoryModuleTypes.LAST_DAILY_EXHAUSTION.get(),
                MemoryModuleTypes.CAN_EAT.get(),
                MemoryModuleTypes.IS_HUNGRY.get(),
                MemoryModuleTypes.IS_STARVING.get(),
                MemoryModuleTypes.PROFESSION.get(),
                MemoryModuleTypes.VILLAGE.get(),
                MemoryModuleTypes.WORK_ZONE.get(),
                MemoryModuleTypes.HOME_ZONE.get(),
                MemoryModuleTypes.BUSY.get(),
                MemoryModuleTypes.GATHERING_ORDER.get(),
                MemoryModuleTypes.GATES_TO_CLOSE.get(),
                MemoryModuleTypes.FOLLOWING_PLAYER.get()
            );
        }

        protected static ImmutableList<SensorType<? extends Sensor<? super Villager>>> getSensors() {
            return ImmutableList.of(
                SensorType.NEAREST_LIVING_ENTITIES,
                SensorType.NEAREST_PLAYERS,
                SensorTypes.HURT_BY.get(),
                SensorType.VILLAGER_HOSTILES,
                SensorTypes.IS_HUNGRY.get(),
                SensorTypes.HAS_FOOD.get(),
                SensorTypes.HAS_TOOL.get(),
                SensorTypes.HAS_RESOURCE.get(),
                SensorTypes.IS_ITEM_IN_STORAGE.get(),
                SensorTypes.HAS_ITEMS_TO_DEPOSIT.get(),
                SensorTypes.HAS_BED_IN_HOME_ZONE.get()
            );
        }
    }
}
