package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * A ritual that goes on at a Magic Circle. The offerings, the souls and the blood are taken at the start and the Quint at
 * the end. If something goes wrong on the way everything comes back, but not the blood.
 */
public class MagicCircleBlockEntity extends BlockEntity implements MenuProvider {
    /** How long a ritual takes, in ticks. */
    public static final int LENGTH = 160;
    /** Whoever does it has to stay this close. */
    private static final int REACH = 8;
    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.72f, 0.06f, 0.08f), 1.2f);

    /** What goes on now, or null. */
    private Ritual ritual;
    private int time;
    private UUID player;
    /** The offerings, as they float above the circle. */
    private List<ItemStack> offerings = List.of();
    /** What comes back when it goes wrong. */
    private final List<ItemStack> taken = new ArrayList<>();

    public MagicCircleBlockEntity(BlockPos pos, BlockState state) {
        super(Quinta.CIRCLE_ENTITY.get(), pos, state);
    }

    public Ritual ritual() {
        return ritual;
    }

    public int time() {
        return time;
    }

    public List<ItemStack> offerings() {
        return offerings;
    }

    // ---- the start ----

    void open(ServerPlayer player) {
        if (ritual != null) return;
        Component pet = Graveyard.of(player.serverLevel()).last(player);
        NetworkHooks.openScreen(player, this, buf -> {
            buf.writeBlockPos(worldPosition);
            buf.writeComponent(pet == null ? Component.empty() : pet);
        });
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new RitualMenu(id, inventory, this);
    }

    /** Whether a player has what this takes. In creative mode everything is free. */
    static boolean canPay(Player player, Ritual ritual, long balance) {
        if (player.getAbilities().instabuild) return true;
        for (Item offering : ritual.offerings()) if (player.getInventory().countItem(offering) == 0) return false;
        return player.getInventory().countItem(Quinta.SOUL.get()) >= ritual.souls && balance >= ritual.quint
                && player.getHealth() > ritual.hearts * 2;
    }

    /** Begins, if everything is there. */
    boolean begin(ServerPlayer player, Ritual ritual) {
        ServerLevel level = player.serverLevel();
        if (this.ritual != null || problem(level, player, ritual) != Ritual.Problem.NONE || !canPay(player, ritual, Wallet.of(player).balance())
                || Ritual.burning(level, worldPosition).size() < ritual.candles) return false;
        offerings = new ArrayList<>();
        taken.clear();
        for (Item offering : ritual.offerings()) {
            ItemStack stack = player.getAbilities().instabuild ? new ItemStack(offering) : take(player, offering, 1).get(0);
            offerings.add(stack.copy());
        }
        if (!player.getAbilities().instabuild) {
            taken.addAll(offerings);
            taken.addAll(take(player, Quinta.SOUL.get(), ritual.souls));
            player.setHealth(player.getHealth() - ritual.hearts * 2);
            level.broadcastDamageEvent(player, level.damageSources().magic());
        }
        this.ritual = ritual;
        this.player = player.getUUID();
        time = 0;
        changed(true);
        sound(SoundEvents.EVOKER_PREPARE_SUMMON, 1, 0.6f);
        return true;
    }

    static Ritual.Problem problem(ServerLevel level, Player player, Ritual ritual) {
        return Settings.isOff(ritual) ? Ritual.Problem.OFF : ritual.problem(level, player);
    }

    /** Takes so many of an item, from wherever the player has them. */
    private static List<ItemStack> take(Player player, Item item, int count) {
        List<ItemStack> stacks = new ArrayList<>();
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize() && count > 0; slot++) {
            if (!inventory.getItem(slot).is(item)) continue;
            ItemStack part = inventory.removeItem(slot, count);
            count -= part.getCount();
            stacks.add(part);
        }
        return stacks;
    }

    /** Saves it and tells the players around. */
    private void changed(boolean lit) {
        setChanged();
        if (!(level.getBlockState(worldPosition).getBlock() instanceof MagicCircleBlock)) return;
        BlockState state = getBlockState();
        if (state.getValue(MagicCircleBlock.LIT) != lit) level.setBlockAndUpdate(worldPosition, state.setValue(MagicCircleBlock.LIT, lit));
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    // ---- while it goes on ----

    static void serverTick(Level level, BlockPos pos, BlockState state, MagicCircleBlockEntity circle) {
        if (circle.ritual == null) {
            // The world was closed in the middle of it.
            if (!circle.taken.isEmpty() || state.getValue(MagicCircleBlock.LIT)) circle.stop(null, null);
        } else {
            circle.goOn((ServerLevel) level);
        }
    }

    private void goOn(ServerLevel level) {
        ServerPlayer player = (ServerPlayer) level.getPlayerByUUID(this.player);
        if (player == null || !player.isAlive() || !worldPosition.closerToCenterThan(player.position(), REACH)) {
            stop(player, "message.quinta.ritual.too_far");
            return;
        }
        time++;
        if (time % 5 == 0) {
            List<BlockPos> candles = Ritual.burning(level, worldPosition);
            if (candles.size() < ritual.candles) {
                stop(player, "message.quinta.ritual.candle");
                return;
            }
            // Threads of blood from the candles to the middle.
            for (BlockPos candle : candles) {
                Vec3 from = Vec3.atCenterOf(candle), way = middle().subtract(from);
                Vec3 at = from.add(way.scale(time % 40 / 40.0));
                level.sendParticles(BLOOD, at.x, at.y, at.z, 2, 0.05, 0.05, 0.05, 0);
            }
        }
        // A heart that beats faster and faster.
        if (time % (time < 80 ? 26 : time < 130 ? 16 : 9) == 0) sound(SoundEvents.WARDEN_HEARTBEAT, 1.5f, 0.8f + time / 400f);
        if (time % 40 == 20) sound(SoundEvents.SOUL_ESCAPE, 1.5f, 0.6f);
        if (time >= LENGTH) finish(level, player);
    }

    private Vec3 middle() {
        return Vec3.atBottomCenterOf(worldPosition).add(0, 1.2, 0);
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
    }

    private void finish(ServerLevel level, ServerPlayer player) {
        Ritual done = ritual;
        // Something may have changed in the meantime.
        if (problem(level, player, done) != Ritual.Problem.NONE) {
            stop(player, "message.quinta.ritual.problem." + problem(level, player, done).id());
            return;
        }
        if (!player.getAbilities().instabuild && !Wallet.of(player).spend(player, done.quint)) {
            stop(player, "message.quinta.ritual.no_quint");
            return;
        }
        List<ItemStack> offered = offerings;
        end();
        Vec3 middle = middle();
        level.sendParticles(ParticleTypes.FLASH, middle.x, middle.y, middle.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, middle.x, middle.y, middle.z, 60, 0.1, 0.1, 0.1, 0.14);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, middle.x, middle.y - 0.8, middle.z, 25, 0.7, 0.1, 0.7, 0.02);
        sound(SoundEvents.EVOKER_CAST_SPELL, 1.2f, 0.7f);
        sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 0.6f, 0.6f);
        done.perform(level, worldPosition, player, offered);
        player.displayClientMessage(Component.translatable("ritual.quinta." + done.id() + ".done"), true);
        Feat.RITUAL.done(player, new ItemStack(done.offerings().get(0)), Wallet.of(player).learnRitual(done));
    }

    // ---- the end ----

    private void end() {
        ritual = null;
        player = null;
        offerings = List.of();
        taken.clear();
        time = 0;
        changed(false);
    }

    /** Something went wrong. */
    private void stop(ServerPlayer player, String why) {
        giveBack();
        end();
        sound(SoundEvents.CANDLE_EXTINGUISH, 1.5f, 0.6f);
        if (player != null) player.displayClientMessage(Component.translatable(why), true);
    }

    /** Drops what was taken. */
    void giveBack() {
        for (ItemStack stack : taken) Block.popResource(level, worldPosition, stack);
        taken.clear();
    }

    // ---- saving and showing ----

    private static ListTag save(List<ItemStack> stacks) {
        ListTag list = new ListTag();
        for (ItemStack stack : stacks) list.add(stack.save(new CompoundTag()));
        return list;
    }

    private static List<ItemStack> read(CompoundTag tag, String name) {
        List<ItemStack> stacks = new ArrayList<>();
        for (Tag stack : tag.getList(name, Tag.TAG_COMPOUND)) stacks.add(ItemStack.of((CompoundTag) stack));
        return stacks;
    }

    /** A ritual does not go on after the world was closed, so only what it took is saved. */
    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!taken.isEmpty()) tag.put("Taken", save(taken));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        taken.clear();
        taken.addAll(read(tag, "Taken"));
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        if (ritual != null) {
            tag.putString("Ritual", ritual.name());
            tag.putInt("Time", time);
            tag.put("Offerings", save(offerings));
        }
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        String name = tag.getString("Ritual");
        ritual = null;
        for (Ritual one : Ritual.values()) if (one.name().equals(name)) ritual = one;
        time = tag.getInt("Time");
        offerings = read(tag, "Offerings");
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection connection, ClientboundBlockEntityDataPacket packet) {
        handleUpdateTag(Objects.requireNonNullElseGet(packet.getTag(), CompoundTag::new));
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** What is drawn during a ritual is much larger than the block. */
    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(2, 0, 2).expandTowards(0, 3, 0);
    }

    static void clientTick(Level level, BlockPos pos, BlockState state, MagicCircleBlockEntity circle) {
        if (circle.ritual == null) return;
        circle.time++;
        var random = level.random;
        double angle = random.nextDouble() * Math.PI * 2;
        double x = pos.getX() + 0.5 + Math.cos(angle) * 1.45, z = pos.getZ() + 0.5 + Math.sin(angle) * 1.45;
        level.addParticle(random.nextInt(4) == 0 ? ParticleTypes.SOUL : ParticleTypes.SMOKE, x, pos.getY() + 0.1, z, 0, 0.03 + random.nextDouble() * 0.05, 0);
        if (circle.time > 90) level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, x, pos.getY() + 0.1, z, 0, 0.02, 0);
    }
}
