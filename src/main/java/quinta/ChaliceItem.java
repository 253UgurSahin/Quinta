package quinta;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/** The cup of the Blood Countess. A soul in it becomes blood, and blood makes well. */
public class ChaliceItem extends Item {
    static final float HEALS = 8;
    private static final int REST = 200;

    public ChaliceItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean hasSoul = player.getAbilities().instabuild || player.getInventory().countItem(Quinta.SOUL.get()) > 0;
        if (!hasSoul) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.quinta.chalice.empty"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (player.getHealth() >= player.getMaxHealth()) return InteractionResultHolder.pass(stack);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity drinker) {
        if (level.isClientSide || !(drinker instanceof Player player)) return stack;
        if (!player.getAbilities().instabuild
                && ContainerHelper.clearOrCountMatchingItems(player.getInventory(), soul -> soul.is(Quinta.SOUL.get()), 1, false) == 0) return stack;
        player.heal(HEALS);
        player.getCooldowns().addCooldown(this, REST);
        level.playSound(null, player.blockPosition(), SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 1.5f, 0.8f);
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 24;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.quinta.blood_chalice").withStyle(ChatFormatting.GRAY));
    }
}
