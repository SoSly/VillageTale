package org.sosly.villagetale.profession.professions;

import com.google.common.collect.ImmutableList;
import com.mojang.datafixers.util.Pair;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.sensing.Sensor;
import net.minecraft.world.entity.ai.sensing.SensorType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.IWantedItem;
import org.sosly.villagetale.data.WantedItem;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.SensorTypes;
import org.sosly.villagetale.entity.ai.behavior.BuildBlock;
import org.sosly.villagetale.entity.ai.behavior.GoToAssignedStructure;
import org.sosly.villagetale.entity.ai.behavior.GoToNearestStorage;
import org.sosly.villagetale.mine.MineWork;

public class Miner extends AbstractProfession {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "miner");

    public Miner() {
        super(ID);
    }

    @Override
    public ImmutableList<MemoryModuleType<?>> getMemoryModules() {
        return ImmutableList.of(MemoryModuleTypes.CURRENT_STRUCTURE.get(), MemoryModuleTypes.WHICH_BLOCK_TO_BUILD.get());
    }

    @Override
    public ImmutableList<SensorType<? extends Sensor<? super Villager>>> getSensors() {
        return ImmutableList.of(SensorTypes.HAS_WORK_ZONE.get(), SensorTypes.IS_MINE.get(), SensorTypes.WHAT_SHOULD_I_MINE.get());
    }

    @Override
    public ImmutableList<? extends Pair<Integer, ? extends BehaviorControl<? super Villager>>> getWorkPackage(float speedModifier) {
        return ImmutableList.of(Pair.of(4, new GoToAssignedStructure()), Pair.of(5, new GoToNearestStorage()),
                Pair.of(10, new BuildBlock(MineWork::current)));
    }

    @Override
    public List<IWantedItem> getAlwaysWantedItems(Villager villager) {
        if (!(villager.level() instanceof ServerLevel level)) {
            return List.of();
        }
        MineWork work = MineWork.current(level, villager);
        if (work == null) {
            return List.of();
        }
        IWantedItem supply = work.stairSupply();
        if (supply != null) {
            return List.of(supply);
        }
        BlockPos pos = villager.getBrain().getMemory(MemoryModuleTypes.WHICH_BLOCK_TO_BUILD.get()).orElse(null);
        if (pos == null || !level.getBlockState(pos).isAir()) {
            return List.of();
        }
        BlockState state = work.plan().expected(pos);
        if (state == null || state.isAir()) {
            return List.of();
        }
        Item item = state.getBlock().asItem();
        return List.of(new WantedItem(item, 1, 0));
    }
}
