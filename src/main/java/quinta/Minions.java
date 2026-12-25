package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;

import java.util.List;

/** Those who come when a boss calls. They leave nothing behind, so nobody can live off them, and they go when the boss does. */
final class Minions {
    private static final String TAG = "QuintaMinion";

    private Minions() {}

    static boolean isMinion(Entity entity) {
        return entity.getPersistentData().getBoolean(TAG);
    }

    static List<Mob> around(LivingEntity boss) {
        return boss.level().getEntitiesOfClass(Mob.class, boss.getBoundingBox().inflate(40), mob -> mob.isAlive() && isMinion(mob));
    }

    /** One of these, somewhere near the boss. Returns null when there is no room. */
    static <T extends Mob> T call(ServerLevel level, LivingEntity boss, EntityType<T> type, double far, ParticleOptions dust) {
        for (int i = 0; i < 12; i++) {
            BlockPos pos = BlockPos.containing(boss.getX() + (level.random.nextDouble() * 2 - 1) * far, boss.getY() + 1, boss.getZ() + (level.random.nextDouble() * 2 - 1) * far);
            for (int down = 0; down < 3 && level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty(); down++) pos = pos.below();
            if (level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()
                    || !level.noCollision(type.getAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5))) continue;
            T mob = type.create(level);
            mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360, 0);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.MOB_SUMMONED, null, null);
            mob.getPersistentData().putBoolean(TAG, true);
            level.addFreshEntity(mob);
            level.sendParticles(dust, mob.getX(), mob.getY() + 0.2, mob.getZ(), 20, 0.3, 0.2, 0.3, 0.05);
            return mob;
        }
        return null;
    }

    static void dismiss(LivingEntity boss) {
        for (Mob mob : around(boss)) {
            mob.spawnAnim();
            mob.discard();
        }
    }
}
