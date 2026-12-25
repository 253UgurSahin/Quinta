package quinta;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class CofferMenu extends AbstractContainerMenu {
    /** For clickMenuButton. */
    public static final int TURN_KEY = 0, SORT = 1;
    private static final int MIDDLE_Y = 85, INVENTORY_Y = 152;

    private final Coffer kind;
    private final Container items;
    private final boolean mine;
    private final String owner;
    private final DataSlot locked;

    /** Client side: contents arrive from the server. */
    public CofferMenu(int id, Inventory inventory, Coffer kind, boolean mine, String owner) {
        this(id, inventory, kind, new SimpleContainer(kind.slots()), mine, owner);
    }

    public CofferMenu(int id, Inventory inventory, Coffer kind, Container items, boolean mine, String owner) {
        super(Quinta.COFFER_MENU.get(), id);
        this.kind = kind;
        this.items = items;
        this.mine = mine;
        this.owner = owner;
        checkContainerSize(items, kind.slots());
        items.startOpen(inventory.player);
        int width = width(kind);
        for (int slot = 0; slot < kind.slots(); slot++) {
            addSlot(new Slot(items, slot, width / 2 - kind.columns * 9 + 1 + slot % kind.columns * 18,
                    MIDDLE_Y - kind.rows * 9 + slot / kind.columns * 18));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, 9 + row * 9 + col, width / 2 - 80 + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, width / 2 - 80 + col * 18, INVENTORY_Y + 58));
        locked = addDataSlot(items instanceof CofferBlockEntity chest ? new DataSlot() {
            @Override
            public int get() {
                return chest.isLocked() ? 1 : 0;
            }

            @Override
            public void set(int value) {}
        } : DataSlot.standalone());
    }

    /** How wide the picture of this chest is. */
    public static int width(Coffer kind) {
        return switch (kind) {
            case COPPER, IRON, GOLDEN -> 232;
            case DIAMOND -> 240;
            case EMERALD -> 276;
        };
    }

    public Coffer kind() {
        return kind;
    }

    /** The chest itself, on the server. */
    Container chest() {
        return items;
    }

    public boolean isLocked() {
        return locked.get() != 0;
    }

    /** Whether this player can lock it. */
    public boolean isMine() {
        return mine;
    }

    public String owner() {
        return owner;
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (button == SORT) {
            sort(items);
            player.playNotifySound(SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.BLOCKS, 0.8f, 1);
            return true;
        }
        if (button != TURN_KEY || !mine) return false;
        if (items instanceof CofferBlockEntity chest) chest.turnKey(player);
        return true;
    }

    /** Makes full stacks, and puts them in the order the game itself has, where things of one kind are together. */
    private static void sort(Container items) {
        List<ItemStack> sorted = new ArrayList<>();
        for (int slot = 0; slot < items.getContainerSize(); slot++) {
            ItemStack rest = items.getItem(slot).copy();
            for (ItemStack stack : sorted) {
                int moved = Math.min(rest.getCount(), stack.getMaxStackSize() - stack.getCount());
                if (moved <= 0 || !ItemStack.isSameItemSameTags(stack, rest)) continue;
                stack.grow(moved);
                rest.shrink(moved);
            }
            if (!rest.isEmpty()) sorted.add(rest);
        }
        sorted.sort(Comparator.comparingInt((ItemStack stack) -> Item.getId(stack.getItem()))
                .thenComparing(stack -> String.valueOf(stack.getTag())).thenComparingInt(stack -> -stack.getCount()));
        for (int slot = 0; slot < items.getContainerSize(); slot++) {
            ItemStack stack = slot < sorted.size() ? sorted.get(slot) : ItemStack.EMPTY;
            if (!ItemStack.matches(stack, items.getItem(slot))) items.setItem(slot, stack);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        int size = kind.slots();
        boolean moved = index < size ? moveItemStackTo(stack, size, slots.size(), true) : moveItemStackTo(stack, 0, size, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return items.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        items.stopOpen(player);
    }
}
