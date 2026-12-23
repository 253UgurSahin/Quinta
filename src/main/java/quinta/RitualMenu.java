package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The pages about all rituals. The number of a button is the number of the ritual that begins. */
public class RitualMenu extends AbstractContainerMenu {
    private static final int CANDLES = 0, PROBLEMS = 1, INVENTORY_X = 58, INVENTORY_Y = 156;

    private final BlockPos pos;
    private final Player player;
    private final MagicCircleBlockEntity circle;
    private final Component pet;
    private int ticks;
    private final ContainerData data = new SimpleContainerData(PROBLEMS + Ritual.values().length);

    /** Client side: the numbers arrive from the server. */
    public RitualMenu(int id, Inventory inventory, BlockPos pos, Component pet) {
        this(id, inventory, null, pos, pet);
    }

    RitualMenu(int id, Inventory inventory, MagicCircleBlockEntity circle) {
        this(id, inventory, circle, circle.getBlockPos(), Component.empty());
    }

    private RitualMenu(int id, Inventory inventory, MagicCircleBlockEntity circle, BlockPos pos, Component pet) {
        super(Quinta.RITUAL_MENU.get(), id);
        this.circle = circle;
        this.pos = pos;
        this.pet = pet;
        player = inventory.player;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, 9 + row * 9 + col, INVENTORY_X + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, INVENTORY_X + col * 18, INVENTORY_Y + 58));
        look();
        addDataSlots(data);
    }

    private void look() {
        if (circle == null) return;
        data.set(CANDLES, Ritual.burning(circle.getLevel(), pos).size());
        for (Ritual ritual : Ritual.values()) {
            data.set(PROBLEMS + ritual.ordinal(), MagicCircleBlockEntity.problem((ServerLevel) circle.getLevel(), player, ritual).ordinal());
        }
    }

    /** Light Collectors nearby bring their Quint, like at an Exchange Table. */
    @Override
    public void broadcastChanges() {
        if (circle != null && ticks++ % 20 == 0) Nearby.collect(player, pos);
        if (circle != null && circle.getLevel().getGameTime() % 10 == 0) look();
        super.broadcastChanges();
    }

    /** How many blocks with burning candles there are around the circle. */
    public int candles() {
        return data.get(CANDLES);
    }

    public Ritual.Problem problem(Ritual ritual) {
        return Ritual.Problem.values()[Math.min(Ritual.Problem.values().length - 1, data.get(PROBLEMS + ritual.ordinal()))];
    }

    /** The name of the pet that would return from death. */
    public Component pet() {
        return pet;
    }

    /** For the button, on the side of the player. */
    public boolean canBegin(Ritual ritual, long balance) {
        return problem(ritual) == Ritual.Problem.NONE && candles() >= ritual.candles && MagicCircleBlockEntity.canPay(player, ritual, balance);
    }

    /** The menu closes when it begins, so that the player can see it. */
    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (button < 0 || button >= Ritual.values().length) return false;
        if (circle == null || !circle.begin((ServerPlayer) player, Ritual.values()[button])) return false;
        ((ServerPlayer) player).closeContainer();
        return true;
    }

    /** Between the bag and the belt. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), before = stack.copy();
        if (!(index < 27 ? moveItemStackTo(stack, 27, 36, false) : moveItemStackTo(stack, 0, 27, false))) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return circle == null || stillValid(ContainerLevelAccess.create(circle.getLevel(), pos), player, Quinta.CIRCLE.get());
    }
}
