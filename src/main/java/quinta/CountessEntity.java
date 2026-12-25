package quinta;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** A vampire of the old kind. She drinks what she hits, falls apart into bats, and makes it rain blood. */
public class CountessEntity extends BossEntity {
    static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.6f, 0.02f, 0.05f), 1.6f);
    /** The part of the damage she does that makes her well. */
    private static final float DRINKS = 0.6f;

    private enum Trick { BATS, RAIN, KISS }

    private Trick trick = Trick.BATS;

    public CountessEntity(EntityType<? extends CountessEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.RED);
    }

    static AttributeSupplier attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 120).add(Attributes.MOVEMENT_SPEED, 0.33).add(Attributes.ATTACK_DAMAGE, 7)
                .add(Attributes.ARMOR, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.4).add(Attributes.FOLLOW_RANGE, 32).build();
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hurt = super.doHurtTarget(target);
        if (hurt && target instanceof LivingEntity) drink((float) getAttributeValue(Attributes.ATTACK_DAMAGE) * DRINKS);
        return hurt;
    }

    private void drink(float amount) {
        heal(amount);
        if (level() instanceof ServerLevel level) level.sendParticles(BLOOD, getX(), getY(0.8), getZ(), 8, 0.3, 0.3, 0.3, 0);
        playSound(SoundEvents.GENERIC_DRINK, 1, 0.8f);
    }

    @Override
    int pause() {
        return 110;
    }

    @Override
    int aim(ServerLevel level, LivingEntity target) {
        int choice = random.nextInt(isAngry() ? 5 : 4);
        trick = distanceTo(target) > 8 || choice < 2 ? Trick.BATS : choice == 2 ? Trick.KISS : Trick.RAIN;
        playSound(trick == Trick.BATS ? SoundEvents.BAT_TAKEOFF : trick == Trick.RAIN ? SoundEvents.EVOKER_PREPARE_ATTACK : SoundEvents.VEX_CHARGE, 2, 0.7f);
        return trick == Trick.BATS ? 10 : 22;
    }

    @Override
    void warn(ServerLevel level, int ticks) {
        if (trick == Trick.KISS) level.sendParticles(BLOOD, getX(), getY(0.6), getZ(), 6, 0.6, 0.6, 0.6, 0);
        if (trick == Trick.BATS) level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(0.5), getZ(), 4, 0.3, 0.6, 0.3, 0.01);
        if (trick == Trick.RAIN && getTarget() != null && ticks % 3 == 0) {
            level.sendParticles(BLOOD, getTarget().getX(), getTarget().getY() + 0.1, getTarget().getZ(), 12, 1.2, 0.05, 1.2, 0);
        }
    }

    @Override
    void strike(ServerLevel level, LivingEntity target) {
        switch (trick) {
            case BATS -> flyAway(level, target);
            case RAIN -> {
                if (target != null) rain(level, target);
            }
            case KISS -> {
                // Whoever is still near is bitten by everything around her.
                for (LivingEntity enemy : enemiesWithin(4)) {
                    if (!enemy.hurt(damageSources().mobAttack(this), 6)) continue;
                    enemy.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100), this);
                    drink(6);
                }
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, getX(), getY(0.5), getZ(), 12, 2, 0.4, 2, 0);
                playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.6f);
            }
        }
    }

    /** She is gone in a cloud of bats, and stands behind whoever she wants. */
    private void flyAway(ServerLevel level, LivingEntity target) {
        for (int i = Minions.around(this).size(); i < 5; i++) Minions.call(level, this, EntityType.BAT, 2, ParticleTypes.SMOKE);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(0.5), getZ(), 25, 0.4, 0.8, 0.4, 0.02);
        if (target == null) return;
        Vec3 look = target.getLookAngle();
        for (int i = 0; i < 16; i++) {
            double far = 1.8 + i * 0.25, side = i == 0 ? 0 : random.nextDouble() * 4 - 2;
            if (randomTeleport(target.getX() - look.x * far + look.z * side, target.getY(), target.getZ() - look.z * far - look.x * side, false)) break;
        }
        lookAt(target, 360, 360);
        playSound(SoundEvents.BAT_TAKEOFF, 2, 0.6f);
        if (isAngry()) rain(level, target);
    }

    private void rain(ServerLevel level, LivingEntity target) {
        AreaEffectCloud pool = new AreaEffectCloud(level, target.getX(), target.getY(), target.getZ());
        pool.setOwner(this);
        pool.setRadius(2.6f);
        pool.setWaitTime(15);
        pool.setDuration(130);
        pool.setRadiusPerTick(-0.008f);
        pool.setParticle(BLOOD);
        pool.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1));
        level.addFreshEntity(pool);
        playSound(SoundEvents.BUCKET_EMPTY, 2, 0.5f);
    }

    /** She can stand in it herself. */
    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return effect.getEffect() != MobEffects.WITHER && super.canBeAffected(effect);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WITCH_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WITCH_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WITCH_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.8f;
    }
}
