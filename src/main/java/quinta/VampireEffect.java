package quinta;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Fast, sees in the dark and drinks the blood of whoever it hits. The sun burns it, unless it wears something on its head. */
public class VampireEffect extends MobEffect {
    /** The part of the damage that comes back as health. */
    static final float DRINKS = 0.25f;

    public VampireEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x8C1020);
        addAttributeModifier(Attributes.MOVEMENT_SPEED, "7b0b5a2e-5d6c-4d8e-9f51-3a1f0c9d2b77", 0.2, AttributeModifier.Operation.MULTIPLY_TOTAL);
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return duration % 20 == 0;
    }

    @Override
    public void applyEffectTick(LivingEntity vampire, int amplifier) {
        if (vampire.level().isClientSide) return;
        // It flickers when there is little left, so there is always enough.
        vampire.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false, false));
        if (vampire instanceof Player player && (player.isCreative() || player.isSpectator())) return;
        if (!vampire.level().isDay() || vampire.isInWaterRainOrBubble() || !vampire.level().canSeeSky(net.minecraft.core.BlockPos.containing(vampire.getEyePosition()))) return;
        ItemStack hat = vampire.getItemBySlot(EquipmentSlot.HEAD);
        if (hat.isEmpty()) vampire.setSecondsOnFire(3);
        else if (hat.isDamageableItem() && vampire.getRandom().nextInt(4) == 0) {
            hat.hurtAndBreak(1, vampire, wearer -> wearer.broadcastBreakEvent(EquipmentSlot.HEAD));
        }
    }
}
