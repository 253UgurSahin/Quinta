package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

/**
 * Light Collectors and everything that needs Quint work together over a distance, without touching each other. What is
 * near is a cube around a place. Nothing here ever loads a part of the world that was not there yet.
 */
final class Nearby {
    private Nearby() {}

    private static boolean isNear(BlockPos center, BlockPos pos, int range) {
        return Math.abs(center.getX() - pos.getX()) <= range && Math.abs(center.getY() - pos.getY()) <= range
                && Math.abs(center.getZ() - pos.getZ()) <= range;
    }

    private static void forChunks(Level level, BlockPos center, int range, Consumer<LevelChunk> action) {
        for (int x = SectionPos.blockToSectionCoord(center.getX() - range); x <= SectionPos.blockToSectionCoord(center.getX() + range); x++) {
            for (int z = SectionPos.blockToSectionCoord(center.getZ() - range); z <= SectionPos.blockToSectionCoord(center.getZ() + range); z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null) action.accept(chunk);
            }
        }
    }

    /** The block entities of this kind around a place, the nearest first. */
    static <T> List<T> find(Level level, BlockPos center, Class<T> kind) {
        return find(level, center, kind, Settings.collectorRange());
    }

    static <T> List<T> find(Level level, BlockPos center, Class<T> kind, int range) {
        List<BlockEntity> found = new ArrayList<>();
        forChunks(level, center, range, chunk -> {
            for (BlockEntity block : chunk.getBlockEntities().values()) {
                if (kind.isInstance(block) && !block.isRemoved() && isNear(center, block.getBlockPos(), range)) found.add(block);
            }
        });
        found.sort(Comparator.comparingDouble(block -> block.getBlockPos().distSqr(center)));
        List<T> result = new ArrayList<>(found.size());
        for (BlockEntity block : found) result.add(kind.cast(block));
        return result;
    }

    /** The collectors that reach this place. One with a Far Lens may be twice as far away. */
    static List<CollectorBlockEntity> collectors(Level level, BlockPos center) {
        List<CollectorBlockEntity> found = find(level, center, CollectorBlockEntity.class, Lens.FAR.range());
        found.removeIf(collector -> !isNear(center, collector.getBlockPos(), collector.lens().range()));
        return found;
    }

    /** What is left after sharing, and who got something. */
    record Shared(long left, List<TakesQuint> fed) {
        /** One of those that got something, another one every time. */
        BlockPos to(int number) {
            return ((BlockEntity) fed.get(Math.floorMod(number, fed.size()))).getBlockPos();
        }
    }

    /** Everyone gets as much as the others. What one of them has no room for goes to the rest. */
    static Shared share(long amount, List<TakesQuint> hungry) {
        List<TakesQuint> fed = new ArrayList<>(), left = new ArrayList<>(hungry);
        while (amount > 0 && !left.isEmpty()) {
            long part = Math.max(1, amount / left.size());
            for (Iterator<TakesQuint> all = left.iterator(); all.hasNext(); ) {
                TakesQuint block = all.next();
                long taken = block.accept(Math.min(part, amount));
                amount -= taken;
                if (taken == 0) all.remove();
                else if (!fed.contains(block)) fed.add(block);
            }
        }
        return new Shared(amount, fed);
    }

    /** Shows where the Quint goes. */
    static void spark(Level level, BlockPos from, BlockPos to) {
        if (!(level instanceof ServerLevel server)) return;
        double x = to.getX() - from.getX(), y = to.getY() - from.getY() - 0.4, z = to.getZ() - from.getZ();
        server.sendParticles(Quinta.SPARK.get(), from.getX() + 0.5, from.getY() + 1, from.getZ() + 0.5, 0, x, y, z, 1);
    }

    /** How many of each of these blocks there are around a place. */
    static int[] count(Level level, BlockPos center, List<Block> wanted, int range) {
        int[] counts = new int[wanted.size()];
        forChunks(level, center, range, chunk -> {
            for (int y = level.getSectionIndex(Math.max(level.getMinBuildHeight(), center.getY() - range));
                 y <= level.getSectionIndex(Math.min(level.getMaxBuildHeight() - 1, center.getY() + range)); y++) {
                LevelChunkSection section = chunk.getSection(y);
                // A section knows which blocks are in it, so most of them need no closer look.
                if (section.hasOnlyAir() || !section.maybeHas(state -> wanted.contains(state.getBlock()))) continue;
                BlockPos corner = new BlockPos(chunk.getPos().getMinBlockX(), level.getSectionYFromSectionIndex(y) << 4,
                        chunk.getPos().getMinBlockZ());
                for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(15, 15, 15))) {
                    BlockState state = section.getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
                    int index = wanted.indexOf(state.getBlock());
                    // Of a game that takes up two blocks only one counts.
                    boolean half = state.hasProperty(GameBlock.MAIN) && !state.getValue(GameBlock.MAIN);
                    if (index >= 0 && !half && isNear(center, pos, range)) counts[index]++;
                }
            }
        });
        return counts;
    }

    /** The collectors around a place that give their Quint to this player without being asked. */
    static List<CollectorBlockEntity> collectorsOf(Player player, BlockPos center) {
        List<CollectorBlockEntity> collectors = collectors(player.level(), center);
        collectors.removeIf(collector -> !collector.belongsTo(player));
        return collectors;
    }

    /** For somebody who puts down a block that runs on Quint. */
    static void tellCollectors(Player player, BlockPos pos) {
        int collectors = collectors(player.level(), pos).size();
        player.displayClientMessage(Component.translatable(collectors > 0 ? "message.quinta.fed" : "message.quinta.not_fed",
                Settings.collectorRange(), collectors), true);
    }

    /** Brings what those collectors hold to the balance of the player, who is at a block that uses it. */
    static void collect(Player player, BlockPos center) {
        long total = 0;
        for (CollectorBlockEntity collector : collectorsOf(player, center)) {
            if (collector.stored() == 0) continue;
            collector.sparkTo(center);
            total = Values.saturatedAdd(total, collector.empty());
        }
        if (total > 0) Wallet.of(player).add(player, total);
    }
}
