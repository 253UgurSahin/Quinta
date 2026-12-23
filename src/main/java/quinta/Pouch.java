package quinta;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;

import java.util.Locale;

/** The kinds of pouches, each named after its metal. Every kind opens a hidden pocket of its own. */
public enum Pouch {
    COPPER(2), IRON(3), GOLDEN(4), DIAMOND(5), EMERALD(6);

    public final int rows;

    Pouch(int rows) {
        this.rows = rows;
    }

    public int slots() {
        return rows * 9;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Pouches do not fit in it: someone who puts away their only pouch could not open it any more. */
    ItemStackHandler newPocket() {
        return new ItemStackHandler(slots()) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return !(stack.getItem() instanceof PouchItem);
            }
        };
    }
}
