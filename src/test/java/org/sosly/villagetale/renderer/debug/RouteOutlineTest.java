package org.sosly.villagetale.renderer.debug;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RouteOutlineTest {
    @Mock
    private VertexConsumer mockConsumer;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        when(mockConsumer.addVertex(anyFloat(), anyFloat(), anyFloat())).thenReturn(mockConsumer);
        when(mockConsumer.setColor(eq(1.0f), eq(0.0f), eq(0.0f), eq(1.0f))).thenReturn(mockConsumer);
    }

    @Test
    void testRenderWithTwoWaypoints() {
        List<BlockPos> waypoints = Arrays.asList(
            new BlockPos(0, 0, 0),
            new BlockPos(10, 0, 0)
        );
        RouteOutline outline = new RouteOutline(waypoints, 1.0f, 0.0f, 0.0f, 1.0f);
        PoseStack poseStack = new PoseStack();
        Vec3 camera = Vec3.ZERO;

        outline.render(poseStack, mockConsumer, camera);

        verify(mockConsumer, times(2)).addVertex(anyFloat(), anyFloat(), anyFloat());
        verify(mockConsumer, times(2)).setColor(1.0f, 0.0f, 0.0f, 1.0f);
    }

    @Test
    void testRenderWithMultipleWaypoints() {
        List<BlockPos> waypoints = Arrays.asList(
            new BlockPos(0, 0, 0),
            new BlockPos(10, 0, 0),
            new BlockPos(10, 10, 0),
            new BlockPos(10, 10, 10)
        );
        RouteOutline outline = new RouteOutline(waypoints, 0.0f, 1.0f, 0.0f, 0.5f);
        PoseStack poseStack = new PoseStack();
        Vec3 camera = Vec3.ZERO;

        when(mockConsumer.setColor(eq(0.0f), eq(1.0f), eq(0.0f), eq(0.5f))).thenReturn(mockConsumer);

        outline.render(poseStack, mockConsumer, camera);

        int expectedSegments = waypoints.size() - 1;
        verify(mockConsumer, times(expectedSegments * 2)).addVertex(anyFloat(), anyFloat(), anyFloat());
        verify(mockConsumer, times(expectedSegments * 2)).setColor(0.0f, 1.0f, 0.0f, 0.5f);
    }

    @Test
    void testRenderWithNullWaypoints() {
        RouteOutline outline = new RouteOutline(null, 1.0f, 1.0f, 1.0f, 1.0f);
        PoseStack poseStack = new PoseStack();
        Vec3 camera = Vec3.ZERO;

        outline.render(poseStack, mockConsumer, camera);

        verify(mockConsumer, never()).addVertex(anyFloat(), anyFloat(), anyFloat());
        verify(mockConsumer, never()).setColor(eq(1.0f), eq(1.0f), eq(1.0f), eq(1.0f));
    }

    @Test
    void testRenderWithEmptyWaypoints() {
        List<BlockPos> waypoints = new ArrayList<>();
        RouteOutline outline = new RouteOutline(waypoints, 1.0f, 1.0f, 1.0f, 1.0f);
        PoseStack poseStack = new PoseStack();
        Vec3 camera = Vec3.ZERO;

        outline.render(poseStack, mockConsumer, camera);

        verify(mockConsumer, never()).addVertex(anyFloat(), anyFloat(), anyFloat());
        verify(mockConsumer, never()).setColor(eq(1.0f), eq(1.0f), eq(1.0f), eq(1.0f));
    }

    @Test
    void testRenderWithSingleWaypoint() {
        List<BlockPos> waypoints = Arrays.asList(new BlockPos(0, 0, 0));
        RouteOutline outline = new RouteOutline(waypoints, 1.0f, 1.0f, 1.0f, 1.0f);
        PoseStack poseStack = new PoseStack();
        Vec3 camera = Vec3.ZERO;

        outline.render(poseStack, mockConsumer, camera);

        verify(mockConsumer, never()).addVertex(anyFloat(), anyFloat(), anyFloat());
        verify(mockConsumer, never()).setColor(eq(1.0f), eq(1.0f), eq(1.0f), eq(1.0f));
    }

    @Test
    void testRenderWithCameraOffset() {
        List<BlockPos> waypoints = Arrays.asList(
            new BlockPos(10, 20, 30),
            new BlockPos(20, 30, 40)
        );
        RouteOutline outline = new RouteOutline(waypoints, 0.5f, 0.5f, 0.5f, 0.8f);
        PoseStack poseStack = new PoseStack();
        Vec3 camera = new Vec3(5, 10, 15);

        when(mockConsumer.setColor(eq(0.5f), eq(0.5f), eq(0.5f), eq(0.8f))).thenReturn(mockConsumer);

        outline.render(poseStack, mockConsumer, camera);

        verify(mockConsumer, times(2)).addVertex(anyFloat(), anyFloat(), anyFloat());
        verify(mockConsumer, times(2)).setColor(0.5f, 0.5f, 0.5f, 0.8f);
    }

    @Test
    void testRenderWithDifferentColors() {
        List<BlockPos> waypoints = Arrays.asList(
            new BlockPos(0, 0, 0),
            new BlockPos(1, 1, 1)
        );

        float red = 0.25f;
        float green = 0.5f;
        float blue = 0.75f;
        float alpha = 0.9f;

        RouteOutline outline = new RouteOutline(waypoints, red, green, blue, alpha);
        PoseStack poseStack = new PoseStack();
        Vec3 camera = Vec3.ZERO;

        when(mockConsumer.setColor(eq(red), eq(green), eq(blue), eq(alpha))).thenReturn(mockConsumer);

        outline.render(poseStack, mockConsumer, camera);

        verify(mockConsumer, times(2)).setColor(red, green, blue, alpha);
    }
}
