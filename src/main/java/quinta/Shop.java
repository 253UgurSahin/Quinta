package quinta;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;

/** Something that sells its goods for Quint, with the menu of a Market Stall. */
interface Shop {
    ItemStackHandler goods();

    /** For each of the items in this slot, or 0 when they are not for sale. */
    long price(int slot);

    /** Goes up when a price changes. */
    int revision();

    boolean isOpenTo(Player player);

    /** Sells one, or as much of a stack as there is, the player can pay for and carry. */
    void sell(StallMenu menu, ServerPlayer buyer, int slot, boolean wholeStack);

    /** How many of this the player takes and pays for now. */
    static int buy(StallMenu menu, ServerPlayer buyer, ItemStack stack, long price, boolean wholeStack) {
        Wallet wallet = Wallet.of(buyer);
        if (stack.isEmpty() || price <= 0 || wallet.balance() < price) return 0;
        int wanted = (int) Math.min(wholeStack ? stack.getCount() : 1, wallet.balance() / price);
        int sold = ExchangeMenu.give(menu, buyer, stack.copyWithCount(wanted), wholeStack);
        return sold > 0 && wallet.spend(buyer, price * sold) ? sold : 0;
    }
}
