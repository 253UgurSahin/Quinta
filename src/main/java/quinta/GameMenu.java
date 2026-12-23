package quinta;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/** What the menus of the games share. They have no slots, because they only play for Quint. */
public abstract class GameMenu extends AbstractContainerMenu {
    /** The one that the player at this computer has open. */
    private static GameMenu shown;

    private final Player player;
    private final BlockPos pos;
    private int ticks;
    /** On the client: what the player had bet and won in the last game, or -1 when there was none yet. */
    private long bet = -1, win;
    /** An outcome has arrived, and the game begins to move before this moment. */
    private long expected;
    /** To see when a new game begins. */
    private float lastTime = Float.MAX_VALUE;

    GameMenu(MenuType<?> type, int id, Inventory inventory, BlockPos pos) {
        super(type, id);
        this.player = inventory.player;
        this.pos = pos;
        if (player.level().isClientSide) shown = this;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (shown == this) shown = null;
    }

    /** The game itself, on both sides, or null when it is gone. */
    public GameBlockEntity game() {
        return player.level().getBlockEntity(pos) instanceof GameBlockEntity game && !game.isRemoved() ? game : null;
    }

    /** On the client. This comes before the balance changes and before the game begins to move. */
    static void arrived(Net.Outcome outcome) {
        if (shown == null) return;
        shown.bet = outcome.bet();
        shown.win = outcome.win();
        shown.expected = Util.getMillis() + 1000;
    }

    /** Whether the outcome is known, but not to the player. */
    public boolean isMoving() {
        GameBlockEntity game = game();
        boolean moving = game != null && game.isMoving();
        float time = moving ? game.time(0) : Float.MAX_VALUE;
        // Others play without this player, who has nothing to do with the last outcome any more.
        if (time < lastTime && expected == 0) bet = -1;
        if (moving) expected = 0;
        lastTime = time;
        return moving || Util.getMillis() < expected;
    }

    /** Whether this player took part in the last game. */
    public boolean hasPlayed() {
        return bet >= 0;
    }

    public long lastBet() {
        return bet;
    }

    public long lastWin() {
        return win;
    }

    /** What the balance looks like to the player, who should not see the win too early. */
    public long balance() {
        return Math.max(0, ClientWallet.balance() - (isMoving() && hasPlayed() ? win : 0));
    }

    /** Light Collectors nearby bring their Quint, like at an Exchange Table. */
    @Override
    public void broadcastChanges() {
        if (player instanceof ServerPlayer && ticks++ % 20 == 0) Nearby.collect(player, pos);
        super.broadcastChanges();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return game() != null && Settings.gamesAreOn()
                && stillValid(ContainerLevelAccess.create(player.level(), pos), player, game().getBlockState().getBlock());
    }
}
