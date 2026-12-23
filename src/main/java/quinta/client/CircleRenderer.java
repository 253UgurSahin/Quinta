package quinta.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import quinta.MagicCircleBlockEntity;
import quinta.Quinta;

import java.util.List;

/** A ritual: the offerings rise from the points of the star, circle faster and faster and disappear in the middle. */
public class CircleRenderer implements BlockEntityRenderer<MagicCircleBlockEntity> {
    private static final ResourceLocation GLOW = Quinta.id("textures/entity/circle_glow.png");
    private final ItemRenderer items;

    public CircleRenderer(BlockEntityRendererProvider.Context context) {
        items = context.getItemRenderer();
    }

    @Override
    public void render(MagicCircleBlockEntity circle, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (circle.ritual() == null) return;
        float time = Math.min(circle.time() + partialTick, MagicCircleBlockEntity.LENGTH);
        float rise = Mth.clamp(time / 45, 0, 1), in = Mth.clamp((time - 112) / 46, 0, 1);
        rise = rise * rise * (3 - 2 * rise);
        in *= in;
        float turn = time * 0.012f + time * time * 0.0007f, pulse = 0.75f + 0.25f * Mth.sin(time * 0.35f);
        ring(pose, buffers, 0.03f, 1.5f, -time * 0.5f, 0.95f * rise * pulse);
        ring(pose, buffers, 0.02f + 1.15f * rise, 1.5f * (1 - in * 0.92f), turn * 40, 0.55f * rise);
        List<ItemStack> offerings = circle.offerings();
        for (int i = 0; i < offerings.size(); i++) {
            float angle = i * Mth.TWO_PI / offerings.size() + turn, far = 1.25f * (1 - in), size = 0.85f - 0.45f * in;
            pose.pushPose();
            pose.translate(0.5f + Mth.sin(angle) * far, 0.1f + 1.05f * rise + 0.06f * Mth.sin(time * 0.17f + i * 2), 0.5f - Mth.cos(angle) * far);
            pose.mulPose(Axis.YP.rotation(time * 0.09f + i));
            pose.scale(size, size, size);
            items.renderStatic(offerings.get(i), ItemDisplayContext.GROUND, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, circle.getLevel(), i);
            pose.popPose();
        }
    }

    /** The drawing once more, glowing red. */
    private static void ring(PoseStack pose, MultiBufferSource buffers, float height, float radius, float degrees, float alpha) {
        pose.pushPose();
        pose.translate(0.5f, height, 0.5f);
        pose.mulPose(Axis.YP.rotationDegrees(degrees));
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityTranslucentEmissive(GLOW));
        for (int[] corner : new int[][]{{-1, -1}, {-1, 1}, {1, 1}, {1, -1}}) {
            buffer.vertex(pose.last().pose(), corner[0] * radius, 0, corner[1] * radius).color(1f, 0.16f, 0.12f, alpha)
                    .uv(corner[0] * 0.5f + 0.5f, corner[1] * 0.5f + 0.5f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                    .normal(pose.last().normal(), 0, 1, 0).endVertex();
        }
        pose.popPose();
    }
}
