package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.IdentityHashMap;
import java.util.Map;

/** Smelts with Quint instead of coal: everything an ordinary furnace can, one item after the other. */
public class SmelterBlockEntity extends MachineBlockEntity {
    public static final int INPUTS = 6, SLOTS = 12;
    /** Enough Quint for so many items: what goes in with one click, and what fits in all. */
    public static final int PORTION = 64, ROOM = 640;

    private final RecipeManager.CachedCheck<Container, SmeltingRecipe> recipes = RecipeManager.createCheck(RecipeType.SMELTING);
    /** Hoppers ask many times a second whether something fits, so remember the answer for a while. */
    private final Map<Item, Boolean> smelts = new IdentityHashMap<>();
    /** What is in the fire, or null when there is nothing to do. */
    private Job job;
    private boolean lookAgain = true;
    /** How far the job is, in ticks of an ordinary furnace. */
    private double progress;
    /** Waits for whoever opens the furnace. */
    private float experience;

    private record Job(int slot, Item input, ItemStack result, int ticks, float experience) {}

    public SmelterBlockEntity(BlockPos pos, BlockState state) {
        super(Quinta.SMELTER_ENTITY.get(), pos, state, INPUTS, SLOTS);
    }

    static boolean canSmelt(Level level, ItemStack stack) {
        return !stack.isEmpty() && level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SimpleContainer(stack), level).isPresent();
    }

    @Override
    boolean takes(ItemStack stack) {
        return level != null && smelts.computeIfAbsent(stack.getItem(), item -> canSmelt(level, stack));
    }

    @Override
    void changed() {
        super.changed();
        lookAgain = true;
    }

    @Override
    void work() {
        // Now and then for no reason too: a datapack may have changed the recipes.
        if (level.getGameTime() % 200 == 0) {
            smelts.clear();
            lookAgain = true;
        }
        if (lookAgain) findJob();
        if (job == null) return;
        long price = Settings.furnacePrice(job.ticks);
        if (stored() < price) return;
        burn(10);
        progress += Settings.furnaceSpeed();
        if (progress < job.ticks) return;
        progress = 0;
        experience += job.experience;
        ItemStack result = job.result.copy();
        items().extractItem(job.slot, 1, false);
        putOut(result, false);
        store(stored() - price);
        Feat.SMELT.seen(this, result.getItem(), result.getCount());
    }

    /** Takes the first thing that can be smelted, unless there is no room for what it becomes. */
    private void findJob() {
        lookAgain = false;
        Item before = job == null ? null : job.input;
        job = null;
        for (int slot = 0; slot < INPUTS && job == null; slot++) {
            ItemStack stack = items().getStackInSlot(slot);
            if (stack.isEmpty()) continue;
            Container one = new SimpleContainer(stack.copyWithCount(1));
            SmeltingRecipe recipe = recipes.getRecipeFor(one, level).orElse(null);
            if (recipe == null) continue;
            ItemStack result = recipe.assemble(one, level.registryAccess());
            if (result.isEmpty() || !putOut(result, true)) continue;
            job = new Job(slot, stack.getItem(), result, Math.max(1, recipe.getCookingTime()), recipe.getExperience());
        }
        if (job == null || job.input != before) progress = 0;
    }

    /** Puts what is ready on the right, or only looks whether it fits. */
    private boolean putOut(ItemStack result, boolean onlyLook) {
        for (boolean emptyOnes : new boolean[]{false, true}) {
            for (int slot = INPUTS; slot < SLOTS; slot++) {
                ItemStack there = items().getStackInSlot(slot);
                if (there.isEmpty() != emptyOnes) continue;
                if (!emptyOnes && (!ItemStack.isSameItemSameTags(there, result)
                        || there.getCount() + result.getCount() > there.getMaxStackSize())) continue;
                if (!onlyLook) items().setStackInSlot(slot, result.copyWithCount(there.getCount() + result.getCount()));
                return true;
            }
        }
        return false;
    }

    /** From 0 to 1. */
    double progress() {
        return job == null ? 0 : Math.min(1, progress / job.ticks);
    }

    /** From a collector: enough for a stack, so that it does not take everything from what stands next to it. */
    @Override
    public long accept(long amount) {
        long accepted = Math.max(0, Math.min(amount, price(PORTION) - stored()));
        if (accepted > 0) store(stored() + accepted);
        return accepted;
    }

    /** What it costs to smelt this many ordinary items. */
    public static long price(int items) {
        return Values.saturatedMultiply(Settings.furnacePrice(200), items);
    }

    /** Adds Quint for a stack of items from the balance of this player, or what they have. */
    void pour(Player player) {
        long amount = Math.min(Math.min(price(PORTION), price(ROOM) - stored()), Wallet.of(player).balance());
        if (amount > 0 && Wallet.of(player).spend(player, amount)) store(stored() + amount);
    }

    /** Gives the experience to someone who comes to see what is ready. */
    void giveExperience(Vec3 place) {
        int whole = (int) experience;
        if (whole <= 0 || !(level instanceof ServerLevel server)) return;
        experience -= whole;
        setChanged();
        ExperienceOrb.award(server, place, whole);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.quinta.alchemists_furnace");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new SmelterMenu(id, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putDouble("Progress", progress);
        tag.putFloat("Experience", experience);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        progress = tag.getDouble("Progress");
        experience = tag.getFloat("Experience");
    }
}
