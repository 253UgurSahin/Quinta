package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;

/** Holds the souls it caught, and a little Quint to catch more with. Hoppers can take the souls out. */
public class SoulCollectorBlockEntity extends BlockEntity implements TakesQuint {
    static final int RANGE = 8, ROOM = 64;
    /** One soul in so many comes this way, and twice as many under a red moon. A blade does much better. */
    private static final int CHANCE = 4;
    /** It keeps Quint for this many. */
    private static final int READY = 20;

    private long stored;
    private final ItemStackHandler souls = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (level != null) level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    };
    private LazyOptional<IItemHandler> outside = LazyOptional.of(() -> souls);

    public SoulCollectorBlockEntity(BlockPos pos, BlockState state) {
        super(Quinta.SOUL_COLLECTOR_ENTITY.get(), pos, state);
    }

    /** Somebody died without a blade that takes souls. The nearest collector that can still catch something gets a chance. */
    static void pull(ServerLevel level, LivingEntity dead) {
        int count = SoulReaper.soulsIn(dead);
        if (count == 0) return;
        for (SoulCollectorBlockEntity collector : Nearby.find(level, dead.blockPosition(), SoulCollectorBlockEntity.class, RANGE)) {
            if (!collector.canCatch() || collector.souls() >= ROOM) continue;
            int chance = Skies.isRed(level) ? CHANCE / 2 : CHANCE, caught = 0;
            for (int i = 0; i < count; i++) if (level.random.nextInt(chance) == 0) caught++;
            collector.catchSouls(level, dead.position().add(0, dead.getBbHeight() / 2, 0), caught);
            return;
        }
    }

    void catchSouls(ServerLevel level, Vec3 from, int count) {
        long price = Settings.soulPrice();
        int caught = Math.min(count, ROOM - souls());
        if (price > 0) caught = (int) Math.min(caught, stored / price);
        if (caught <= 0) return;
        store(stored - price * caught);
        souls.setStackInSlot(0, new ItemStack(Quinta.SOUL.get(), souls() + caught));
        Vec3 to = Vec3.atCenterOf(worldPosition);
        for (int i = 0; i <= 10; i++) {
            Vec3 at = from.lerp(to, i / 10.0);
            level.sendParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0.005);
        }
        level.playSound(null, worldPosition, SoundEvents.SOUL_ESCAPE, SoundSource.BLOCKS, 1.5f, 0.7f);
        Feat.CATCH_SOUL.seen(this, Quinta.SOUL.get(), caught);
    }

    boolean canCatch() {
        return stored >= Settings.soulPrice();
    }

    public int souls() {
        return souls.getStackInSlot(0).getCount();
    }

    ItemStack take() {
        ItemStack all = souls.getStackInSlot(0);
        souls.setStackInSlot(0, ItemStack.EMPTY);
        return all;
    }

    @Override
    public long accept(long amount) {
        long accepted = Math.max(0, Math.min(amount, Settings.soulPrice() * READY - stored));
        if (accepted > 0) store(stored + accepted);
        return accepted;
    }

    long empty() {
        long amount = stored;
        store(0);
        return amount;
    }

    private void store(long amount) {
        stored = amount;
        setChanged();
        if (getBlockState().getValue(SoulCollectorBlock.LIT) != canCatch()) {
            level.setBlockAndUpdate(worldPosition, getBlockState().setValue(SoulCollectorBlock.LIT, canCatch()));
        }
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, Direction side) {
        return capability == ForgeCapabilities.ITEM_HANDLER ? outside.cast() : super.getCapability(capability, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        outside.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        outside = LazyOptional.of(() -> souls);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("Stored", stored);
        tag.put("Souls", souls.serializeNBT());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        stored = Math.max(0, tag.getLong("Stored"));
        souls.deserializeNBT(tag.getCompound("Souls"));
    }
}
