package org.sosly.villagetale.renderer.debug;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CylinderOutlineTest {
    private static final int SEGMENTS = 32;

    @Mock
    private VertexConsumer mockConsumer;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        when(mockConsumer.vertex(anyDouble(), anyDouble(), anyDouble())).thenReturn(mockConsumer);
        when(mockConsumer.color(eq(1.0f), eq(0.0f), eq(0.0f), eq(1.0f))).thenReturn(mockConsumer);
    }

    @Test
    void testRenderDrawsCorrectNumberOfVertices() {
        BlockPos center = new BlockPos(0, 64, 0);
        CylinderOutline outline = new CylinderOutline(center, 10, 5, 1.0f, 0.0f, 0.0f, 1.0f);
        PoseStack poseStack = new PoseStack();
        Vec3 camera = Vec3.ZERO;

        outline.render(poseStack, mockConsumer, camera);

        int expectedVertices = (SEGMENTS * 2 * 2) + (4 * 2);
        verify(mockConsumer, times(expectedVertices)).vertex(anyDouble(), anyDouble(), anyDouble());
        verify(mockConsumer, times(expectedVertices)).color(1.0f, 0.0f, 0.0f, 1.0f);
        verify(mockConsumer, times(expectedVertices)).endVertex();
    }

    @Test
    void highlightedCapIsAFlatDiskAtTheTopOfTheOutline() {
        CylinderOutline outline = new CylinderOutline(new BlockPos(10, 64, 8), 3, 5, 1, 0, 0, 1);
        outline.renderFace(new PoseStack(), mockConsumer, new Vec3(10, 60, 8), Direction.UP);
        verify(mockConsumer, times(SEGMENTS * 2)).vertex(anyDouble(), eq(9.0), anyDouble());
        verify(mockConsumer, times(SEGMENTS / 2)).vertex(0, 9, 0);
    }

    @Test
    void highlightedSideConnectsBothRimsWithoutFillingTheCaps() {
        CylinderOutline outline = new CylinderOutline(BlockPos.ZERO, 3, 5, 1, 0, 0, 1);
        outline.renderFace(new PoseStack(), mockConsumer, Vec3.ZERO, Direction.NORTH);
        verify(mockConsumer, times(SEGMENTS * 2)).vertex(anyDouble(), eq(0.0), anyDouble());
        verify(mockConsumer, times(SEGMENTS * 2)).vertex(anyDouble(), eq(5.0), anyDouble());
        verify(mockConsumer, times(2)).vertex(3, 0, 0);
        verify(mockConsumer, times(2)).vertex(3, 5, 0);
    }

    @Test
    void testRenderWithDifferentRadius() {
        BlockPos center = new BlockPos(10, 20, 30);
        int radius = 15;
        int height = 10;
        CylinderOutline outline = new CylinderOutline(center, radius, height, 0.0f, 1.0f, 0.0f, 0.5f);
        PoseStack poseStack = new PoseStack();
        Vec3 camera = new Vec3(5, 10, 15);

        when(mockConsumer.color(eq(0.0f), eq(1.0f), eq(0.0f), eq(0.5f))).thenReturn(mockConsumer);

        outline.render(poseStack, mockConsumer, camera);

        int expectedVertices = (SEGMENTS * 2 * 2) + (4 * 2);
        verify(mockConsumer, times(expectedVertices)).vertex(anyDouble(), anyDouble(), anyDouble());
        verify(mockConsumer, times(expectedVertices)).color(0.0f, 1.0f, 0.0f, 0.5f);
    }

    @Test
    void testRenderWithZeroRadius() {
        BlockPos center = new BlockPos(0, 0, 0);
        CylinderOutline outline = new CylinderOutline(center, 0, 10, 1.0f, 1.0f, 1.0f, 1.0f);
        PoseStack poseStack = new PoseStack();
        Vec3 camera = Vec3.ZERO;

        when(mockConsumer.color(eq(1.0f), eq(1.0f), eq(1.0f), eq(1.0f))).thenReturn(mockConsumer);

        outline.render(poseStack, mockConsumer, camera);

        int expectedVertices = (SEGMENTS * 2 * 2) + (4 * 2);
        verify(mockConsumer, times(expectedVertices)).vertex(anyDouble(), anyDouble(), anyDouble());
    }

    @Test
    void testRenderWithZeroHeight() {
        BlockPos center = new BlockPos(0, 0, 0);
        CylinderOutline outline = new CylinderOutline(center, 10, 0, 1.0f, 1.0f, 1.0f, 1.0f);
        PoseStack poseStack = new PoseStack();
        Vec3 camera = Vec3.ZERO;

        when(mockConsumer.color(eq(1.0f), eq(1.0f), eq(1.0f), eq(1.0f))).thenReturn(mockConsumer);

        outline.render(poseStack, mockConsumer, camera);

        int expectedVertices = (SEGMENTS * 2 * 2) + (4 * 2);
        verify(mockConsumer, times(expectedVertices)).vertex(anyDouble(), anyDouble(), anyDouble());
    }

    @Test
    void testRenderWithDifferentColors() {
        BlockPos center = new BlockPos(0, 0, 0);
        float red = 0.25f;
        float green = 0.5f;
        float blue = 0.75f;
        float alpha = 0.9f;

        CylinderOutline outline = new CylinderOutline(center, 5, 5, red, green, blue, alpha);
        PoseStack poseStack = new PoseStack();
        Vec3 camera = Vec3.ZERO;

        when(mockConsumer.color(eq(red), eq(green), eq(blue), eq(alpha))).thenReturn(mockConsumer);

        outline.render(poseStack, mockConsumer, camera);

        int expectedVertices = (SEGMENTS * 2 * 2) + (4 * 2);
        verify(mockConsumer, times(expectedVertices)).color(red, green, blue, alpha);
    }
}
