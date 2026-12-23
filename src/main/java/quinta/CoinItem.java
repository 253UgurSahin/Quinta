package quinta;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Quint that can change hands. Using a coin adds it to the balance, wherever the player is. */
public class CoinItem extends Item {
    public CoinItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack coins = player.getItemInHand(hand);
        long value = Values.sellValue(coins);
        if (value <= 0) return InteractionResultHolder.pass(coins);
        if (!level.isClientSide) {
            int count = player.isSecondaryUseActive() ? coins.getCount() : 1;
            Wallet wallet = Wallet.of(player);
            wallet.sell(player, coins.split(count));
            player.displayClientMessage(Component.translatable("message.quinta.collected", Values.format(value * count),
                    Values.format(wallet.balance())), true);
            level.playSound(null, player, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.4f, 1.3f);
        }
        return InteractionResultHolder.sidedSuccess(coins, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.quinta.coin").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.quinta.coin.stack").withStyle(ChatFormatting.GRAY));
    }
}
