package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** Somebody who sleeps in a coffin until a player opens it. When there is nobody left to fight, they lie down again. */
public abstract class BossEntity extends Monster {
    /** Without anybody this near for this long it is over, and nobody gets further away from the coffin than this. */
    private static final int NEAR = 48, PATIENCE = 20 * 20, LEASH = 24;

    private static final EntityDataAccessor<Boolean> AIMING = SynchedEntityData.defineId(BossEntity.class, EntityDataSerializers.BOOLEAN);

    private final ServerBossEvent bar;
    /** The coffin. */
    private BlockPos home;
    private int alone;
    /** Counts down to the next trick, and once it has begun to the moment that it strikes. */
    private int rest = 80, aim;

    BossEntity(EntityType<? extends BossEntity> type, Level level, BossEvent.BossBarColor color) {
        super(type, level);
        bar = new ServerBossEvent(getDisplayName(), color, BossEvent.BossBarOverlay.NOTCHED_10);
        bar.setDarkenScreen(true);
        xpReward = 60;
        setPersistenceRequired();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(AIMING, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    void setHome(BlockPos coffin) {
        home = coffin;
    }

    /** Below half of its health a boss gets angry. */
    boolean isAngry() {
        return getHealth() < getMaxHealth() / 2;
    }

    // ---- the fight ----

    /** Ticks between two tricks. */
    abstract int pause();

    /** Begins a trick, and returns how many ticks of warning there are before it strikes. */
    abstract int aim(ServerLevel level, LivingEntity target);

    /** While everybody can still get away. */
    void warn(ServerLevel level, int ticks) {}

    abstract void strike(ServerLevel level, LivingEntity target);

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bar.setProgress(getHealth() / getMaxHealth());
        ServerLevel level = (ServerLevel) level();
        AABB around = getBoundingBox().inflate(NEAR);
        boolean somebody = level.players().stream().anyMatch(p -> p.isAlive() && !p.isSpectator() && !p.isCreative() && around.contains(p.position()));
        alone = somebody ? 0 : alone + 1;
        if (alone > PATIENCE || level.getDifficulty() == Difficulty.PEACEFUL) {
            layDown(level);
            return;
        }
        if (home != null && !home.closerToCenterThan(position(), LEASH)) {
            level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(0.5), getZ(), 30, 0.3, 0.6, 0.3, 0.02);
            teleportTo(home.getX() + 0.5, home.getY() + 1, home.getZ() + 0.5);
        }
        LivingEntity target = getTarget();
        if (aim > 0) {
            getNavigation().stop();
            warn(level, aim);
            if (--aim == 0) {
                entityData.set(AIMING, false);
                strike(level, target);
            }
        } else if (target != null && --rest <= 0) {
            rest = isAngry() ? pause() * 2 / 3 : pause();
            aim = aim(level, target);
            entityData.set(AIMING, true);
        }
    }

    /** Arms up, so that everybody can see it coming. */
    public boolean isAiming() {
        return entityData.get(AIMING);
    }

    /** Everybody within this distance who is no friend. */
    List<LivingEntity> enemiesWithin(double far) {
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(far, 1.5, far),
                other -> other != this && !Minions.isMinion(other) && distanceToSqr(other) <= far * far * 1.4 && canAttack(other)
                        && !(other instanceof Mob mob && mob.getTarget() == null));
    }

    /** Back to sleep, and as good as new the next time. */
    private void layDown(ServerLevel level) {
        Minions.dismiss(this);
        if (home != null && level.getBlockState(home).getBlock() instanceof CoffinBlock) CoffinBlock.close(level, home);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(0.5), getZ(), 40, 0.4, 0.8, 0.4, 0.02);
        discard();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level) {
            Minions.dismiss(this);
            level.sendParticles(ParticleTypes.SOUL, getX(), getY(0.5), getZ(), 60, 0.5, 1, 0.5, 0.1);
        }
    }

    // ---- not like other monsters ----

    /** Those who were called shoot over its shoulder, and not everybody can aim. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return !(source.getEntity() != null && Minions.isMinion(source.getEntity())) && super.hurt(source, amount);
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return effect.getEffect() != MobEffects.MOVEMENT_SLOWDOWN && effect.getEffect() != MobEffects.WEAKNESS && super.canBeAffected(effect);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    /** It goes back into the coffin instead. */
    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public boolean canChangeDimensions() {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public MobType getMobType() {
        return MobType.UNDEAD;
    }

    // ---- the bar at the top of the screen ----

    @Override
    public void setCustomName(Component name) {
        super.setCustomName(name);
        bar.setName(getDisplayName());
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) tag.put("Home", NbtUtils.writeBlockPos(home));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        home = tag.contains("Home") ? NbtUtils.readBlockPos(tag.getCompound("Home")) : null;
        if (hasCustomName()) bar.setName(getDisplayName());
    }
}
