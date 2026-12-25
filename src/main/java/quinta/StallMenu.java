package quinta;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

/** A Market Stall. The owner fills it and sets the prices, everyone else can only buy. The Night Trader sells with it too. */
public class StallMenu extends AbstractContainerMenu {
    public static final int GOODS = StallBlockEntity.SLOTS, COLUMNS = 4;
    public static final int GOODS_X = 36, GOODS_Y = 40, STEP_X = 48, STEP_Y = 31;
    private static final int INVENTORY_X = 35, INVENTORY_Y = 152;
    private static final int EARNED = GOODS * LongData.PARTS;

    private final Shop stall;
    private final Player player;
    private final boolean mine;
    private final String ownerName;
    private final ContainerData data;
    /** The prices this customer has seen. */
    private final int revision;
    /** What the owner got since the menu opened. */
    private long earned;

    /** Client side: contents arrive from the server. */
    public StallMenu(int id, Inventory inventory, boolean mine, String ownerName) {
        this(id, inventory, null, mine, ownerName, new ItemStackHandler(GOODS), new SimpleContainerData(EARNED + LongData.PARTS));
    }

    public StallMenu(int id, Inventory inventory, Shop stall, boolean mine) {
        this(id, inventory, stall, mine, "", stall.goods(), null);
    }

    private StallMenu(int id, Inventory inventory, Shop stall, boolean mine, String ownerName, ItemStackHandler goods,
                      ContainerData received) {
        super(Quinta.STALL_MENU.get(), id);
        this.stall = stall;
        this.player = inventory.player;
        this.mine = mine;
        this.ownerName = ownerName;
        this.revision = stall == null ? 0 : stall.revision();
        this.data = received != null ? received : new ContainerData() {
            @Override
            public int get(int index) {
                long amount = index < EARNED ? stall.price(index / LongData.PARTS) : earned;
                return LongData.part(amount, index % LongData.PARTS);
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return EARNED + LongData.PARTS;
            }
        };
        for (int slot = 0; slot < GOODS; slot++) {
            addSlot(new SlotItemHandler(goods, slot, GOODS_X + slot % COLUMNS * STEP_X, GOODS_Y + slot / COLUMNS * STEP_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return mine && super.mayPlace(stack);
                }

                @Override
                public boolean mayPickup(Player player) {
                    return mine && super.mayPickup(player);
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

    /** Whether the player who has it open is the owner. */
    public boolean isMine() {
        return mine;
    }

    /** Whether this is the Night Trader and not a stall. Only a stall has an owner with a name. */
    public boolean isOnTheRoad() {
        return !mine && ownerName.isEmpty();
    }

    public String ownerName() {
        return ownerName;
    }

    /** Quint for each item in this slot, or 0 when they are not for sale. */
    public long price(int slot) {
        return LongData.whole(data, slot * LongData.PARTS);
    }

    public long earned() {
        return LongData.whole(data, EARNED);
    }

    /** For the owner only. */
    public void setPrice(int slot, long price) {
        if (mine && slot >= 0 && slot < GOODS) ((StallBlockEntity) stall).setPrice(slot, price);
    }

    @Override
    public void broadcastChanges() {
        if (mine && stall instanceof StallBlockEntity own) {
            long amount = own.takeEarnings();
            if (amount > 0) {
                earned = Values.saturatedAdd(earned, amount);
                Wallet.of(player).add(player, amount);
            }
        }
        super.broadcastChanges();
    }

    /** Customers click on the goods to buy: one on the cursor, or with shift as much of the stack as they can pay. */
    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (mine || slot < 0 || slot >= GOODS) {
            super.clicked(slot, button, type, player);
        } else if (stall != null && player instanceof ServerPlayer buyer && (type == ClickType.PICKUP || type == ClickType.QUICK_MOVE)) {
            stall.sell(this, buyer, slot, type == ClickType.QUICK_MOVE);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !mine) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < GOODS ? moveItemStackTo(stack, GOODS, slots.size(), true) : moveItemStackTo(stack, 0, GOODS, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!mine || stall == null) return;
        for (int slot = 0; slot < GOODS; slot++) {
            ItemStack stack = stall.goods().getStackInSlot(slot);
            if (!stack.isEmpty() && stall.price(slot) > 0) Feat.OFFER.done(player, stack, stack.getCount());
        }
    }

    /** When the owner changes something, the customers have to look again before they buy. */
    @Override
    public boolean stillValid(Player player) {
        return stall == null || (mine || revision == stall.revision()) && stall.isOpenTo(player);
    }
}
