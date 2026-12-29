package org.sosly.villagetale.entity.ai.navigation;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import org.sosly.villagetale.api.capability.IVillagesCapability;
import org.sosly.villagetale.capability.Capabilities;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.entity.Villager;

public class VillagerGroundPathNavigation extends GroundPathNavigation {
    
    public VillagerGroundPathNavigation(Mob mob, Level level) {
        super(mob, level);
    }
    
    @Nullable
    static VillageInfo villageOf(Mob mob) {
        if (!(mob instanceof Villager villager) || villager.getVillage().isEmpty()) {
            return null;
        }
        IVillagesCapability villages = mob.level().getCapability(Capabilities.VILLAGES_CAPABILITY).orElse(null);
        return villages == null ? null : villages.getVillageById(villager.getVillage().get());
    }

    @Override
    @Nullable
    public Path createPath(BlockPos target, int accuracy) {
        VillageInfo village = villageOf(mob);
        if (village != null && !village.containsBlock(target.getX(), target.getZ())) {
            return null;
        }
        return super.createPath(target, accuracy);
    }

    @Override
    public void tick() {
        if (!isDone() && leavesVillage(villageOf(mob))) {
            stop();
            return;
        }
        super.tick();
    }

    private boolean leavesVillage(@Nullable VillageInfo village) {
        if (village == null) {
            return false;
        }
        int next = path.getNextNodeIndex();
        for (int i = next; i < Math.min(next + 2, path.getNodeCount()); i++) {
            Node node = path.getNode(i);
            if (!village.containsBlock(node.x, node.z)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        this.nodeEvaluator = new VillagerNodeEvaluator();
        this.nodeEvaluator.setCanPassDoors(true);
        this.nodeEvaluator.setCanOpenDoors(true);
        return new PathFinder(this.nodeEvaluator, maxVisitedNodes);
    }
}
