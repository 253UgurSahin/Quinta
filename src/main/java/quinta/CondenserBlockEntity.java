package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;

/**
 * Turns whatever goes in, plus Quint from collectors around it, into copies of one chosen item.
 */
public class CondenserBlockEntity extends MachineBlockEntity {
    public static final int INPUTS = 16, SLOTS = 32;

    private Item target = Items.AIR;

    public CondenserBlockEntity(BlockPos pos, BlockState state) {
        super(Quinta.CONDENSER_ENTITY.get(), pos, state, INPUTS, SLOTS);
    }

    @Override
    boolean takes(ItemStack stack) {
        return Values.sellValue(stack) > 0;
    }

    @Override
    void work() {
        long price = Values.of(target);
        if (price <= 0 || level.getGameTime() % 5 != 0) return;
        // Only eat an input when more Quint is needed, so nothing is used up for no reason.
        for (int slot = 0; slot < INPUTS && stored() < price; slot++) {
            ItemStack stack = items().getStackInSlot(slot);
            long value = Values.sellValue(stack);
            if (value <= 0) continue;
            move(Values.saturatedAdd(stored(), Values.saturatedMultiply(value, stack.getCount())));
            items().setStackInSlot(slot, ItemStack.EMPTY);
        }
        int wanted = (int) Math.min(new ItemStack(target).getMaxStackSize(), stored() / price);
        int made = 0;
        for (int slot = INPUTS; slot < SLOTS && made < wanted; slot++) {
            ItemStack out = items().getStackInSlot(slot);
            if (!out.isEmpty() && !ItemStack.isSameItemSameTags(out, new ItemStack(target))) continue;
            int more = Math.min(wanted - made, new ItemStack(target).getMaxStackSize() - out.getCount());
            if (more <= 0) continue;
            items().setStackInSlot(slot, new ItemStack(target, out.getCount() + more));
            move(stored() - more * price);
            made += more;
        }
        if (made > 0) {
            Feat.CONDENSE.seen(this, target, made);
            feeders().forEach((collector, count) -> Feat.FEED_CONDENSER.seen(this, collector, count));
        }
    }

    /** The kinds of collectors around this condenser, and how many of each. */
    private Map<Item, Integer> feeders() {
        Map<Item, Integer> found = new HashMap<>();
        for (CollectorBlockEntity collector : Nearby.find(level, worldPosition, CollectorBlockEntity.class)) {
            found.merge(collector.getBlockState().getBlock().asItem(), 1, Integer::sum);
        }
        return found;
    }

    @Override
    void filled(ItemStack stack) {
        Feat.FILL_CHEST.seen(this, stack.getItem(), stack.getCount());
    }

    /** Every bit of Quint that moves feeds the fire again. */
    private void move(long nowStored) {
        store(nowStored);
        burn(40);
    }

    /** Takes Quint from a collector, up to a stack's worth of the target. */
    @Override
    public long accept(long amount) {
        long room = Values.saturatedMultiply(Values.of(target), 64) - stored();
        long accepted = Math.max(0, Math.min(amount, room));
        if (accepted > 0) move(stored() + accepted);
        return accepted;
    }

    public Item target() {
        return target;
    }

    public void setTarget(Item item) {
        target = item;
        setChanged();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.quinta.condenser");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new CondenserMenu(id, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("Target", BuiltInRegistries.ITEM.getKey(target).toString());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("Target"));
        target = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
    }
}
