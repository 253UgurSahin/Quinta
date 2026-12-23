package quinta.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.data.ModelData;
import quinta.GameBlockEntity;
import quinta.Quinta;
import quinta.Reels;
import quinta.RouletteBlockEntity;
import quinta.SkeletonBlockEntity;

/** Draws what moves in the games of chance. The rest of them are ordinary block models. */
final class GameRenderers {
    private static final ResourceLocation WHEEL = Quinta.id("block/roulette_wheel"), BALL = Quinta.id("block/roulette_ball");
    private static final ResourceLocation ARM = Quinta.id("block/one_armed_skeleton_arm"), REEL = Quinta.id("textures/gui/reel.png");

    private GameRenderers() {}

    static void models(ModelEvent.RegisterAdditional event) {
        event.register(WHEEL);
        event.register(BALL);
        event.register(ARM);
    }

    /** Turns everything after this like the block itself. The front of the models is in the north. */
    private static void turn(GameBlockEntity game, PoseStack pose) {
        pose.rotateAround(Axis.YP.rotationDegrees(180 - game.getBlockState().getValue(HorizontalDirectionalBlock.FACING).toYRot()), 0.5f, 0, 0.5f);
    }

    private static void model(ResourceLocation model, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), null,
                minecraft.getModelManager().getModel(model), 1, 1, 1, light, overlay, ModelData.EMPTY, RenderType.cutout());
    }

    /** The wheel and the ball. */
    static final class Roulette implements BlockEntityRenderer<RouletteBlockEntity> {
        /** How far the ball is from the middle when it lies in a pocket and when it runs around the edge. */
        private static final float POCKET = 4.75f / 16, EDGE = 6.5f / 16;

        @Override
        public void render(RouletteBlockEntity table, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            pose.pushPose();
            turn(table, pose);
            pose.pushPose();
            // Seen from above it turns to the right, like in the menu.
            pose.rotateAround(Axis.YP.rotationDegrees(-table.wheel(partialTick)), 0.5f, 0, 0.5f);
            model(WHEEL, pose, buffers, light, overlay);
            pose.popPose();
            if (!table.numbers().isEmpty()) {
                float angle = table.ball(partialTick) * Mth.DEG_TO_RAD, height = table.height(partialTick), far = Mth.lerp(height, POCKET, EDGE);
                pose.translate(-Mth.sin(angle) * far, height / 24, Mth.cos(angle) * far);
                model(BALL, pose, buffers, light, overlay);
            }
            pose.popPose();
        }
    }

    /** Three reels behind the windows, and the arm. */
    static final class Skeleton implements BlockEntityRenderer<SkeletonBlockEntity> {
        private static final float[] LEFT = {2.4f, 5.8f, 9.1f};
        private static final float WIDTH = 2.5f, BOTTOM = 7.5f, HEIGHT = 6, DEPTH = 13.3f;
        /** So many pictures fit in the height of a window. */
        private static final float SHOWN = 2.4f;
        /** The light on a reel from the top to the bottom, which makes it look round. */
        private static final float[] ROWS = {0, 0.2f, 0.4f, 0.6f, 0.8f, 1}, LIGHT = {0.3f, 0.75f, 1, 1, 0.75f, 0.3f};

        @Override
        public void render(SkeletonBlockEntity skeleton, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            pose.pushPose();
            turn(skeleton, pose);
            int lit = LightTexture.pack(Math.max(LightTexture.block(light), 11), LightTexture.sky(light));
            VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutout(REEL));
            for (int i = 0; i < LEFT.length; i++) reel(buffer, pose.last(), LEFT[i], skeleton.position(i, partialTick), lit);
            pose.rotateAround(Axis.XP.rotationDegrees(-115 * skeleton.arm(partialTick)), 0, 10 / 16f, 0.5f);
            model(ARM, pose, buffers, light, overlay);
            pose.popPose();
        }

        private static void reel(VertexConsumer buffer, PoseStack.Pose pose, float left, float position, int light) {
            // Whoever stands before it looks to the south, so left is where x is high.
            float x = 1 - left / 16, z = 1 - DEPTH / 16, right = x - WIDTH / 16, top = Math.floorMod(Mth.floor(position), Reels.STOPS) + Mth.frac(position) + 0.5f - SHOWN / 2;
            for (int i = 0; i + 1 < ROWS.length; i++) {
                corner(buffer, pose, x, z, 0, i, top, light);
                corner(buffer, pose, x, z, 0, i + 1, top, light);
                corner(buffer, pose, right, z, 1, i + 1, top, light);
                corner(buffer, pose, right, z, 1, i, top, light);
            }
        }

        private static void corner(VertexConsumer buffer, PoseStack.Pose pose, float x, float z, float u, int row, float top, int light) {
            buffer.vertex(pose.pose(), x, (BOTTOM + HEIGHT * (1 - ROWS[row])) / 16, z).color(LIGHT[row], LIGHT[row], LIGHT[row], 1)
                    .uv(u, (top + SHOWN * ROWS[row]) / Reels.STOPS).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), 0, 1, 0).endVertex();
        }
    }
}
