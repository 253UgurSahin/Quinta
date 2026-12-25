package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Gets what is left when everything else around the collectors has enough, and hands it out again around itself. */
public class VesselBlockEntity extends BlockEntity implements TakesQuint {
    private long stored;
    private int sparks;

    public VesselBlockEntity(BlockPos pos, BlockState state) {
        super(Quinta.VESSEL_ENTITY.get(), pos, state);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, VesselBlockEntity vessel) {
        // Half a second after the collectors.
        if (level.getGameTime() % 20 == 10) vessel.work();
    }

    /** Vessels do not feed each other, or the same Quint would go back and forth. */
    void work() {
        List<TakesQuint> hungry = Nearby.find(level, worldPosition, TakesQuint.class);
        hungry.removeIf(block -> block instanceof VesselBlockEntity);
        Nearby.Shared shared = Nearby.share(stored, hungry);
        if (shared.left() == stored) return;
        stored = shared.left();
        Nearby.spark(level, worldPosition, shared.to(sparks++));
        changed();
    }

    @Override
    public long accept(long amount) {
        long accepted = Math.max(0, Math.min(amount, Settings.vesselRoom() - stored));
        if (accepted > 0) {
            stored += accepted;
            changed();
        }
        return accepted;
    }

    public long stored() {
        return stored;
    }

    long empty() {
        long amount = stored;
        stored = 0;
        changed();
        return amount;
    }

    private void changed() {
        setChanged();
        int filled = stored == 0 ? 0 : (int) Math.min(4, 1 + stored * 4 / (Settings.vesselRoom() + 1));
        if (getBlockState().getValue(VesselBlock.FILLED) != filled) level.setBlockAndUpdate(worldPosition, getBlockState().setValue(VesselBlock.FILLED, filled));
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("Stored", stored);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        stored = Math.max(0, tag.getLong("Stored"));
    }
}
