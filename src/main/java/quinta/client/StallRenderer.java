package quinta.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import quinta.StallBlockEntity;

import java.util.List;

/** Lays some of the goods on the cloth of the counter, in two rows of three. */
final class StallRenderer implements BlockEntityRenderer<StallBlockEntity> {
    private final ItemRenderer items;

    StallRenderer(BlockEntityRendererProvider.Context context) {
        items = context.getItemRenderer();
    }

    @Override
    public int getViewDistance() {
        return 32;
    }

    @Override
    public void render(StallBlockEntity stall, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        List<ItemStack> goods = stall.shown();
        if (goods.isEmpty()) return;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-stall.getBlockState().getValue(HorizontalDirectionalBlock.FACING).toYRot()));
        for (int i = 0; i < goods.size(); i++) {
            ItemStack stack = goods.get(i);
            // The front of the stall is at the side of positive z, and the cloth lies left of the candle.
            double x = (3.6 + i % 3 * 3.5 - 8) / 16, z = (12.4 - i / 3 * 5.2 - 8) / 16;
            pose.pushPose();
            if (items.getModel(stack, stall.getLevel(), null, 0).isGui3d()) {
                pose.translate(x, 11.1 / 16 + 0.105, z);
                pose.scale(0.42f, 0.42f, 0.42f);
            } else {
                pose.translate(x, 11.35 / 16, z);
                pose.mulPose(Axis.YP.rotationDegrees((i * 37 % 5 - 2) * 9));
                pose.mulPose(Axis.XP.rotationDegrees(-90));
                pose.scale(0.24f, 0.24f, 0.24f);
            }
            items.renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, stall.getLevel(), i);
            pose.popPose();
        }
        pose.popPose();
    }
}
