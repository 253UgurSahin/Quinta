package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Arrays;
import java.util.Locale;

/** The One-Armed Skeleton: pull its arm, and three reels begin to turn. They stop one after the other. */
public class SkeletonBlockEntity extends GameBlockEntity {
    public static final int LENGTH = 66;
    private static final int[] ENDS = {36, 48, 60};

    /** Where the reels stand, and where they stood before. */
    private int[] stops = {2, 11, 14}, before = stops;

    public SkeletonBlockEntity(BlockPos pos, BlockState state) {
        super(Quinta.SKELETON_ENTITY.get(), pos, state, LENGTH);
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new SkeletonMenu(id, inventory, this);
    }

    public boolean pull(ServerPlayer player, long bet) {
        var random = level.random;
        if (!canBet(player, bet)) return false;
        pull(player, bet, new int[]{random.nextInt(Reels.STOPS), random.nextInt(Reels.STOPS), random.nextInt(Reels.STOPS)});
        return true;
    }

    /** Lets the reels stop at these places. */
    public void pull(ServerPlayer player, long bet, int[] to) {
        before = stops;
        stops = to;
        int times = times();
        settle(player, bet, Values.saturatedMultiply(bet, times), times);
        begin();
    }

    /** How many times the bet these pictures are worth. */
    public int times() {
        return Reels.pays(stops[0], stops[1], stops[2]);
    }

    // ---- the show ----

    /** The picture in the middle of a reel, when it stands still. */
    public Reels.Picture picture(int reel) {
        return Reels.picture(stops[reel]);
    }

    /** Which place of a reel is in the middle now. The part after the point is how far the next one has come. */
    public float position(int reel, float partialTick) {
        float left = Math.max(0, 1 - time(partialTick) / ENDS[reel]);
        int way = Math.floorMod(before[reel] - stops[reel], Reels.STOPS) + (2 + reel) * Reels.STOPS;
        // The reels turn down, so they go through the places backwards. At the end they fall back a little.
        float bounce = left > 0 ? 0 : 0.18f * Math.max(0, 1 - (time(partialTick) - ENDS[reel]) / 5);
        return stops[reel] + way * (0.6f * left + 0.4f * left * left) - bounce;
    }

    /** From 0 for the arm that is up to 1 for the arm that is pulled down. */
    public float arm(float partialTick) {
        float time = time(partialTick);
        return time < 5 ? time / 5 : Mth.clamp(1 - (time - 9) / 9, 0, 1);
    }

    @Override
    void sounds(int time) {
        if (time == 1) hear(SoundEvents.SKELETON_HURT, 0.5f, 0.8f);
        if (time == 6) hear(SoundEvents.LEVER_CLICK, 0.6f, 0.7f);
        for (int end : ENDS) if (time == end) hear(SoundEvents.BONE_BLOCK_PLACE, 0.8f, 0.8f + end / 150f);
        if (time > 6 && time < ENDS[2] && time % 3 == 0) hear(SoundEvents.BONE_BLOCK_HIT, 0.15f, 1.8f);
    }

    @Override
    Component outcome() {
        return Component.translatable("gui.quinta.skeleton.pictures", (Object[]) Arrays.stream(stops)
                .mapToObj(stop -> Component.translatable("gui.quinta.skeleton." + Reels.picture(stop).name().toLowerCase(Locale.ROOT))).toArray());
    }

    @Override
    void saveOutcome(CompoundTag tag) {
        tag.putIntArray("Stops", stops);
        tag.putIntArray("Before", before);
    }

    @Override
    void loadOutcome(CompoundTag tag) {
        int[] now = tag.getIntArray("Stops"), old = tag.getIntArray("Before");
        if (now.length == 3) stops = now;
        before = old.length == 3 ? old : stops;
    }
}
