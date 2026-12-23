package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.ChestLidController;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.InvWrapper;
import net.minecraftforge.network.NetworkHooks;

import java.util.UUID;

/** What is in one chest, and who has the key. The rest works like a chest of the game itself, also for hoppers. */
public class CofferBlockEntity extends RandomizableContainerBlockEntity {
    private final Coffer kind;
    private NonNullList<ItemStack> items;
    private UUID owner;
    private String ownerName = "";
    private final ChestLidController lid = new ChestLidController();
    private final ContainerOpenersCounter viewers = new ContainerOpenersCounter() {
        @Override
        protected void onOpen(Level level, BlockPos pos, BlockState state) {
            sound(SoundEvents.CHEST_OPEN);
        }

        @Override
        protected void onClose(Level level, BlockPos pos, BlockState state) {
            sound(SoundEvents.CHEST_CLOSE);
        }

        @Override
        protected void openerCountChanged(Level level, BlockPos pos, BlockState state, int before, int now) {
            level.blockEvent(pos, state.getBlock(), 1, now);
        }

        @Override
        protected boolean isOwnContainer(Player player) {
            return player.containerMenu instanceof CofferMenu menu && menu.chest() == CofferBlockEntity.this;
        }
    };

    public CofferBlockEntity(BlockPos pos, BlockState state) {
        super(Quinta.COFFER_ENTITY.get(), pos, state);
        kind = ((CofferBlock) state.getBlock()).kind;
        items = NonNullList.withSize(kind.slots(), ItemStack.EMPTY);
    }

    // ---- the lock ----

    public boolean isLocked() {
        return getBlockState().getValue(CofferBlock.LOCKED);
    }

    void setOwner(Player player) {
        owner = player.getUUID();
        ownerName = player.getGameProfile().getName();
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** One that a command put there belongs to nobody, and so to everybody. */
    boolean isOwner(Player player) {
        return owner == null || owner.equals(player.getUUID());
    }

    void turnKey(Player player) {
        if (!isOwner(player)) return;
        boolean lock = !isLocked();
        if (lock && owner == null) setOwner(player);
        level.setBlockAndUpdate(worldPosition, getBlockState().setValue(CofferBlock.LOCKED, lock));
        if (lock) Feat.LOCK_CHEST.done(player, new ItemStack(getBlockState().getBlock()), 1);
        level.playSound(null, worldPosition, lock ? SoundEvents.IRON_DOOR_CLOSE : SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.4f, 1.6f);
    }

    @Override
    public boolean canOpen(Player player) {
        if (isLocked() && !isOwner(player) && !player.isSpectator()) {
            player.displayClientMessage(Component.translatable("message.quinta.chest.locked", ownerName), true);
            player.playNotifySound(SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 1, 1);
            return false;
        }
        return super.canOpen(player);
    }

    /** Somebody who has it open while the owner locks it gets thrown out. */
    @Override
    public boolean stillValid(Player player) {
        return super.stillValid(player) && (!isLocked() || isOwner(player) || player.isSpectator());
    }

    /** Hoppers and pipes can always put something in. While it is locked they cannot take anything out. */
    @Override
    protected IItemHandler createUnSidedHandler() {
        return new InvWrapper(this) {
            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return isLocked() ? ItemStack.EMPTY : super.extractItem(slot, amount, simulate);
            }
        };
    }

    // ---- opening and closing ----

    /** Returns whether it opened. */
    boolean open(ServerPlayer player) {
        // A player may have a new name by now.
        if (owner != null && isOwner(player) && !ownerName.equals(player.getGameProfile().getName())) setOwner(player);
        AbstractContainerMenu before = player.containerMenu;
        NetworkHooks.openScreen(player, this, buf -> {
            buf.writeEnum(kind);
            buf.writeBoolean(isOwner(player));
            buf.writeUtf(ownerName);
        });
        return player.containerMenu != before;
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new CofferMenu(id, inventory, kind, this, isOwner(inventory.player), ownerName);
    }

    @Override
    public void startOpen(Player player) {
        if (!remove && !player.isSpectator()) viewers.incrementOpeners(player, level, worldPosition, getBlockState());
    }

    @Override
    public void stopOpen(Player player) {
        if (!remove && !player.isSpectator()) viewers.decrementOpeners(player, level, worldPosition, getBlockState());
    }

    void countViewers() {
        if (!remove) viewers.recheckOpeners(level, worldPosition, getBlockState());
    }

    private void sound(SoundEvent sound) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 0.5f, level.random.nextFloat() * 0.1f + 0.75f);
    }

    /** Tells the clients how many players have it open. */
    @Override
    public boolean triggerEvent(int event, int count) {
        if (event != 1) return super.triggerEvent(event, count);
        lid.shouldBeOpen(count > 0);
        return true;
    }

    static void moveLid(Level level, BlockPos pos, BlockState state, CofferBlockEntity chest) {
        chest.lid.tickLid();
    }

    /** From 0 for closed to 1 for wide open. */
    public float openness(float partialTick) {
        return lid.getOpenness(partialTick);
    }

    // ---- what is inside ----

    @Override
    public int getContainerSize() {
        return kind.slots();
    }

    @Override
    protected Component getDefaultName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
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
        if (!trySaveLootTable(tag)) ContainerHelper.saveAllItems(tag, items);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        ownerName = tag.getString("OwnerName");
        items = NonNullList.withSize(kind.slots(), ItemStack.EMPTY);
        if (!tryLoadLootTable(tag)) ContainerHelper.loadAllItems(tag, items);
    }

    /** Only who has the key, because the client has to know who can break it. */
    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveOwner(tag);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
