package quinta;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A player's Quint balance, the items they have learned and what is in their pouches. Lives on the server. */
public class Wallet {
    public static final Capability<Wallet> CAPABILITY = CapabilityManager.get(new CapabilityToken<>() {});

    private long balance;
    /** Stored as names, so items of a mod that is temporarily missing are not forgotten. */
    private final Set<ResourceLocation> learned = new LinkedHashSet<>();
    private final Map<Pouch, ItemStackHandler> pockets = new EnumMap<>(Pouch.class);
    /** Whether this player has a pact with death. It keeps everything for them, once. */
    private boolean pact;
    /** What death keeps for a player who has not come back to life yet, or null. */
    private CompoundTag kept;
    /** The rituals this player has done. */
    private final Set<String> rituals = new LinkedHashSet<>();

    public Wallet() {
        for (Pouch pouch : Pouch.values()) pockets.put(pouch, pouch.newPocket());
    }

    public static Wallet of(Player player) {
        return player.getCapability(CAPABILITY).orElseThrow(() -> new IllegalStateException("Player has no Quinta wallet"));
    }

    public long balance() {
        return balance;
    }

    public boolean knows(Item item) {
        return learned.contains(BuiltInRegistries.ITEM.getKey(item));
    }

    /** What this player keeps in pouches of the given kind. */
    public ItemStackHandler pocket(Pouch pouch) {
        return pockets.get(pouch);
    }

    public void add(Player player, long amount) {
        set(player, Values.saturatedAdd(balance, Math.max(0, amount)));
    }

    public void set(Player player, long amount) {
        balance = Math.max(0, amount);
        send(player, List.of(), false);
        Feat.OWN_QUINT.done(player, ItemStack.EMPTY, balance);
    }

    /** Takes the amount off the balance, or does nothing and returns false when there is not enough. */
    public boolean spend(Player player, long amount) {
        if (amount < 0 || amount > balance) return false;
        balance -= amount;
        send(player, List.of(), false);
        return true;
    }

    public void learn(Player player, Item item) {
        if (!learned.add(BuiltInRegistries.ITEM.getKey(item))) return;
        send(player, List.of(item), false);
        Feat.KNOW_ITEMS.done(player, new ItemStack(item), learned.size());
    }

    public void forget(Player player, Item item) {
        if (learned.remove(BuiltInRegistries.ITEM.getKey(item))) sendAll(player);
    }

    /** Turns a whole stack into Quint and learns the item. Returns false when it cannot be sold. */
    public boolean sell(Player player, ItemStack stack) {
        long value = Values.sellValue(stack);
        if (value <= 0) return false;
        Item item = stack.getItem();
        long total = Values.saturatedMultiply(value, stack.getCount());
        stack.setCount(0);
        add(player, total);
        learn(player, item);
        Feat.SELL.done(player, new ItemStack(item), total);
        return true;
    }

    // ---- black magic ----

    boolean hasPact() {
        return pact;
    }

    void setPact(boolean pact) {
        this.pact = pact;
    }

    /** Remembers a ritual, and tells how many different ones there are now. */
    int learnRitual(Ritual ritual) {
        rituals.add(ritual.id());
        return rituals.size();
    }

    /** The player dies: with a pact, everything they carry goes to a safe place first. */
    void keepAll(Player player) {
        if (!pact) return;
        pact = false;
        kept = new CompoundTag();
        kept.put("Items", player.getInventory().save(new ListTag()));
        kept.putInt("Level", player.experienceLevel);
        kept.putFloat("Progress", player.experienceProgress);
        kept.putInt("Experience", player.totalExperience);
        player.getInventory().clearContent();
        player.experienceLevel = player.totalExperience = 0;
        player.experienceProgress = 0;
    }

    /** The player lives again and gets everything back. */
    void giveAll(Player player) {
        if (kept == null) return;
        Inventory old = new Inventory(player), inventory = player.getInventory();
        old.load(kept.getList("Items", Tag.TAG_COMPOUND));
        for (int slot = 0; slot < old.getContainerSize(); slot++) {
            ItemStack stack = old.getItem(slot);
            if (inventory.getItem(slot).isEmpty()) inventory.setItem(slot, stack);
            else if (!inventory.add(stack)) player.drop(stack, false);
        }
        player.experienceLevel += kept.getInt("Level");
        player.experienceProgress = Math.max(player.experienceProgress, kept.getFloat("Progress"));
        player.totalExperience += kept.getInt("Experience");
        kept = null;
        player.sendSystemMessage(Component.translatable("message.quinta.pact.kept"));
    }

    /** Looks at the goals again. This is for what a player already had before there were any. */
    void checkGoals(Player player) {
        Feat.OWN_QUINT.done(player, ItemStack.EMPTY, balance);
        Feat.KNOW_ITEMS.done(player, ItemStack.EMPTY, learned.size());
    }

    public void sendAll(Player player) {
        List<Item> items = new ArrayList<>();
        for (ResourceLocation id : learned) {
            if (BuiltInRegistries.ITEM.containsKey(id)) items.add(BuiltInRegistries.ITEM.get(id));
        }
        send(player, items, true);
    }

    private void send(Player player, List<Item> items, boolean reset) {
        if (player instanceof ServerPlayer server && server.connection != null) {
            Net.toPlayer(server, new Net.WalletUpdate(balance, items, reset));
        }
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Balance", balance);
        ListTag list = new ListTag();
        for (ResourceLocation id : learned) list.add(StringTag.valueOf(id.toString()));
        tag.put("Learned", list);
        CompoundTag pouches = new CompoundTag();
        pockets.forEach((pouch, items) -> {
            CompoundTag contents = items.serializeNBT();
            // The kind of pouch decides on the size, also when a later version changes it.
            contents.remove("Size");
            pouches.put(pouch.id(), contents);
        });
        tag.put("Pouches", pouches);
        tag.putBoolean("Pact", pact);
        if (kept != null) tag.put("Kept", kept);
        ListTag done = new ListTag();
        for (String ritual : rituals) done.add(StringTag.valueOf(ritual));
        tag.put("Rituals", done);
        return tag;
    }

    public void load(CompoundTag tag) {
        balance = Math.max(0, tag.getLong("Balance"));
        learned.clear();
        for (Tag entry : tag.getList("Learned", Tag.TAG_STRING)) {
            ResourceLocation id = ResourceLocation.tryParse(entry.getAsString());
            // Looking the item up first also finds items that were renamed since.
            if (id != null) learned.add(BuiltInRegistries.ITEM.containsKey(id)
                    ? BuiltInRegistries.ITEM.getKey(BuiltInRegistries.ITEM.get(id)) : id);
        }
        CompoundTag pouches = tag.getCompound("Pouches");
        pockets.forEach((pouch, items) -> items.deserializeNBT(pouches.getCompound(pouch.id())));
        pact = tag.getBoolean("Pact");
        kept = tag.contains("Kept") ? tag.getCompound("Kept") : null;
        rituals.clear();
        for (Tag ritual : tag.getList("Rituals", Tag.TAG_STRING)) rituals.add(ritual.getAsString());
    }

    static class Provider implements ICapabilitySerializable<CompoundTag> {
        private final Wallet wallet = new Wallet();
        private final LazyOptional<Wallet> holder = LazyOptional.of(() -> wallet);

        @Override
        public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
            return CAPABILITY.orEmpty(cap, holder);
        }

        @Override
        public CompoundTag serializeNBT() {
            return wallet.save();
        }

        @Override
        public void deserializeNBT(CompoundTag tag) {
            wallet.load(tag);
        }
    }
}
