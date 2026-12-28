package org.sosly.villagetale.renderer.debug;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.OptionalDouble;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class BoundaryRenderType extends RenderType {
    private static final RenderType BOUNDARY_LINES = create(
        "villagetale_boundary_lines",
        DefaultVertexFormat.POSITION_COLOR,
        VertexFormat.Mode.LINES,
        256,
        false,
        false,
        RenderType.CompositeState.builder()
            .setShaderState(RENDERTYPE_LINES_SHADER)
            .setLineState(new RenderStateShard.LineStateShard(OptionalDouble.of(5.0)))
            .setLayeringState(VIEW_OFFSET_Z_LAYERING)
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
            .setOutputState(ITEM_ENTITY_TARGET)
            .setWriteMaskState(COLOR_DEPTH_WRITE)
            .setCullState(NO_CULL)
            .setDepthTestState(LEQUAL_DEPTH_TEST)
            .createCompositeState(false)
    );

    static final RenderType SELECTION_LINES = selection("villagetale_selection_lines", VertexFormat.Mode.DEBUG_LINES);
    static final RenderType SELECTION_FACE = selection("villagetale_selection_face", VertexFormat.Mode.QUADS);

    private static RenderType selection(String name, VertexFormat.Mode mode) {
        return create(name, DefaultVertexFormat.POSITION_COLOR, mode, 256, false, false, CompositeState.builder()
                .setShaderState(POSITION_COLOR_SHADER)
                .setLineState(new RenderStateShard.LineStateShard(OptionalDouble.of(2.0)))
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                .setWriteMaskState(COLOR_WRITE)
                .setCullState(NO_CULL)
                .setDepthTestState(NO_DEPTH_TEST)
                .createCompositeState(false));
    }

    private BoundaryRenderType(String pName, VertexFormat pFormat, VertexFormat.Mode pMode, int pBufferSize, boolean pAffectsCrumbling, boolean pSortOnUpload, Runnable pSetupState, Runnable pClearState) {
        super(pName, pFormat, pMode, pBufferSize, pAffectsCrumbling, pSortOnUpload, pSetupState, pClearState);
    }

    public static RenderType boundaryLines() {
        return BOUNDARY_LINES;
    }
}
