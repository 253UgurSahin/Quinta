package quinta.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import quinta.Quinta;
import quinta.Skies;

/** The sky of a night with a Blood Moon. */
@Mod.EventBusSubscriber(modid = Quinta.ID, value = Dist.CLIENT)
public final class RedMoon {
    private static final ResourceLocation MOON = Quinta.id("textures/environment/blood_moon.png");
    /** How far somebody can see through the red mist, in blocks. */
    private static final float VIEW = 72;
    /** From nothing at all to completely red. It takes five seconds. */
    private static float now, before;

    private static final RandomSource RANDOM = RandomSource.create();
    /** Ticks until the next sound that nobody can explain. */
    private static int quiet = 200;

    private RedMoon() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        ClientLevel level = Minecraft.getInstance().level;
        before = now;
        if (level == null) now = before = 0;
        else now = Mth.approach(now, Skies.redHere && Skies.hasSun(level) ? 1 : 0, 0.01f);
        LocalPlayer player = Minecraft.getInstance().player;
        if (now == 1 && player != null && !Minecraft.getInstance().isPaused()) haunt(level, player);
    }

    /** Red ash falls, something moves in the dark, and whoever is badly hurt hears their own heart. */
    private static void haunt(ClientLevel level, LocalPlayer player) {
        for (int i = 0; i < 4; i++) {
            BlockPos pos = BlockPos.containing(player.getX() + RANDOM.nextGaussian() * 12, player.getEyeY() + 3 + RANDOM.nextInt(8), player.getZ() + RANDOM.nextGaussian() * 12);
            if (level.canSeeSky(pos)) level.addParticle(ParticleTypes.CRIMSON_SPORE, pos.getX(), pos.getY(), pos.getZ(), 0, 0, 0);
        }
        if (player.getHealth() <= 8 && player.isAlive() && level.getGameTime() % (player.getHealth() <= 4 ? 16 : 26) == 0) {
            level.playLocalSound(player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.AMBIENT, 1, 0.8f, false);
        }
        if (--quiet > 0) return;
        quiet = 260 + RANDOM.nextInt(500);
        SoundEvent[] sounds = {SoundEvents.AMBIENT_CAVE.value(), SoundEvents.WOLF_HOWL, SoundEvents.ENDERMAN_STARE, SoundEvents.GHAST_AMBIENT, SoundEvents.SOUL_ESCAPE,
                SoundEvents.WITCH_AMBIENT, SoundEvents.ZOMBIE_VILLAGER_AMBIENT};
        // Somewhere behind the player, and never where they look.
        double angle = Math.toRadians(player.getYRot()) - Math.PI / 2 + (RANDOM.nextDouble() - 0.5) * 2, far = 8 + RANDOM.nextDouble() * 8;
        level.playLocalSound(player.getX() + Math.cos(angle) * far, player.getY(), player.getZ() + Math.sin(angle) * far, sounds[RANDOM.nextInt(sounds.length)],
                SoundSource.AMBIENT, 0.7f, 0.45f + RANDOM.nextFloat() * 0.25f, false);
    }

    private static float strength(double partialTick) {
        return Mth.lerp((float) partialTick, before, now);
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.ComputeFogColor event) {
        float red = strength(event.getPartialTick());
        if (red == 0 || event.getCamera().getFluidInCamera() != FogType.NONE) return;
        event.setRed(Mth.lerp(red, event.getRed(), event.getRed() * 0.7f + 0.2f));
        event.setGreen(Mth.lerp(red, event.getGreen(), event.getGreen() * 0.4f));
        event.setBlue(Mth.lerp(red, event.getBlue(), event.getBlue() * 0.4f));
    }

    /** The night comes closer. */
    @SubscribeEvent
    public static void fogDistance(ViewportEvent.RenderFog event) {
        float red = strength(event.getPartialTick());
        if (red == 0 || event.getType() != FogType.NONE || event.getMode() != FogRenderer.FogMode.FOG_TERRAIN || event.getFarPlaneDistance() <= VIEW) return;
        event.setNearPlaneDistance(Mth.lerp(red, event.getNearPlaneDistance(), 8));
        event.setFarPlaneDistance(Mth.lerp(red, event.getFarPlaneDistance(), VIEW));
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void sky(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        ClientLevel level = Minecraft.getInstance().level;
        float red = strength(event.getPartialTick());
        if (red == 0 || level == null || event.getCamera().getFluidInCamera() != FogType.NONE) return;
        PoseStack pose = event.getPoseStack();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        veil(pose.last().pose(), 0.34f * red);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-90));
        pose.mulPose(Axis.XP.rotationDegrees(level.getTimeOfDay(event.getPartialTick()) * 360));
        RenderSystem.setShaderColor(1, 1, 1, red * (1 - level.getRainLevel(event.getPartialTick())));
        moon(pose.last().pose());
        pose.popPose();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    /** A box of thin red glass around the camera, behind everything but the sky. */
    private static void veil(Matrix4f pose, float alpha) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        float r = 60;
        float[][] sides = {{-r, -r, -r, r, -r, -r, r, r, -r, -r, r, -r}, {-r, -r, r, r, -r, r, r, r, r, -r, r, r}, {-r, -r, -r, -r, -r, r, -r, r, r, -r, r, -r},
                {r, -r, -r, r, -r, r, r, r, r, r, r, -r}, {-r, r, -r, r, r, -r, r, r, r, -r, r, r}, {-r, -r, -r, r, -r, -r, r, -r, r, -r, -r, r}};
        for (float[] side : sides) {
            for (int i = 0; i < 12; i += 3) buffer.vertex(pose, side[i], side[i + 1], side[i + 2]).color(0.42f, 0.02f, 0.04f, alpha).endVertex();
        }
        BufferUploader.drawWithShader(buffer.end());
    }

    private static void moon(Matrix4f pose) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, MOON);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.vertex(pose, -30, -99, 30).uv(0, 0).endVertex();
        buffer.vertex(pose, 30, -99, 30).uv(1, 0).endVertex();
        buffer.vertex(pose, 30, -99, -30).uv(1, 1).endVertex();
        buffer.vertex(pose, -30, -99, -30).uv(0, 1).endVertex();
        BufferUploader.drawWithShader(buffer.end());
    }
}
