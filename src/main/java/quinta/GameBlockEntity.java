package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What the games of chance share. The bets are taken, the outcome is decided and the winners are paid at one and the same
 * moment, so nothing can get lost. What everybody sees after that is only a show.
 */
public abstract class GameBlockEntity extends BlockEntity implements MenuProvider {
    /** What the three coins are worth that people play with. */
    public static final long[] COINS = {100, 1_000, 10_000};

    /** What one player has won, and how many times the bet that was. */
    private record Result(long win, int times) {}

    private final int length;
    /** Ticks since the last game began, or -1 when it is over. */
    private int time = -1;
    /** To tell the players about at the end. */
    private final Map<UUID, Result> results = new HashMap<>();

    GameBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int length) {
        super(type, pos, state);
        this.length = length;
    }

    /** Whether the ball or the reels are still moving. */
    public boolean isMoving() {
        return time >= 0;
    }

    /** Ticks since the game began. At the end it stays at the last one. */
    public float time(float partialTick) {
        return isMoving() ? Math.min(length, time + partialTick) : length;
    }

    void open(ServerPlayer player) {
        if (Settings.gamesAreOn()) NetworkHooks.openScreen(player, this, worldPosition);
        else player.displayClientMessage(Component.translatable("message.quinta.game.off"), true);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    /** Whether somebody can bet this much now. */
    boolean canBet(ServerPlayer player, long bet) {
        return Settings.gamesAreOn() && !isMoving() && bet > 0 && bet <= Settings.highestBet() && bet <= Wallet.of(player).balance();
    }

    /** Takes a bet and pays what it brings in. The client hears first how much of the new balance it should not show yet. */
    void settle(ServerPlayer player, long bet, long win, int times) {
        Wallet wallet = Wallet.of(player);
        if (player.connection != null) Net.toPlayer(player, new Net.Outcome(bet, win));
        wallet.set(player, Values.saturatedAdd(wallet.balance() - bet, win));
        results.put(player.getUUID(), new Result(win, times));
    }

    /** Sets everything in motion, for everybody who can see it. */
    void begin() {
        time = 0;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    void tick() {
        if (!isMoving()) return;
        time++;
        if (level.isClientSide) {
            if (time >= length) time = -1;
            else sounds(time);
        } else if (time >= length - 4) {
            // A little earlier than what the players see, so that they never have to wait for the next game.
            time = -1;
            tellAll();
        }
    }

    /** On the client, for every tick that something moves. */
    abstract void sounds(int time);

    /** What came out, in words. */
    abstract Component outcome();

    private void tellAll() {
        int most = 0;
        for (var entry : results.entrySet()) {
            ServerPlayer player = level.getPlayerByUUID(entry.getKey()) instanceof ServerPlayer found ? found : null;
            if (player == null) continue;
            Result result = entry.getValue();
            most = Math.max(most, result.times);
            Feat.GAMBLE.done(player, new ItemStack(getBlockState().getBlock()), result.times);
            // Whoever still looks can see it there.
            if (player.containerMenu instanceof GameMenu menu && menu.game() == this) continue;
            player.displayClientMessage(Component.empty().append(outcome()).append(". ").append(result.win > 0
                    ? Component.translatable("gui.quinta.game.win", Values.format(result.win))
                    : Component.translatable("gui.quinta.game.lose")), true);
        }
        results.clear();
        celebrate(most);
    }

    /** The more times the bet, the louder. */
    private void celebrate(int times) {
        if (times < 2) return;
        Vec3 middle = Vec3.atCenterOf(worldPosition).add(0, 0.8, 0);
        ((ServerLevel) level).sendParticles(times < 20 ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.TOTEM_OF_UNDYING,
                middle.x, middle.y, middle.z, Math.min(80, 6 + times), 0.4, 0.3, 0.4, 0.25);
        play(times < 5 ? SoundEvents.EXPERIENCE_ORB_PICKUP : times < 100 ? SoundEvents.PLAYER_LEVELUP : SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1);
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
    }

    /** Only for the player at this computer. */
    void hear(SoundEvent sound, float volume, float pitch) {
        Vec3 middle = Vec3.atCenterOf(worldPosition);
        level.playLocalSound(middle.x, middle.y, middle.z, sound, SoundSource.BLOCKS, volume, pitch, false);
    }

    // ---- saving and showing ----

    /** The outcome of the last game. */
    abstract void saveOutcome(CompoundTag tag);

    abstract void loadOutcome(CompoundTag tag);

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        saveOutcome(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        loadOutcome(tag);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveOutcome(tag);
        tag.putInt("Time", time);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        loadOutcome(tag);
        time = tag.contains("Time") ? tag.getInt("Time") : -1;
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet) {
        if (packet.getTag() != null) handleUpdateTag(packet.getTag());
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** What moves can stick out of the block. */
    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(1);
    }
}
