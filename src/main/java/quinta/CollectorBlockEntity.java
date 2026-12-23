package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Makes Quint out of the light that falls on top of it: sunlight, or lamps underground. It feeds whatever needs Quint around it. */
public class CollectorBlockEntity extends BlockEntity implements MenuProvider {
    private long stored;
    /** Who put it down. Unknown for collectors from before version 0.7. */
    private UUID owner;
    /** Counts the sparks, because only one block gets one every second. */
    private int sparks;

    public CollectorBlockEntity(BlockPos pos, BlockState state) {
        super(Quinta.COLLECTOR_ENTITY.get(), pos, state);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, CollectorBlockEntity collector) {
        if (level.getGameTime() % 20 == 0 && state.getBlock() instanceof CollectorBlock block) collector.work(block);
    }

    void work(CollectorBlock block) {
        long before = stored;
        stored = Math.max(stored, Math.min(block.capacity(), stored + block.rate(level, worldPosition)));
        if (stored > 0) share(Nearby.find(level, worldPosition, TakesQuint.class));
        if (stored != before) setChanged();
    }

    /** Everyone gets as much as the others. What one of them has no room for goes to the rest. */
    private void share(List<TakesQuint> hungry) {
        List<TakesQuint> fed = new ArrayList<>();
        while (stored > 0 && !hungry.isEmpty()) {
            long part = Math.max(1, stored / hungry.size());
            hungry.removeIf(block -> {
                long taken = block.accept(Math.min(part, stored));
                stored -= taken;
                if (taken > 0 && !fed.contains(block)) fed.add(block);
                return taken == 0;
            });
        }
        if (!fed.isEmpty()) sparkTo(((BlockEntity) fed.get(sparks++ % fed.size())).getBlockPos());
    }

    /** Shows where the Quint goes. */
    void sparkTo(BlockPos place) {
        if (!(level instanceof ServerLevel server)) return;
        double x = place.getX() - worldPosition.getX(), y = place.getY() - worldPosition.getY() - 0.4, z = place.getZ() - worldPosition.getZ();
        server.sendParticles(Quinta.SPARK.get(), worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5,
                0, x, y, z, 1);
    }

    public long stored() {
        return stored;
    }

    public long empty() {
        long amount = stored;
        stored = 0;
        setChanged();
        return amount;
    }

    /** Quint per second at this moment. */
    long rate() {
        return ((CollectorBlock) getBlockState().getBlock()).rate(level, worldPosition);
    }

    void setOwner(Player player) {
        owner = player.getUUID();
        setChanged();
    }

    /** Whether this player gets the Quint without opening it. Everybody can open it, like a chest. */
    boolean belongsTo(Player player) {
        return owner == null || owner.equals(player.getUUID());
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new CollectorMenu(id, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("Stored", stored);
        if (owner != null) tag.putUUID("Owner", owner);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        stored = Math.max(0, tag.getLong("Stored"));
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
    }
}
