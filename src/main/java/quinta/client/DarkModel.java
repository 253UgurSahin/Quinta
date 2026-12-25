package quinta.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import quinta.BossEntity;
import quinta.CountessEntity;
import quinta.NightTraderEntity;
import quinta.NosferatuEntity;
import quinta.Quinta;

/** The bodies of those who come at night: people, with long clothes, ears or hair. The textures are in scripts/night.py. */
final class DarkModel<T extends Mob> extends HumanoidModel<T> {
    static final ModelLayerLocation TRADER = layer("night_trader"), NOSFERATU = layer("nosferatu"), GRAVEKEEPER = layer("gravekeeper"),
            COUNTESS = layer("blood_countess");

    private final ModelPart skirt;

    DarkModel(ModelPart root) {
        super(root);
        skirt = body.hasChild("skirt") ? body.getChild("skirt") : null;
    }

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(Quinta.id(name), "main");
    }

    /** Everything is painted on a sheet of 128 by 64. The left half is laid out like the skin of a player, without a second layer. */
    private static MeshDefinition person(float wide) {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16).addBox(1 - wide, -2, -2, wide, 12, 4), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1, -2, -2, wide, 12, 4), PartPose.offset(5, 2, 0));
        return mesh;
    }

    /** A robe or a dress, which gets wider towards the ground. */
    private static void skirt(PartDefinition body, int width, int height, int depth) {
        body.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(64, 32).addBox(-width / 2f, 0, -depth / 2f, width, height, depth), PartPose.offset(0, 11.5f, 0));
    }

    static LayerDefinition trader() {
        MeshDefinition mesh = person(4);
        PartDefinition head = mesh.getRoot().getChild("head"), body = mesh.getRoot().getChild("body");
        head.addOrReplaceChild("hood", CubeListBuilder.create().texOffs(64, 0).addBox(-4.5f, -8.8f, -4.6f, 9, 10, 9), PartPose.ZERO);
        head.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(100, 0).addBox(-2, -2, 0, 4, 4, 4), PartPose.offsetAndRotation(0, -7, 4, -0.5f, 0, 0));
        // What there is to sell, and a bedroll on top of it.
        body.addOrReplaceChild("pack", CubeListBuilder.create().texOffs(0, 34).addBox(-5, 0, 0, 10, 11, 6).texOffs(0, 52).addBox(-6, -4, 1, 12, 4, 4),
                PartPose.offset(0, 0.5f, 2.2f));
        skirt(body, 10, 12, 6);
        return LayerDefinition.create(mesh, 128, 64);
    }

    static LayerDefinition nosferatu() {
        MeshDefinition mesh = person(3);
        PartDefinition root = mesh.getRoot(), head = root.getChild("head");
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16).addBox(-2, -2, -2, 3, 12, 4)
                .texOffs(64, 0).addBox(-2, 10, -2, 3, 4, 4), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1, -2, -2, 3, 12, 4)
                .texOffs(64, 0).addBox(-1, 10, -2, 3, 4, 4), PartPose.offset(5, 2, 0));
        // It hears you long before it sees you.
        head.addOrReplaceChild("right_ear", CubeListBuilder.create().texOffs(80, 0).addBox(-3, -5, 0, 3, 6, 1), PartPose.offsetAndRotation(-4, -3, 0, 0, 0.5f, -0.35f));
        head.addOrReplaceChild("left_ear", CubeListBuilder.create().texOffs(80, 0).mirror().addBox(0, -5, 0, 3, 6, 1), PartPose.offsetAndRotation(4, -3, 0, 0, -0.5f, 0.35f));
        head.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(90, 0).addBox(-1, 0, -2, 2, 3, 2), PartPose.offset(0, -4, -4));
        return LayerDefinition.create(mesh, 128, 64);
    }

    static LayerDefinition gravekeeper() {
        MeshDefinition mesh = person(4);
        PartDefinition head = mesh.getRoot().getChild("head"), body = mesh.getRoot().getChild("body");
        head.addOrReplaceChild("hood", CubeListBuilder.create().texOffs(64, 0).addBox(-4.5f, -8.8f, -4.6f, 9, 10, 9), PartPose.ZERO);
        head.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(100, 0).addBox(-2, -2, 0, 4, 4, 4), PartPose.offsetAndRotation(0, -7, 4, -0.5f, 0, 0));
        // Shoulders of iron and bone.
        body.addOrReplaceChild("shoulders", CubeListBuilder.create().texOffs(0, 34).addBox(-9.5f, -1, -3, 19, 4, 6), PartPose.ZERO);
        skirt(body, 11, 11, 7);
        return LayerDefinition.create(mesh, 128, 64);
    }

    static LayerDefinition countess() {
        MeshDefinition mesh = person(3);
        PartDefinition head = mesh.getRoot().getChild("head"), body = mesh.getRoot().getChild("body");
        head.addOrReplaceChild("hair", CubeListBuilder.create().texOffs(64, 0).addBox(-4.5f, -8.6f, -4.2f, 9, 17, 9), PartPose.ZERO);
        head.addOrReplaceChild("crown", CubeListBuilder.create().texOffs(0, 34).addBox(-4.5f, -11, -4.5f, 9, 3, 9), PartPose.ZERO);
        // A high collar behind the neck.
        body.addOrReplaceChild("collar", CubeListBuilder.create().texOffs(0, 48).addBox(-6, -6, 0, 12, 7, 1), PartPose.offsetAndRotation(0, 0, 2.4f, -0.35f, 0, 0));
        skirt(body, 12, 12, 9);
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(T mob, float walk, float speed, float age, float yaw, float pitch) {
        super.setupAnim(mob, walk, speed, age, yaw, pitch);
        if (skirt != null) skirt.xRot = Mth.cos(walk * 0.66f) * 0.12f * speed;
        if (mob instanceof NosferatuEntity) {
            // Bent over, with its claws in front of it.
            float reach = mob.isAggressive() ? -1.5f : -0.6f;
            rightArm.xRot = reach + Mth.cos(age * 0.09f) * 0.08f - attackTime;
            leftArm.xRot = reach + Mth.sin(age * 0.09f) * 0.08f - attackTime;
            rightArm.yRot = -0.15f;
            leftArm.yRot = 0.15f;
        } else if (mob instanceof NightTraderEntity) {
            // Holds the lantern up.
            rightArm.xRot = -1.1f + Mth.cos(age * 0.06f) * 0.05f;
            rightArm.yRot = -0.2f;
        } else if (mob instanceof BossEntity boss && boss.isAiming()) {
            float shake = Mth.cos(age * 0.9f) * 0.06f;
            rightArm.xRot = -2.8f + shake;
            leftArm.xRot = -2.8f - shake;
            rightArm.zRot = -0.3f;
            leftArm.zRot = 0.3f;
        } else if (mob instanceof CountessEntity) {
            // She does not swing her arms like a farmer.
            rightArm.xRot *= 0.4f;
            leftArm.xRot *= 0.4f;
            rightArm.zRot = 0.18f;
            leftArm.zRot = -0.18f;
        }
    }
}
