package org.sosly.villagetale.entity.ai.sensor;

import com.google.common.collect.ImmutableSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.data.Production;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.GatheringOrder;
import org.sosly.villagetale.entity.ai.StorageRoute;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.zone.type.Farmland;

public class IsFarmland extends VillagerSensor {
    public IsFarmland() {
        super("is_farmland", 100);
    }

    @Override
    protected void doTick(ServerLevel level, Villager villager) {
        UUID workplaceId = villager.getBrain().getMemory(MemoryModuleTypes.WORK_ZONE.get()).orElse(null);
        if (workplaceId == null) {
            return;
        }

        var village = StorageRoute.village(level, villager);
        if (village == null) {
            return;
        }

        IVillageZone zone = village.getZones().stream().filter(z -> z.getUUID().equals(workplaceId)).findFirst().orElse(null);
        if (zone == null) {
            return;
        }

        if (!zone.containsPosition(villager.blockPosition())) {
            return;
        }

        long gameTime = level.getGameTime();
        List<BlockPos> claims = zone.getAvailableClaims(gameTime, Optional.empty());

        List<BlockPos> harvestable = harvestable(level, claims, village.getProduction());
        villager.getBrain().eraseMemory(MemoryModuleTypes.NEAREST_HARVESTABLE_CROP.get());
        observe(level, villager, "harvest", harvestable.isEmpty() ? "cannot_harvest" : "can_harvest");
        if (!harvestable.isEmpty()) {
            BlockPos selected = harvestable.get(villager.getRandom().nextInt(harvestable.size()));
            villager.getBrain().setMemoryWithExpiry(MemoryModuleTypes.NEAREST_HARVESTABLE_CROP.get(), selected, 600L);
        }

        ItemStack seeds = InventoryHelper.getItem(villager, stack -> stack.is(ItemTags.VILLAGER_PLANTABLE_SEEDS), zone);
        if (!seeds.isEmpty()) {
            List<BlockPos> plantable = claims
                .stream()
                .filter(pos -> Farmland.isPlantableBlock(level, pos, seeds))
                .toList();
            observe(level, villager, "plant", plantable.isEmpty() ? "cannot_plant" : "can_plant");
            if (!plantable.isEmpty()) {
                BlockPos selected = plantable.get(villager.getRandom().nextInt(plantable.size()));
                villager.getBrain().setMemoryWithExpiry(MemoryModuleTypes.NEAREST_EMPTY_FARMLAND.get(), selected, 600L);
            }
        }

        List<BlockPos> tillable = claims
            .stream()
            .filter(pos -> Farmland.isTillableBlock(level, pos))
            .toList();
        observe(level, villager, "till", tillable.isEmpty() ? "cannot_till" : "can_till");
        if (!tillable.isEmpty()) {
            BlockPos selected = tillable.get(villager.getRandom().nextInt(tillable.size()));
            villager.getBrain().setMemoryWithExpiry(MemoryModuleTypes.NEAREST_TILLABLE_SOIL.get(), selected, 600L);
        }
    }

    static List<BlockPos> harvestable(ServerLevel level, List<BlockPos> claims, Production production) {
        List<BlockPos> ripe = claims.stream().filter(pos -> Farmland.isHarvestableBlock(level, pos)).toList();
        return GatheringOrder.preferred(ripe, pos -> GatheringOrder.crop(level.getBlockState(pos.above()).getBlock()), production, level.getGameTime());
    }

    @Override
    public @NotNull Set<MemoryModuleType<?>> requires() {
        return ImmutableSet.of(
            MemoryModuleTypes.WORK_ZONE.get(),
            MemoryModuleTypes.NEAREST_EMPTY_FARMLAND.get(),
            MemoryModuleTypes.NEAREST_HARVESTABLE_CROP.get(),
            MemoryModuleTypes.NEAREST_TILLABLE_SOIL.get()
        );
    }
}
