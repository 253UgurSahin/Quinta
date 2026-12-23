package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.Hopper;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * What the Condenser and the Alchemist's Furnace share: items go in on the left and come out on the right, that takes
 * Quint, there is a fire while it works, and what is ready goes into the chests next to it.
 */
abstract class MachineBlockEntity extends BlockEntity implements MenuProvider, TakesQuint {
    private final int inputs;
    private final ItemStackHandler items;
    private LazyOptional<IItemHandler> automation;
    private long stored;
    /** Ticks the fire keeps burning. */
    private int fire;
    /** The collectors at the last look, and when that was. */
    private int collectors;
    private long lookedAt = -20;

    MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int inputs, int slots) {
        super(type, pos, state);
        this.inputs = inputs;
        items = new ItemStackHandler(slots) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return slot < inputs && takes(stack);
            }

            @Override
            protected void onContentsChanged(int slot) {
                changed();
            }
        };
        automation = LazyOptional.of(() -> new Automation(items, inputs));
    }

    /** Whether this can go in. */
    abstract boolean takes(ItemStack stack);

    /** Runs every tick. */
    abstract void work();

    /** A stack of this many went into the chests. */
    void filled(ItemStack stack) {}

    /** The items or the Quint in it are not what they were. */
    void changed() {
        setChanged();
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, MachineBlockEntity machine) {
        machine.work();
        if (level.getGameTime() % 5 == 0) machine.fillChests();
        boolean lit = machine.fire > 0;
        if (lit) machine.fire--;
        if (state.getValue(MachineBlock.LIT) != lit) level.setBlockAndUpdate(pos, state.setValue(MachineBlock.LIT, lit));
    }

    void burn(int ticks) {
        fire = Math.max(fire, ticks);
    }

    private void fillChests() {
        List<IItemHandler> chests = null;
        for (int slot = inputs; slot < items.getSlots(); slot++) {
            ItemStack ready = items.getStackInSlot(slot);
            if (ready.isEmpty()) continue;
            if (chests == null) chests = findChests();
            ItemStack left = ready.copy();
            for (IItemHandler chest : chests) left = ItemHandlerHelper.insertItemStacked(chest, left, false);
            if (left.getCount() == ready.getCount()) continue;
            items.setStackInSlot(slot, left);
            filled(ready.copyWithCount(ready.getCount() - left.getCount()));
        }
    }

    private List<IItemHandler> findChests() {
        List<IItemHandler> chests = new ArrayList<>();
        for (Direction side : Direction.values()) {
            BlockEntity block = level.getBlockEntity(worldPosition.relative(side));
            if (block != null && isChest(block)) {
                block.getCapability(ForgeCapabilities.ITEM_HANDLER, side.getOpposite()).ifPresent(chests::add);
            }
        }
        return chests;
    }

    /**
     * Chests, barrels, shulker boxes, and what other mods built on those. Never a hopper or another machine:
     * those may be feeding this one, and the items would go round in circles.
     */
    private static boolean isChest(BlockEntity block) {
        return block.getBlockState().is(Quinta.FILLED_BY_CONDENSER) || block instanceof RandomizableContainerBlockEntity
                && !(block instanceof Hopper) && !(block instanceof DispenserBlockEntity);
    }

    public ItemStackHandler items() {
        return items;
    }

    public long stored() {
        return stored;
    }

    void store(long amount) {
        stored = Math.max(0, amount);
        changed();
    }

    /** How many Light Collectors bring Quint here. For the menu, so it is not more than a second old. */
    int collectors() {
        if (level.getGameTime() - lookedAt >= 20 || lookedAt > level.getGameTime()) {
            lookedAt = level.getGameTime();
            collectors = Nearby.find(level, worldPosition, CollectorBlockEntity.class).size();
        }
        return collectors;
    }

    /** Takes out all the Quint. */
    public long empty() {
        long amount = stored;
        store(0);
        return amount;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Items", items.serializeNBT());
        tag.putLong("Stored", stored);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        // Older versions had fewer slots. The first half has always been input and the second half output.
        ItemStackHandler saved = new ItemStackHandler(items.getSlots());
        saved.deserializeNBT(tag.getCompound("Items"));
        int half = saved.getSlots() / 2;
        for (int slot = 0; slot < saved.getSlots(); slot++) {
            items.setStackInSlot(slot < half ? slot : slot - half + inputs, saved.getStackInSlot(slot));
        }
        stored = Math.max(0, tag.getLong("Stored"));
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        return cap == ForgeCapabilities.ITEM_HANDLER ? automation.cast() : super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        automation.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        automation = LazyOptional.of(() -> new Automation(items, inputs));
    }

    /** What hoppers and pipes see: they can only put in on the left and take out on the right. */
    private record Automation(ItemStackHandler items, int inputs) implements IItemHandler {
        @Override
        public int getSlots() {
            return items.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return items.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return items.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot < inputs ? ItemStack.EMPTY : items.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return items.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return items.isItemValid(slot, stack);
        }
    }
}
