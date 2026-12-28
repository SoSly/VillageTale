package org.sosly.villagetale.renderer.debug;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;
import org.joml.Vector4f;

@OnlyIn(Dist.CLIENT)
public class CylinderOutline {
    private final BlockPos center;
    private final int radius;
    private final int height;
    private final float red;
    private final float green;
    private final float blue;
    private final float alpha;
    private static final int SEGMENTS = 32;

    public CylinderOutline(BlockPos center, int radius, int height, float red, float green, float blue, float alpha) {
        this.center = center;
        this.radius = radius;
        this.height = height;
        this.red = red;
        this.green = green;
        this.blue = blue;
        this.alpha = alpha;
    }

    public void render(PoseStack poseStack, VertexConsumer consumer, Vec3 camera) {
        Matrix4f matrix = poseStack.last().pose();
        Vec3 bottom = Vec3.atLowerCornerOf(center).subtract(camera);
        Vec3 top = bottom.add(0, height, 0);
        for (int i = 0; i < SEGMENTS; i++) {
            vertex(matrix, consumer, rim(bottom, i));
            vertex(matrix, consumer, rim(bottom, i + 1));
            vertex(matrix, consumer, rim(top, i));
            vertex(matrix, consumer, rim(top, i + 1));
        }
        for (int i = 0; i < SEGMENTS; i += SEGMENTS / 4) {
            vertex(matrix, consumer, rim(bottom, i));
            vertex(matrix, consumer, rim(top, i));
        }
    }

    void renderFace(PoseStack poseStack, VertexConsumer consumer, Vec3 camera, Direction face) {
        Matrix4f matrix = poseStack.last().pose();
        Vec3 bottom = Vec3.atLowerCornerOf(center).subtract(camera);
        Vec3 top = bottom.add(0, height, 0);
        if (face.getAxis().isVertical()) {
            Vec3 cap = face == Direction.UP ? top : bottom;
            for (int i = 0; i < SEGMENTS; i += 2) {
                vertex(matrix, consumer, cap);
                vertex(matrix, consumer, rim(cap, i));
                vertex(matrix, consumer, rim(cap, i + 1));
                vertex(matrix, consumer, rim(cap, i + 2));
            }
            return;
        }
        for (int i = 0; i < SEGMENTS; i++) {
            vertex(matrix, consumer, rim(bottom, i));
            vertex(matrix, consumer, rim(bottom, i + 1));
            vertex(matrix, consumer, rim(top, i + 1));
            vertex(matrix, consumer, rim(top, i));
        }
    }

    private Vec3 rim(Vec3 origin, int index) {
        double angle = (Math.PI * 2.0 / SEGMENTS) * (index % SEGMENTS);
        return origin.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
    }

    private void vertex(Matrix4f matrix, VertexConsumer consumer, Vec3 pos) {
        Vector4f vertex = new Vector4f((float) pos.x, (float) pos.y, (float) pos.z, 1.0f).mul(matrix);
        consumer.vertex(vertex.x(), vertex.y(), vertex.z()).color(red, green, blue, alpha).endVertex();
    }
}
