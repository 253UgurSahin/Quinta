package quinta;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

/** The Alchemist's Furnace. The Quint in it is shown in a glass tube, which players can fill from their balance. */
public class SmelterMenu extends AbstractContainerMenu {
    /** For clickMenuButton: add Quint for a stack of items, or take out what is in it. */
    public static final int POUR = 0, EMPTY = 1;
    public static final int INPUT_X = 25, OUTPUT_X = 173, SLOT_Y = 50;
    private static final int FIRST_OUTPUT = SmelterBlockEntity.INPUTS, FIRST_INVENTORY = SmelterBlockEntity.SLOTS;
    private static final int INVENTORY_X = 35, INVENTORY_Y = 146;

    private final SmelterBlockEntity smelter;
    private final ContainerData data;

    /** Client side: contents arrive from the server. */
    public SmelterMenu(int id, Inventory inventory) {
        this(id, inventory, null, new ItemStackHandler(SmelterBlockEntity.SLOTS) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return slot < FIRST_OUTPUT && SmelterBlockEntity.canSmelt(inventory.player.level(), stack);
            }
        }, new SimpleContainerData(6));
    }

    public SmelterMenu(int id, Inventory inventory, SmelterBlockEntity smelter) {
        this(id, inventory, smelter, smelter.items(), new ContainerData() {
            @Override
            public int get(int index) {
                return index == 5 ? smelter.collectors() : index == 4 ? (int) (smelter.progress() * 1000)
                        : LongData.part(smelter.stored(), index);
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return 6;
            }
        });
    }

    private SmelterMenu(int id, Inventory inventory, SmelterBlockEntity smelter, ItemStackHandler items, ContainerData data) {
        super(Quinta.SMELTER_MENU.get(), id);
        this.smelter = smelter;
        this.data = data;
        for (int slot = 0; slot < SmelterBlockEntity.SLOTS; slot++) {
            int half = slot % FIRST_OUTPUT;
            boolean ready = slot >= FIRST_OUTPUT;
            addSlot(new SlotItemHandler(items, slot, (ready ? OUTPUT_X : INPUT_X) + half % 2 * 18, SLOT_Y + half / 2 * 18) {
                @Override
                public void onTake(Player player, ItemStack stack) {
                    super.onTake(player, stack);
                    if (smelter != null && ready) smelter.giveExperience(player.position());
                }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, 9 + row * 9 + col, INVENTORY_X + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, INVENTORY_X + col * 18, INVENTORY_Y + 58));
        addDataSlots(data);
    }

    public long stored() {
        return LongData.whole(data, 0);
    }

    /** How far the item in the fire is, from 0 to 1. */
    public float progress() {
        return data.get(4) / 1000f;
    }

    /** How many Light Collectors bring Quint here. */
    public int collectors() {
        return data.get(5);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (smelter == null) return button == POUR || button == EMPTY;
        if (button == POUR) smelter.pour(player);
        else if (button == EMPTY) Wallet.of(player).add(player, smelter.empty());
        else return false;
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < FIRST_INVENTORY ? moveItemStackTo(stack, FIRST_INVENTORY, slots.size(), true)
                : moveItemStackTo(stack, 0, FIRST_OUTPUT, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, before);
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return smelter == null || stillValid(ContainerLevelAccess.create(smelter.getLevel(), smelter.getBlockPos()),
                player, Quinta.SMELTER.get());
    }
}
