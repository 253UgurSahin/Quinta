package quinta;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

import java.util.List;

/** Opens the player's own hidden pocket. The items are kept with the player, so the pouch itself is always empty. */
public class PouchItem extends Item {
    private final Pouch pouch;

    public PouchItem(Pouch pouch) {
        super(new Properties().stacksTo(1));
        this.pouch = pouch;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer server) {
            NetworkHooks.openScreen(server, new SimpleMenuProvider((id, inventory, p) ->
                    new PouchMenu(id, inventory, pouch, Wallet.of(p).pocket(pouch)), getDescription()), buf -> buf.writeEnum(pouch));
            level.playSound(null, player, SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.PLAYERS, 0.8f, 1f);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.quinta.pouch.slots", pouch.slots()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.quinta.pouch.shared").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.quinta.pouch.safe").withStyle(ChatFormatting.GRAY));
    }
}
