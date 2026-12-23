package quinta;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;

/** Makes the monsters around glow, so that they can be seen through walls. */
public class EvilEyeEffect extends MobEffect {
    static final int RANGE = 32;

    public EvilEyeEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x7B3FC4);
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return duration % 20 == 0;
    }

    @Override
    public void applyEffectTick(LivingEntity seer, int amplifier) {
        if (seer.level().isClientSide) return;
        for (Mob monster : seer.level().getEntitiesOfClass(Mob.class, seer.getBoundingBox().inflate(RANGE), mob -> mob instanceof Enemy)) {
            monster.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, true, false, false));
        }
    }
}
