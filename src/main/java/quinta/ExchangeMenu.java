package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public class ExchangeMenu extends AbstractContainerMenu {
    public static final int SELL = 0, FORGET = 1, FIRST_INVENTORY = 2;
    public static final int SELL_X = 37, SELL_Y = 71, FORGET_X = 73, FORGET_Y = 89;
    private static final int INVENTORY_X = 57, INVENTORY_Y = 146;

    private final Container sell = new SimpleContainer(1);
    private final Player player;
    private final ContainerLevelAccess access;
    /** The Light Collectors that fill the balance here: how many, and how much that is per second. */
    private final ContainerData income = new SimpleContainerData(1 + LongData.PARTS);
    private int ticks;

    public ExchangeMenu(int id, Inventory inventory) {
        this(id, inventory, ContainerLevelAccess.NULL);
    }

    public ExchangeMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        this(Quinta.EXCHANGE_MENU.get(), id, inventory, access);
    }

    protected ExchangeMenu(MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access) {
        super(type, id);
        this.player = inventory.player;
        this.access = access;
        addSlot(new Slot(sell, 0, SELL_X, SELL_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return buys(stack);
            }

            /** The screen draws its own light around round slots. */
            @Override
            public boolean isHighlightable() {
                return false;
            }
        });
        addSlot(new Slot(new SimpleContainer(1), 0, FORGET_X, FORGET_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean isHighlightable() {
                return false;
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, 9 + row * 9 + col, INVENTORY_X + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, INVENTORY_X + col * 18, INVENTORY_Y + 58));
        }
        addDataSlots(income);
    }

    /** How many Light Collectors of this player are close enough to fill the balance. */
    public int collectors() {
        return income.get(0);
    }

    /** What those bring, per second. */
    public long income() {
        return LongData.whole(income, 1);
    }

    /** The Quint of the collectors around the table goes to the balance of their owner, as long as that player looks. */
    private void collect(ServerPlayer player) {
        BlockPos place = access.evaluate((level, pos) -> pos, player.blockPosition());
        Nearby.collect(player, place);
        List<CollectorBlockEntity> collectors = Nearby.collectorsOf(player, place);
        long rate = 0;
        for (CollectorBlockEntity collector : collectors) rate = Values.saturatedAdd(rate, collector.rate());
        income.set(0, collectors.size());
        LongData.put(income, 1, rate);
    }

    /** Whether the player can sell this here. */
    protected boolean buys(ItemStack stack) {
        return Values.sellValue(stack) > 0;
    }

    /** Runs every tick and after every click: whatever lies in the sell slot is turned into Quint. */
    @Override
    public void broadcastChanges() {
        if (player instanceof ServerPlayer server && ticks++ % 20 == 0) collect(server);
        ItemStack offered = sell.getItem(0);
        if (!offered.isEmpty() && player instanceof ServerPlayer) {
            if (Wallet.of(player).sell(player, offered)) sell.setItem(0, ItemStack.EMPTY);
        }
        super.broadcastChanges();
    }

    /** The forget slot never holds anything: clicking it with an item only takes that item off the player's list. */
    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (slot != FORGET) {
            super.clicked(slot, button, type, player);
        } else if (type == ClickType.PICKUP && player instanceof ServerPlayer && !getCarried().isEmpty()) {
            Wallet.of(player).forget(player, getCarried().getItem());
        }
    }

    /** Shift-click sells straight from the inventory. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index >= FIRST_INVENTORY && player instanceof ServerPlayer) {
            Slot slot = slots.get(index);
            if (slot.mayPickup(player) && buys(slot.getItem()) && Wallet.of(player).sell(player, slot.getItem())) {
                slot.set(ItemStack.EMPTY);
            }
        }
        return ItemStack.EMPTY;
    }

    /** Buys one item onto the cursor, or as much of a full stack as the player can pay for and carry. */
    public void take(ServerPlayer player, Item item, boolean wholeStack) {
        Wallet wallet = Wallet.of(player);
        long price = Values.of(item);
        if (price <= 0 || !wallet.knows(item) || wallet.balance() < price) return;

        int wanted = wholeStack ? (int) Math.min(new ItemStack(item).getMaxStackSize(), wallet.balance() / price) : 1;
        int bought = give(this, player, new ItemStack(item, wanted), wholeStack);
        wallet.spend(player, price * bought);
        if (bought > 0) Feat.BUY.done(player, new ItemStack(item), bought);
        broadcastChanges();
    }

    /** Puts one item on the cursor, or as many as fit in the inventory. Returns how many the player got. */
    static int give(AbstractContainerMenu menu, Player player, ItemStack stack, boolean toInventory) {
        int count = stack.getCount();
        if (toInventory) {
            player.getInventory().add(stack);
            return count - stack.getCount();
        }
        ItemStack carried = menu.getCarried();
        if (carried.isEmpty()) {
            menu.setCarried(stack);
        } else if (ItemStack.isSameItemSameTags(carried, stack) && carried.getCount() + count <= carried.getMaxStackSize()) {
            carried.grow(count);
        } else {
            return 0;
        }
        return count;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide) clearContainer(player, sell);
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, Quinta.TABLE.get());
    }
}
