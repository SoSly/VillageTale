package org.sosly.villagetale.entity.ai.navigation;

import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public class VillagerMoveControl extends MoveControl {
    private static final double CLIMB_SPEED = 0.2D;
    private static final double SLIDE_SPEED = 0.15D;

    public VillagerMoveControl(Mob mob) {
        super(mob);
    }

    @Override
    public void tick() {
        Path path = mob.getNavigation().getPath();
        if (path == null || path.isDone()) {
            super.tick();
            return;
        }
        boolean climbing = mob.onClimbable();
        if (!climbing && !approachingClimb(path)) {
            super.tick();
            return;
        }
        operation = Operation.WAIT;
        mob.setZza(0);
        mob.setXxa(0);
        Vec3 delta = path.getNextEntityPos(mob).subtract(mob.position());
        if (delta.horizontalDistanceSqr() > MIN_SPEED_SQR) {
            float yaw = (float) Math.toDegrees(Mth.atan2(delta.z, delta.x)) - 90.0F;
            mob.setYRot(rotlerp(mob.getYRot(), yaw, MAX_TURN));
        }
        double vertical = climbing ? Mth.clamp(delta.y, -SLIDE_SPEED, CLIMB_SPEED) : mob.getDeltaMovement().y;
        mob.setDeltaMovement(Mth.clamp(delta.x, -SLIDE_SPEED, SLIDE_SPEED), vertical, Mth.clamp(delta.z, -SLIDE_SPEED, SLIDE_SPEED));
    }

    private boolean approachingClimb(Path path) {
        return path.getNextNode().y <= mob.getY() && mob.level().getBlockState(path.getNextNodePos()).is(BlockTags.CLIMBABLE);
    }
}
