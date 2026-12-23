package quinta.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import quinta.Quinta;
import quinta.ServantEntity;

/** A skeleton in a hood, with red eyes that glow in the dark. */
public class ServantRenderer extends HumanoidMobRenderer<ServantEntity, ServantRenderer.Model> {
    private static final ResourceLocation TEXTURE = Quinta.id("textures/entity/servant_of_bone.png");
    private static final RenderType EYES = RenderType.eyes(Quinta.id("textures/entity/servant_of_bone_eyes.png"));

    public ServantRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(ModelLayers.SKELETON)), 0.5f);
        addLayer(new HumanoidArmorLayer<>(this, new Model(context.bakeLayer(ModelLayers.SKELETON_INNER_ARMOR)),
                new Model(context.bakeLayer(ModelLayers.SKELETON_OUTER_ARMOR)), context.getModelManager()));
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(ServantEntity servant) {
        return TEXTURE;
    }

    /** It sits on the ground, and not in the air above it. */
    @Override
    protected void setupRotations(ServantEntity servant, PoseStack pose, float age, float yaw, float partialTick) {
        super.setupRotations(servant, pose, age, yaw, partialTick);
        if (servant.isInSittingPose()) pose.translate(0, -0.6, 0);
    }

    public static class Model extends HumanoidModel<ServantEntity> {
        Model(ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(ServantEntity servant, float walk, float speed, float age, float yaw, float pitch) {
            riding |= servant.isInSittingPose();
            super.setupAnim(servant, walk, speed, age, yaw, pitch);
        }

        /** Its arms are thin. */
        @Override
        public void translateToHand(HumanoidArm side, PoseStack pose) {
            ModelPart arm = getArm(side);
            float shift = side == HumanoidArm.RIGHT ? 1 : -1;
            arm.x += shift;
            arm.translateAndRotate(pose);
            arm.x -= shift;
        }
    }
}
