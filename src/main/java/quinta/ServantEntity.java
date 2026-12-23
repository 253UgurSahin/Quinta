package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** A skeleton that serves whoever called it. It fights with what it holds, wears armor and gets well with bones. */
public class ServantEntity extends TamableAnimal {
    private static final float BONE_HEALS = 10;

    public ServantEntity(EntityType<? extends ServantEntity> type, Level level) {
        super(type, level);
        // More than 1 means that it always drops, without any damage.
        for (EquipmentSlot slot : EquipmentSlot.values()) setDropChance(slot, 2);
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(true);
    }

    static AttributeSupplier attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.ARMOR, 2).add(Attributes.FOLLOW_RANGE, 24).build();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(4, new OpenDoorGoal(this, true));
        goalSelector.addGoal(5, new FollowOwnerGoal(this, 1.1, 8, 3, false));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        targetSelector.addGoal(3, new HurtByTargetGoal(this));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false,
                mob -> mob instanceof Enemy && ((Mob) mob).getTarget() != null && ((Mob) mob).getTarget() == getOwner()));
    }

    /** It leaves creepers alone, and whoever serves the same player. */
    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        if (target instanceof Creeper || target instanceof OwnableEntity pet && pet.getOwner() == owner) return false;
        return !(target instanceof Player player && owner instanceof Player master && !master.canHarmPlayer(player));
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return super.canAttack(target) && !(target instanceof Creeper) && !isOwnedBy(target);
    }

    @Override
    public void aiStep() {
        updateSwingTime();
        super.aiStep();
    }

    // ---- what its owner can do with it ----

    private static boolean canHold(ItemStack stack) {
        return stack.getItem() instanceof TieredItem || stack.is(Items.SHIELD) || getEquipmentSlotForItem(stack).isArmor();
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!isOwnedBy(player)) return super.mobInteract(player, hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        boolean hungry = held.is(Items.BONE) && getHealth() < getMaxHealth();
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (hungry) {
            if (!player.getAbilities().instabuild) held.shrink(1);
            heal(BONE_HEALS);
            playSound(SoundEvents.BONE_BLOCK_PLACE, 1, 1.2f);
            ((ServerLevel) level()).sendParticles(ParticleTypes.HEART, getX(), getEyeY(), getZ(), 4, 0.3, 0.3, 0.3, 0);
        } else if (canHold(held)) {
            EquipmentSlot slot = getEquipmentSlotForItem(held);
            ItemStack old = getItemBySlot(slot);
            setItemSlot(slot, held.split(1));
            give(player, old);
        } else if (held.isEmpty() && player.isSecondaryUseActive()) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                give(player, getItemBySlot(slot));
                setItemSlot(slot, ItemStack.EMPTY);
            }
        } else {
            setOrderedToSit(!isOrderedToSit());
            jumping = false;
            navigation.stop();
            setTarget(null);
            playSound(SoundEvents.SKELETON_STEP, 1, 1);
        }
        return InteractionResult.SUCCESS;
    }

    private static void give(Player player, ItemStack stack) {
        if (!stack.isEmpty() && !player.getInventory().add(stack)) player.drop(stack, false);
    }

    // ---- it is dead already ----

    @Override
    public MobType getMobType() {
        return MobType.UNDEAD;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Override
    public boolean canMate(Animal other) {
        return false;
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        return null;
    }

    @Override
    public boolean shouldDropExperience() {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return isInSittingPose() ? null : SoundEvents.SKELETON_AMBIENT;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 400;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SKELETON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SKELETON_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.SKELETON_STEP, 0.15f, 1);
    }
}
