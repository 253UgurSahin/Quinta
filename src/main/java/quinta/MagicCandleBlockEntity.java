package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** A candle that burns Quint instead of wax. What its light does is up to the kind of candle. */
public abstract class MagicCandleBlockEntity extends BlockEntity implements TakesQuint {
    /** A player adds an hour with every click, up to ten. A collector keeps enough in it for ten minutes. */
    static final int HOUR = 3600, MOST = 10 * HOUR, FROM_COLLECTOR = 600;

    private long stored;
    /** Somebody lit it. It is only out when there is no Quint in it, and goes on when there is again. */
    private boolean wanted;

    MagicCandleBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** What it burns in so many seconds, at most. */
    abstract long price(int seconds);

    /** Whether there is enough in it to go on. */
    abstract boolean canBurn();

    /** What the light does. Runs every second. */
    abstract void shine(ServerLevel level);

    static void serverTick(Level level, BlockPos pos, BlockState state, MagicCandleBlockEntity candle) {
        // Not all candles in the same tick.
        if (Math.floorMod(level.getGameTime() + pos.hashCode(), 20) != 0) return;
        boolean lit = candle.wanted && candle.canBurn();
        if (lit) candle.shine((ServerLevel) level);
        candle.showFlame(lit);
    }

    private void showFlame(boolean lit) {
        if (getBlockState().getValue(MagicCandleBlock.LIT) != lit) {
            level.setBlockAndUpdate(worldPosition, getBlockState().setValue(MagicCandleBlock.LIT, lit));
        }
    }

    /** Lights it and adds an hour from the balance of this player, or what they have. Returns how much that was. */
    long light(Player player) {
        long before = stored;
        stored += Math.max(0, Math.min(Math.min(price(HOUR), price(MOST) - stored), Wallet.of(player).balance()));
        // A few Quint that are not enough to burn on stay with the player.
        if (!canBurn()) stored = before;
        Wallet.of(player).spend(player, stored - before);
        wanted = true;
        setChanged();
        showFlame(canBurn());
        if (canBurn()) Feat.LIGHT_CANDLE.done(player, getBlockState().getBlock().asItem().getDefaultInstance(), 1);
        return stored - before;
    }

    /** Puts it out, and returns the Quint that was left. */
    long putOut() {
        long amount = stored;
        stored = 0;
        wanted = false;
        setChanged();
        return amount;
    }

    @Override
    public long accept(long amount) {
        long accepted = wanted ? Math.max(0, Math.min(amount, price(FROM_COLLECTOR) - stored)) : 0;
        if (accepted > 0) {
            stored += accepted;
            setChanged();
        }
        return accepted;
    }

    void burn(long amount) {
        if (amount == 0) return;
        stored = Math.max(0, stored - amount);
        setChanged();
    }

    public long stored() {
        return stored;
    }

    boolean isFree() {
        return price(MOST) == 0;
    }

    boolean isFull() {
        return stored >= price(MOST);
    }

    /** How many minutes it can go on with what is in it. */
    long minutes() {
        return isFree() ? 0 : (long) ((double) stored / price(HOUR) * 60);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("Stored", stored);
        tag.putBoolean("Wanted", wanted);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        stored = Math.max(0, tag.getLong("Stored"));
        wanted = tag.getBoolean("Wanted");
    }
}
