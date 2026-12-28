package org.sosly.villagetale.renderer.debug;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.IZoneShape;
import org.sosly.villagetale.client.BoundaryDataStorage;
import org.sosly.villagetale.client.ZoneAdjustment;
import org.sosly.villagetale.client.ZoneCreationManager;
import org.sosly.villagetale.data.VillageBoundaryData;
import org.sosly.villagetale.data.ZoneBoundaryData;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.shape.Cylinder;
import org.sosly.villagetale.zone.shape.Point;
import org.sosly.villagetale.zone.shape.Route;

@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = VillageTale.MOD_ID, value = Dist.CLIENT)
public class BoundaryRenderer {
    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }

        BoundaryDataStorage storage = BoundaryDataStorage.getInstance();
        ZoneCreationManager creationManager = ZoneCreationManager.getInstance();

        if (!storage.isOverlayEnabled() && !creationManager.isActive()) {
            return;
        }

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        Vec3 cameraPos = event.getCamera().getPosition();
        if (storage.isOverlayEnabled()) {
            VertexConsumer consumer = bufferSource.getBuffer(BoundaryRenderType.boundaryLines());
            BoundaryDataStorage.DimensionBoundaryData data = storage.getDimensionData(mc.level.dimension());
            if (data != null) {
                for (VillageBoundaryData village : data.getVillages().values()) {
                    BoundaryOutline outline = new BoundaryOutline(village.getAABB(), 0.0f, 0.0f, 1.0f, 0.6f);
                    outline.render(poseStack, consumer, cameraPos);
                }

                for (ZoneBoundaryData zone : data.getZones().values()) {
                    IZoneShape shape = zone.toShape();
                    if (shape != null) {
                        renderShape(shape, poseStack, consumer, cameraPos, 0.4f, 0.8f, 0.4f, 0.6f);
                    }
                }
            }
        }

        if (creationManager.isActive()) {
            IZoneShape reference = creationManager.getReference();
            if (reference != null) {
                VertexConsumer lines = bufferSource.getBuffer(BoundaryRenderType.SELECTION_LINES);
                if (reference instanceof Route route && route.getPath().size() == 1) {
                    reference = new Point(route.getStartPosition());
                }
                renderShape(reference, poseStack, lines, cameraPos, 0.4f, 0.8f, 0.4f, 0.6f);
            }
            IZoneShape preview = creationManager.getPreviewShape(getCursorPosition(mc));
            if (preview != null) {
                VertexConsumer lines = bufferSource.getBuffer(reference != null || preview instanceof Box || preview instanceof Cylinder
                        ? BoundaryRenderType.SELECTION_LINES : BoundaryRenderType.boundaryLines());
                renderShape(preview, poseStack, lines, cameraPos, 0.9f, 0.7f, 0.2f, 0.6f);
            }
            if (creationManager.getAdjustment() != null) {
                highlight(creationManager.getAdjustment(), event.getCamera(), poseStack, bufferSource);
            }
        }

        bufferSource.endBatch();
    }

    private static void highlight(ZoneAdjustment adjustment, Camera camera, PoseStack poseStack, MultiBufferSource buffers) {
        ZoneAdjustment.Target target = adjustment.target(camera);
        if (target == null) {
            return;
        }
        VertexConsumer faces = buffers.getBuffer(BoundaryRenderType.SELECTION_FACE);
        if (adjustment.shape() instanceof Cylinder cylinder) {
            CylinderOutline outline = new CylinderOutline(cylinder.getBaseCenter(), cylinder.getRadius(), cylinder.getHeight(),
                    0.9f, 0.7f, 0.2f, 0.25f);
            outline.renderFace(poseStack, faces, camera.getPosition(), target.face());
            return;
        }
        BoundaryOutline outline = new BoundaryOutline(adjustment.shape().getBounds(), 0.9f, 0.7f, 0.2f, 0.25f);
        outline.renderFace(poseStack, faces, camera.getPosition(), target.face());
    }

    private static Vec3 getCursorPosition(Minecraft mc) {
        if (mc.hitResult == null) {
            return null;
        }

        if (mc.hitResult.getType() == HitResult.Type.BLOCK) {
            BlockHitResult blockHit = (BlockHitResult) mc.hitResult;
            return Vec3.atCenterOf(blockHit.getBlockPos());
        }

        if (mc.player == null) {
            return null;
        }

        return mc.player.position();
    }

    private static void renderShape(IZoneShape shape, PoseStack poseStack, VertexConsumer consumer, Vec3 cameraPos, float red, float green, float blue, float alpha) {
        if (shape instanceof Box box) {
            BoundaryOutline outline = new BoundaryOutline(box.getBounds(), red, green, blue, alpha);
            outline.render(poseStack, consumer, cameraPos);
            return;
        }

        if (shape instanceof Cylinder cylinder) {
            CylinderOutline outline = new CylinderOutline(
                cylinder.getBaseCenter(),
                cylinder.getRadius(),
                cylinder.getHeight(),
                red, green, blue, alpha
            );
            outline.render(poseStack, consumer, cameraPos);
            return;
        }

        if (shape instanceof Point point) {
            BoundaryOutline outline = new BoundaryOutline(new AABB(point.getPos()), red, green, blue, alpha);
            outline.render(poseStack, consumer, cameraPos);
            return;
        }

        if (shape instanceof Route route) {
            if (route.getPath() == null || route.getPath().isEmpty()) {
                return;
            }
            RouteOutline outline = new RouteOutline(route.getPath(), red, green, blue, alpha);
            outline.render(poseStack, consumer, cameraPos);
        }
    }
}
