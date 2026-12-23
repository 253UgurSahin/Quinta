package quinta.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.phys.Vec3;

/** A spark of Quint on its way from one block to another. It flies in a curve and gets smaller at the end. */
final class SparkParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final Vec3 from, way;
    private final double height;

    /** The last three numbers say how far it goes. */
    SparkParticle(ClientLevel level, double x, double y, double z, double toX, double toY, double toZ, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        from = new Vec3(x, y, z);
        way = new Vec3(toX, toY, toZ);
        height = 0.4 + way.length() * 0.12 + random.nextDouble() * 0.3;
        lifetime = 14 + (int) (way.length() * 2.5);
        quadSize = 0.13f;
        hasPhysics = false;
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        double part = (double) age / lifetime;
        x = from.x + way.x * part;
        y = from.y + way.y * part + height * 4 * part * (1 - part);
        z = from.z + way.z * part;
        // The last of the four pictures is only for the very end.
        setSprite(sprites.get((int) (part * part * part * 100), 100));
    }

    @Override
    protected int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }
}
