package quinta;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

public class CondenserMenu extends AbstractContainerMenu {
    public static final int TARGET = 0, TARGET_X = 108, TARGET_Y = 60;
    private static final int FIRST_OUTPUT = 1 + CondenserBlockEntity.INPUTS, FIRST_INVENTORY = 1 + CondenserBlockEntity.SLOTS;
    private static final int INVENTORY_X = 35, INVENTORY_Y = 146;

    private final CondenserBlockEntity condenser;
    private final SimpleContainer target = new SimpleContainer(1);
    private final ContainerData stored;

    /** Client side: contents arrive from the server. */
    public CondenserMenu(int id, Inventory inventory) {
        this(id, inventory, null, new ItemStackHandler(CondenserBlockEntity.SLOTS) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return slot < CondenserBlockEntity.INPUTS && Values.sellValue(stack) > 0;
            }
        }, new SimpleContainerData(LongData.PARTS + 1));
    }

    public CondenserMenu(int id, Inventory inventory, CondenserBlockEntity condenser) {
        this(id, inventory, condenser, condenser.items(), new ContainerData() {
            @Override
            public int get(int part) {
                return part == LongData.PARTS ? condenser.collectors() : LongData.part(condenser.stored(), part);
            }

            @Override
            public void set(int part, int value) {}

            @Override
            public int getCount() {
                return LongData.PARTS + 1;
            }
        });
    }

    private CondenserMenu(int id, Inventory inventory, CondenserBlockEntity condenser, ItemStackHandler items,
                          ContainerData stored) {
        super(Quinta.CONDENSER_MENU.get(), id);
        this.condenser = condenser;
        this.stored = stored;
        showTarget();
        addSlot(new Slot(target, 0, TARGET_X, TARGET_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                return false;
            }

            /** The screen draws its own light around round slots. */
            @Override
            public boolean isHighlightable() {
                return false;
            }
        });
        for (int side = 0; side < 2; side++) {
            for (int i = 0; i < CondenserBlockEntity.INPUTS; i++) {
                addSlot(new SlotItemHandler(items, side * CondenserBlockEntity.INPUTS + i, 21 + side * 120 + i % 4 * 18,
                        47 + i / 4 * 18));
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, 9 + row * 9 + col, INVENTORY_X + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, INVENTORY_X + col * 18, INVENTORY_Y + 58));
        addDataSlots(stored);
    }

    public long stored() {
        return LongData.whole(stored, 0);
    }

    /** How many Light Collectors bring Quint here. */
    public int collectors() {
        return stored.get(LongData.PARTS);
    }

    public Item target() {
        return target.getItem(0).getItem();
    }

    private void showTarget() {
        if (condenser != null) {
            target.setItem(0, condenser.target() == Items.AIR ? ItemStack.EMPTY : new ItemStack(condenser.target()));
        }
    }

    @Override
    public void broadcastChanges() {
        showTarget();
        super.broadcastChanges();
    }

    /** Clicking the target slot only copies what the player holds, or clears it with an empty hand. */
    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (slot != TARGET) {
            super.clicked(slot, button, type, player);
        } else if (type == ClickType.PICKUP && condenser != null) {
            ItemStack held = getCarried();
            if (held.isEmpty()) condenser.setTarget(Items.AIR);
            else if (Values.of(held.getItem()) > 0) condenser.setTarget(held.getItem());
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (index == TARGET || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < FIRST_INVENTORY ? moveItemStackTo(stack, FIRST_INVENTORY, slots.size(), true)
                : moveItemStackTo(stack, 1, FIRST_OUTPUT, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return condenser == null || stillValid(ContainerLevelAccess.create(condenser.getLevel(), condenser.getBlockPos()),
                player, Quinta.CONDENSER.get());
    }
}
