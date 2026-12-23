package quinta;

import net.minecraft.world.item.Item;

import java.util.LinkedHashSet;
import java.util.Set;

/** The client's copy of the player's wallet, only used to show things on screen. */
public final class ClientWallet {
    private static long balance;
    private static final Set<Item> LEARNED = new LinkedHashSet<>();
    /** Goes up with every newly learned item, so the screen knows when to refresh its list. */
    private static int revision;

    private ClientWallet() {}

    static void update(Net.WalletUpdate update) {
        balance = update.balance();
        if (update.reset()) LEARNED.clear();
        LEARNED.addAll(update.learned());
        if (update.reset() || !update.learned().isEmpty()) revision++;
    }

    public static long balance() {
        return balance;
    }

    public static Set<Item> learned() {
        return LEARNED;
    }

    public static int revision() {
        return revision;
    }
}
