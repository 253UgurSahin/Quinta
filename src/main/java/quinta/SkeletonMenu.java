package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;

/** At the One-Armed Skeleton. The number of a button is the number of the coin. */
public class SkeletonMenu extends GameMenu {
    /** Client side. */
    public SkeletonMenu(int id, Inventory inventory, BlockPos pos) {
        super(Quinta.SKELETON_MENU.get(), id, inventory, pos);
    }

    SkeletonMenu(int id, Inventory inventory, SkeletonBlockEntity skeleton) {
        this(id, inventory, skeleton.getBlockPos());
    }

    public SkeletonBlockEntity skeleton() {
        return game() instanceof SkeletonBlockEntity skeleton ? skeleton : null;
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        return button >= 0 && button < GameBlockEntity.COINS.length && player instanceof ServerPlayer server && skeleton() != null
                && skeleton().pull(server, GameBlockEntity.COINS[button]);
    }
}
