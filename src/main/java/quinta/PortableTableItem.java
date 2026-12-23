package quinta;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** A folding Exchange Table, to buy and sell anywhere. */
public class PortableTableItem extends Item {
    public PortableTableItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide) {
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new Menu(id, inventory),
                    Component.translatable("block.quinta.exchange_table")));
            level.playSound(null, player, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 1f);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.quinta.portable_table").withStyle(ChatFormatting.GRAY));
    }

    private static boolean isTable(ItemStack stack) {
        return stack.getItem() instanceof PortableTableItem;
    }

    /** The same menu, but there is no table in the world that belongs to it. */
    public static class Menu extends ExchangeMenu {
        public Menu(int id, Inventory inventory) {
            super(Quinta.PORTABLE_EXCHANGE_MENU.get(), id, inventory, ContainerLevelAccess.NULL);
        }

        /** Does not buy itself: one wrong click far from home, and there would be no table to buy it back at. */
        @Override
        protected boolean buys(ItemStack stack) {
            return !isTable(stack) && super.buys(stack);
        }

        /** Stays open as long as the player carries the table. */
        @Override
        public boolean stillValid(Player player) {
            return isTable(getCarried()) || player.getInventory().hasAnyMatching(PortableTableItem::isTable);
        }
    }
}
