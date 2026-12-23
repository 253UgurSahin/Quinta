package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** While it burns, no monsters appear around it by themselves. Events asks here whether they may. */
public class WardCandleBlockEntity extends MagicCandleBlockEntity {
    /**
     * Where candles burn, and until when we can be sure of that. A candle that burns says so again every second, so
     * one that went out, was broken or is far from all players is forgotten without having to tell.
     */
    private static final Map<Level, Map<BlockPos, Long>> BURNING = new WeakHashMap<>();
    private static final int SURE = 40;

    /** Sixtieths of a Quint that it has burnt but not paid for yet. */
    private int owed;

    public WardCandleBlockEntity(BlockPos pos, BlockState state) {
        super(Quinta.WARD_CANDLE_ENTITY.get(), pos, state);
    }

    /** Whether a candle keeps monsters away from this place. */
    static boolean guards(ServerLevel level, BlockPos place) {
        Map<BlockPos, Long> burning = BURNING.get(level);
        if (burning == null || burning.isEmpty()) return false;
        long now = level.getGameTime();
        int range = Settings.wardRange();
        burning.values().removeIf(until -> until < now);
        for (BlockPos candle : burning.keySet()) {
            if (Math.abs(candle.getX() - place.getX()) <= range && Math.abs(candle.getY() - place.getY()) <= range
                    && Math.abs(candle.getZ() - place.getZ()) <= range) return true;
        }
        return false;
    }

    @Override
    long price(int seconds) {
        return Values.saturatedMultiply(Settings.wardPerMinute(), seconds) / 60;
    }

    @Override
    boolean canBurn() {
        return stored() > 0 || Settings.wardPerMinute() == 0;
    }

    @Override
    void shine(ServerLevel level) {
        BURNING.computeIfAbsent(level, key -> new HashMap<>()).put(worldPosition, level.getGameTime() + SURE);
        owed += Settings.wardPerMinute();
        burn(owed / 60);
        owed %= 60;
    }

    @Override
    long putOut() {
        if (BURNING.containsKey(level)) BURNING.get(level).remove(worldPosition);
        return super.putOut();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Owed", owed);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        owed = Math.max(0, Math.min(59, tag.getInt("Owed")));
    }
}
