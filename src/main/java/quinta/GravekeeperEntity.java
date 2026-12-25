package quinta;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Watches over the dead in a crypt. He calls them from their graves, drags you towards him, and beats the ground with his scythe. */
public class GravekeeperEntity extends BossEntity {
    private static final int MOST_DEAD = 4;
    private static final double SLAM = 4.5;

    private enum Trick { DEAD, CHAIN, SLAM }

    private Trick trick = Trick.DEAD;

    public GravekeeperEntity(EntityType<? extends GravekeeperEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.WHITE);
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Quinta.SCYTHE.get()));
        setDropChance(EquipmentSlot.MAINHAND, 0);
    }

    /** The scythe adds its own damage to this. */
    static AttributeSupplier attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 140).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.ATTACK_DAMAGE, 1)
                .add(Attributes.ARMOR, 6).add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.FOLLOW_RANGE, 32).build();
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {}

    @Override
    int pause() {
        return 130;
    }

    @Override
    int aim(ServerLevel level, LivingEntity target) {
        double far = distanceTo(target);
        long dead = Minions.around(this).size();
        trick = far < SLAM && random.nextInt(3) > 0 ? Trick.SLAM : far > 7 && hasLineOfSight(target) ? Trick.CHAIN
                : dead < MOST_DEAD ? Trick.DEAD : Trick.SLAM;
        playSound(trick == Trick.SLAM ? SoundEvents.WITHER_SKELETON_AMBIENT : trick == Trick.CHAIN ? SoundEvents.CHAIN_PLACE : SoundEvents.EVOKER_PREPARE_SUMMON, 2, 0.6f);
        return trick == Trick.DEAD ? 25 : 20;
    }

    /** A ring on the ground shows how far the blow goes. */
    @Override
    void warn(ServerLevel level, int ticks) {
        if (trick == Trick.SLAM && ticks % 4 == 0) {
            for (int i = 0; i < 24; i++) {
                double angle = i * Math.PI / 12;
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX() + Math.cos(angle) * SLAM, getY() + 0.1, getZ() + Math.sin(angle) * SLAM, 1, 0, 0, 0, 0.01);
            }
        }
        if (trick == Trick.CHAIN && getTarget() != null) {
            Vec3 way = getTarget().getEyePosition().subtract(getEyePosition());
            for (int i = 1; i < 12; i++) {
                Vec3 at = getEyePosition().add(way.scale(i / 12.0));
                level.sendParticles(ParticleTypes.SMOKE, at.x, at.y - 0.3, at.z, 1, 0, 0, 0, 0);
            }
        }
    }

    @Override
    void strike(ServerLevel level, LivingEntity target) {
        swing(InteractionHand.MAIN_HAND);
        switch (trick) {
            case DEAD -> {
                for (int i = Minions.around(this).size(); i < (isAngry() ? MOST_DEAD : MOST_DEAD - 1); i++) riseDead(level, target);
            }
            case CHAIN -> {
                if (target == null || distanceTo(target) > 24 || !hasLineOfSight(target)) return;
                Vec3 way = position().subtract(target.position());
                target.setDeltaMovement(way.x * 0.17, 0.35 + Math.max(0, way.y * 0.1), way.z * 0.17);
                target.hurtMarked = true;
                playSound(SoundEvents.CHAIN_BREAK, 2, 0.7f);
            }
            case SLAM -> {
                for (LivingEntity enemy : enemiesWithin(SLAM)) {
                    if (!enemy.onGround() && enemy.getY() > getY() + 0.8) continue;
                    enemy.hurt(damageSources().mobAttack(this), 9);
                    enemy.setDeltaMovement(enemy.getDeltaMovement().add(0, 0.55, 0));
                    enemy.hurtMarked = true;
                }
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SOUL_SOIL.defaultBlockState()), getX(), getY() + 0.2, getZ(), 120, SLAM / 2, 0.1, SLAM / 2, 0.2);
                playSound(SoundEvents.GENERIC_EXPLODE, 1, 0.7f);
            }
        }
    }

    private void riseDead(ServerLevel level, LivingEntity target) {
        EntityType<? extends Mob> kind = random.nextInt(3) == 0 ? EntityType.SKELETON : EntityType.ZOMBIE;
        Mob dead = Minions.call(level, this, kind, 5, ParticleTypes.SOUL);
        if (dead == null) return;
        // Down here there is no sun, but an open gate lets some of it in.
        if (dead.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) dead.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        dead.setTarget(target);
        dead.playSound(SoundEvents.ROOTED_DIRT_BREAK, 1, 0.7f);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WITHER_SKELETON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WITHER_SKELETON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WITHER_SKELETON_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.6f;
    }
}
