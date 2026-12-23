package quinta.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;
import quinta.CofferBlock;
import quinta.CofferBlockEntity;

/** Draws the lid, which turns around its hinges at the back. The rest of the chest does not move. */
final class CofferRenderer implements BlockEntityRenderer<CofferBlockEntity> {
    private static final float HINGE_Y = 9 / 16f, HINGE_Z = 6 / 16f;

    private final BlockRenderDispatcher blocks;

    CofferRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(CofferBlockEntity chest, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = chest.getBlockState();
        if (chest.getLevel() == null || !(state.getBlock() instanceof CofferBlock)) return;
        BlockState lid = state.setValue(CofferBlock.LID, true);
        float closed = 1 - chest.openness(partialTick);
        float angle = (1 - closed * closed * closed) * 80;
        pose.pushPose();
        if (angle > 0) {
            // The hinges are on the side away from the front.
            Direction front = state.getValue(CofferBlock.FACING);
            float x = 0.5f - front.getStepX() * HINGE_Z, z = 0.5f - front.getStepZ() * HINGE_Z;
            pose.rotateAround((front.getAxis() == Direction.Axis.Z ? Axis.XP : Axis.ZP)
                    .rotationDegrees(front == Direction.SOUTH || front == Direction.WEST ? -angle : angle), x, HINGE_Y, z);
        }
        blocks.getModelRenderer().tesselateBlock(chest.getLevel(), blocks.getBlockModel(lid), lid, chest.getBlockPos(), pose,
                buffers.getBuffer(RenderType.cutout()), false, RandomSource.create(), 0, overlay, ModelData.EMPTY, RenderType.cutout());
        pose.popPose();
    }
}
