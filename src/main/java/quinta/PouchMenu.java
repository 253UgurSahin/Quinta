package quinta;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

public class PouchMenu extends AbstractContainerMenu {
    private static final int SLOTS_X = 35, MIDDLE_Y = 85, INVENTORY_Y = 152;

    private final Pouch pouch;

    /** Client side: contents arrive from the server. */
    public PouchMenu(int id, Inventory inventory, Pouch pouch) {
        this(id, inventory, pouch, pouch.newPocket());
    }

    public PouchMenu(int id, Inventory inventory, Pouch pouch, ItemStackHandler items) {
        super(Quinta.POUCH_MENU.get(), id);
        this.pouch = pouch;
        for (int slot = 0; slot < pouch.slots(); slot++) {
            addSlot(new SlotItemHandler(items, slot, SLOTS_X + slot % 9 * 18, MIDDLE_Y - pouch.rows * 9 + slot / 9 * 18));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, 9 + row * 9 + col, SLOTS_X + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, SLOTS_X + col * 18, INVENTORY_Y + 58));
    }

    public Pouch pouch() {
        return pouch;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        int size = pouch.slots();
        boolean moved = index < size ? moveItemStackTo(stack, size, slots.size(), true) : moveItemStackTo(stack, 0, size, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }

    /** Stays open as long as the player carries a pouch of this kind. */
    @Override
    public boolean stillValid(Player player) {
        Item item = Quinta.POUCHES.get(pouch).get();
        return getCarried().is(item) || player.getInventory().hasAnyMatching(stack -> stack.is(item));
    }
}
