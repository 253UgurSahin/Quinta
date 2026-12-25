package quinta.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import quinta.Quinta;

/** Draws one of the dark models, with eyes that glow. */
final class DarkRenderer<T extends Mob> extends HumanoidMobRenderer<T, DarkModel<T>> {
    private final ResourceLocation texture;
    private final float size;

    DarkRenderer(EntityRendererProvider.Context context, ModelLayerLocation layer, String name, float size, float shadow) {
        super(context, new DarkModel<>(context.bakeLayer(layer)), shadow);
        this.size = size;
        texture = Quinta.id("textures/entity/" + name + ".png");
        RenderType eyes = RenderType.eyes(Quinta.id("textures/entity/" + name + "_eyes.png"));
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return eyes;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(T mob) {
        return texture;
    }

    @Override
    protected void scale(T mob, PoseStack pose, float partialTick) {
        pose.scale(size, size, size);
    }
}
