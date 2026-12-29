package org.sosly.villagetale.mine;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.IWantedItem;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.data.WantedItem;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.structure.ConstructionSite;
import org.sosly.villagetale.structure.StructurePlan;
import org.sosly.villagetale.zone.type.MineEntrance;
import org.sosly.villagetale.zone.type.Mineshaft;

public record MineWork(ServerLevel level, IVillageZone zone, MineLayout layout, MineAccess access) implements ConstructionSite {
    public static MineWork current(ServerLevel level, Villager villager) {
        UUID id = villager.getBrain().getMemory(MemoryModuleTypes.CURRENT_STRUCTURE.get()).orElse(null);
        IVillageZone entrance = VillagesHelper.getWorkplaceZone(level, villager);
        if (id == null || entrance == null || !(entrance.getType() instanceof MineEntrance)) {
            return null;
        }
        IVillageZone room = VillagesHelper.getZoneById(level, villager.getVillage().orElseThrow(), id);
        if (room == null || !(room.getType() instanceof Mineshaft shaft) || shaft.complete() || !entrance.getUUID().equals(shaft.entrance())) {
            return null;
        }
        MineLayout layout = MineLayout.get(level, room, entrance);
        if (layout == null) {
            return null;
        }
        return new MineWork(level, room, layout, new MineAccess(level, room.getShape().getBounds(), layout.landing()));
    }

    @Override
    public StructurePlan plan() {
        return layout.plan();
    }

    public IWantedItem stairSupply() {
        List<BlockPos> stairs = layout.unfinishedStairs(level);
        for (BlockPos pos : stairs) {
            BlockState expected = plan().expected(pos);
            if (expected.isAir()) {
                continue;
            }
            if (expected.getBlock() instanceof StairBlock && stairs.contains(pos.below())) {
                expected = plan().expected(pos.below());
            }
            return new WantedItem(expected.getBlock().asItem(), 1, 0);
        }
        return null;
    }

    public static Predicate<ItemStack> pickaxeFor(BlockState state) {
        return stack -> stack.is(ItemTags.PICKAXES) && (!state.requiresCorrectToolForDrops() || stack.isCorrectToolForDrops(state));
    }

    @Override
    public ItemStack tool(Villager villager, BlockState state) {
        return InventoryHelper.getItem(villager, pickaxeFor(state));
    }

    public BlockPos feet(LivingEntity worker) {
        return worker.getOnPos().above();
    }

    public boolean visible(Villager villager, BlockPos feet, BlockPos target) {
        if (!feet.closerThan(target, CommonConfig.interactionDistance)) {
            return false;
        }
        Vec3 eyes = Vec3.atBottomCenterOf(feet).add(0, villager.getEyeHeight(), 0);
        var hit = level.clip(new ClipContext(eyes, Vec3.atCenterOf(target), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, villager));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(target);
    }

    @Override
    public boolean safe(Villager villager, BlockPos target, BlockState result) {
        List<BlockPos> stairs = layout.unfinishedStairs(level);
        if (!stairs.isEmpty() && !stairs.contains(target)) {
            return false;
        }
        if (!visible(villager, feet(villager), target) || !access.safeAfter(feet(villager), target, result)) {
            return false;
        }
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, new AABB(target).inflate(0, 1, 0))) {
            if (other.getBoundingBox().intersects(new AABB(target)) || feet(other).below().equals(target)) {
                return false;
            }
        }
        return canChange(target, level.getBlockState(target), result);
    }

    public boolean canChange(BlockPos pos, BlockState actual, BlockState result) {
        if (MineSurvey.hazard(actual) != null || actual.getDestroySpeed(level, pos) < 0) {
            return false;
        }
        if (!actual.isAir()) {
            return true;
        }
        if (result.is(Blocks.WALL_TORCH)) {
            BlockPos post = pos.relative(result.getValue(WallTorchBlock.FACING).getOpposite());
            if (!result.canSurvive(level, pos) || level.getBlockState(post) != plan().expected(post)) {
                return false;
            }
        }
        BlockState support = plan().expected(pos.below());
        if (support != null && !support.isAir() && support != level.getBlockState(pos.below())) {
            return false;
        }
        return level.isUnobstructed(result, pos, CollisionContext.empty());
    }
}
