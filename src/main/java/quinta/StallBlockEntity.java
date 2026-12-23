package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.network.NetworkHooks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** What one player sells to the others, for the Quint they have. What it earns waits here until the owner comes by. */
public class StallBlockEntity extends BlockEntity {
    public static final int SLOTS = 12;
    /** So many of the goods lie on the counter. */
    public static final int SHOWN = 6;
    static final long HIGHEST_PRICE = 999_999_999_999L;

    private final ItemStackHandler goods = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            goodsChanged(slot);
        }
    };
    /** For each item in a slot. With 0 it is not for sale. */
    private final long[] prices = new long[SLOTS];
    /** What the price was meant for. It stays when everything is sold, for when the owner brings more. */
    private final Item[] pricedItems = new Item[SLOTS];
    private UUID owner;
    private String ownerName = "";
    private long earned;
    /** Goes up when the owner changes something, so that nobody pays a price they have not seen. */
    private int revision;
    private boolean selling;
    /** On the client: what lies on the counter. */
    private List<ItemStack> shown = List.of();

    public StallBlockEntity(BlockPos pos, BlockState state) {
        super(Quinta.STALL_ENTITY.get(), pos, state);
        Arrays.fill(pricedItems, Items.AIR);
    }

    // ---- the owner ----

    void setOwner(Player player) {
        owner = player.getUUID();
        ownerName = player.getGameProfile().getName();
        show();
    }

    boolean isOwner(Player player) {
        return player.getUUID().equals(owner);
    }

    boolean hasOwner() {
        return owner != null;
    }

    void open(ServerPlayer player) {
        // One that a command put there belongs to whoever opens it first. A player may also have a new name by now.
        if (!hasOwner() || isOwner(player)) setOwner(player);
        boolean mine = isOwner(player);
        NetworkHooks.openScreen(player, new SimpleMenuProvider((id, inventory, p) -> new StallMenu(id, inventory, this, mine),
                Component.translatable("block.quinta.market_stall")), buf -> {
            buf.writeBoolean(mine);
            buf.writeUtf(ownerName);
        });
    }

    long price(int slot) {
        return prices[slot];
    }

    void setPrice(int slot, long price) {
        prices[slot] = Math.max(0, Math.min(HIGHEST_PRICE, price));
        revision++;
        setChanged();
    }

    private void goodsChanged(int slot) {
        ItemStack stack = goods.getStackInSlot(slot);
        if (!stack.isEmpty() && stack.getItem() != pricedItems[slot]) {
            // Something else than before: begin with what it is worth at an Exchange Table.
            pricedItems[slot] = stack.getItem();
            prices[slot] = Values.sellValue(stack);
        }
        if (!selling) revision++;
        show();
    }

    long takeEarnings() {
        long amount = earned;
        earned = 0;
        if (amount > 0) setChanged();
        return amount;
    }

    // ---- the customers ----

    int revision() {
        return revision;
    }

    /** Sells one, or as much of a stack as there is, the player can pay for and carry. */
    void sell(StallMenu menu, ServerPlayer buyer, int slot, boolean wholeStack) {
        ItemStack stack = goods.getStackInSlot(slot);
        long price = prices[slot];
        Wallet wallet = Wallet.of(buyer);
        if (stack.isEmpty() || price <= 0 || wallet.balance() < price) return;
        int wanted = (int) Math.min(wholeStack ? stack.getCount() : 1, wallet.balance() / price);
        Component name = stack.getHoverName();
        int sold = ExchangeMenu.give(menu, buyer, stack.copyWithCount(wanted), wholeStack);
        if (sold == 0 || !wallet.spend(buyer, price * sold)) return;
        selling = true;
        goods.extractItem(slot, sold, false);
        selling = false;
        earned = Values.saturatedAdd(earned, price * sold);
        setChanged();
        ServerPlayer seller = buyer.server.getPlayerList().getPlayer(owner);
        if (seller != null) {
            seller.displayClientMessage(Component.translatable("message.quinta.stall.sold", buyer.getDisplayName(),
                    Values.format(sold), name, Values.format(price * sold)), true);
        }
    }

    public ItemStackHandler goods() {
        return goods;
    }

    // ---- what everyone can see ----

    public List<ItemStack> shown() {
        return shown;
    }

    private void show() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveOwner(tag);
        ListTag list = new ListTag();
        for (int slot = 0; slot < SLOTS && list.size() < SHOWN; slot++) {
            ItemStack stack = goods.getStackInSlot(slot).copyWithCount(1);
            // What is inside a shulker box does not have to travel to everyone who walks by.
            if (stack.hasTag() && stack.getTag().sizeInBytes() > 2000) stack.setTag(null);
            if (!stack.isEmpty()) list.add(stack.save(new CompoundTag()));
        }
        tag.put("Shown", list);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void saveOwner(CompoundTag tag) {
        if (owner == null) return;
        tag.putUUID("Owner", owner);
        tag.putString("OwnerName", ownerName);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        saveOwner(tag);
        tag.put("Goods", goods.serializeNBT());
        tag.putLongArray("Prices", prices);
        ListTag items = new ListTag();
        for (Item item : pricedItems) items.add(StringTag.valueOf(BuiltInRegistries.ITEM.getKey(item).toString()));
        tag.put("PricedItems", items);
        tag.putLong("Earned", earned);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        ownerName = tag.getString("OwnerName");
        if (tag.contains("Shown")) {
            List<ItemStack> list = new ArrayList<>();
            for (Tag stack : tag.getList("Shown", Tag.TAG_COMPOUND)) list.add(ItemStack.of((CompoundTag) stack));
            shown = list;
            return;
        }
        ItemStackHandler saved = new ItemStackHandler(SLOTS);
        saved.deserializeNBT(tag.getCompound("Goods"));
        long[] savedPrices = tag.getLongArray("Prices");
        ListTag items = tag.getList("PricedItems", Tag.TAG_STRING);
        for (int slot = 0; slot < SLOTS; slot++) {
            ResourceLocation id = ResourceLocation.tryParse(items.getString(slot));
            pricedItems[slot] = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
            prices[slot] = slot < savedPrices.length ? Math.max(0, savedPrices[slot]) : 0;
            // An item without a price before would now get one, so this comes last.
            if (slot < saved.getSlots()) goods.setStackInSlot(slot, saved.getStackInSlot(slot));
        }
        earned = Math.max(0, tag.getLong("Earned"));
    }
}
