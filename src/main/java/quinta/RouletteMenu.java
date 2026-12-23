package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;

import java.util.Map;

/** At the roulette table. The player puts chips on it on their own side, and sends them all at once. */
public class RouletteMenu extends GameMenu {
    private static final int WAITING = 0, HAS_BET = 1;

    private final Player player;
    private final ContainerData data = new SimpleContainerData(2);

    /** Client side: the numbers arrive from the server. */
    public RouletteMenu(int id, Inventory inventory, BlockPos pos) {
        super(Quinta.ROULETTE_MENU.get(), id, inventory, pos);
        player = inventory.player;
        addDataSlots(data);
    }

    RouletteMenu(int id, Inventory inventory, RouletteBlockEntity table) {
        this(id, inventory, table.getBlockPos());
    }

    public RouletteBlockEntity table() {
        return game() instanceof RouletteBlockEntity table ? table : null;
    }

    void bet(ServerPlayer player, Map<Integer, Long> bets) {
        if (table() != null) table().bet(player, bets);
        broadcastChanges();
    }

    @Override
    public void broadcastChanges() {
        if (player instanceof ServerPlayer && table() != null) {
            data.set(WAITING, table().waiting());
            data.set(HAS_BET, table().hasBet(player) ? 1 : 0);
        }
        super.broadcastChanges();
    }

    /** Ticks until the ball rolls, or 0 when nobody has bet yet. */
    public int waiting() {
        return data.get(WAITING);
    }

    /** Whether the bets of this player are on the table already. */
    public boolean hasBet() {
        return data.get(HAS_BET) != 0;
    }
}
