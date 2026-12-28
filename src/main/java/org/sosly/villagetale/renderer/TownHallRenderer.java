package org.sosly.villagetale.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.sosly.villagetale.block.TownHallBlock;
import org.sosly.villagetale.block.TownHallBlockEntity;
import org.sosly.villagetale.item.ItemTypes;

public final class TownHallRenderer implements BlockEntityRenderer<TownHallBlockEntity> {
    private final ItemRenderer items;
    private final ItemStack ledger = new ItemStack(ItemTypes.LEDGER.get());

    public TownHallRenderer(BlockEntityRendererProvider.Context context) {
        items = context.getItemRenderer();
    }

    @Override
    public void render(TownHallBlockEntity hall, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = hall.getBlockState();
        if (!state.getValue(TownHallBlock.HAS_BOOK)) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(TownHallBlock.FACING).toYRot()));
        pose.mulPose(Axis.XP.rotationDegrees(22.5F));
        pose.translate(0, 8.4 / 16, -1.5 / 16);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.scale(0.8F, 0.8F, 0.8F);
        items.renderStatic(ledger, ItemDisplayContext.NONE, light, overlay, pose, buffers, hall.getLevel(), 0);
        pose.popPose();
    }
}
