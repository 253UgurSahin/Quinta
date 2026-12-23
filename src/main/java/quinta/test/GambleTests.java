package quinta.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import quinta.*;

import java.util.HashMap;
import java.util.Map;

import static quinta.test.QuintaTests.*;

/** The games of chance: what they pay, that every Quint is counted once, and that nobody can cheat. */
@GameTestHolder(Quinta.ID)
@PrefixGameTestTemplate(false)
public class GambleTests {
    private static final int BONE = 0, CANDLE = 1, BAT = 2, EYE = 4, MOON = 7, CORE = 11;

    /** Puts a game down at POS, with its front to the south. */
    private static <T extends GameBlockEntity> T game(GameTestHelper h, Block block, Class<T> type) {
        BlockState state = block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
        h.setBlock(POS, state);
        block.setPlacedBy(h.getLevel(), h.absolutePos(POS), h.getBlockState(POS), null, new ItemStack(block));
        return type.cast(h.getBlockEntity(POS));
    }

    private static RouletteBlockEntity table(GameTestHelper h) {
        return game(h, Quinta.ROULETTE.get(), RouletteBlockEntity.class);
    }

    private static SkeletonBlockEntity skeleton(GameTestHelper h) {
        return game(h, Quinta.SKELETON.get(), SkeletonBlockEntity.class);
    }

    /** Somebody who is really in the world and has the game open. */
    private static ServerPlayer guest(GameTestHelper h, long balance) {
        ServerPlayer p = player(h);
        h.getLevel().addNewPlayer(p);
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(POS).above());
        p.moveTo(at.x, at.y, at.z);
        Wallet.of(p).set(p, balance);
        h.useBlock(POS, p);
        check(p.containerMenu instanceof GameMenu, "the game does not open");
        return p;
    }

    private static void leave(GameTestHelper h, ServerPlayer... players) {
        for (ServerPlayer p : players) h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
    }

    private static long balance(ServerPlayer p) {
        return Wallet.of(p).balance();
    }

    /** The same coin on every number: whatever comes out, this brings in 36 of the 37. */
    private static Map<Integer, Long> everywhere(long coin) {
        Map<Integer, Long> bets = new HashMap<>();
        for (int number = 0; number < Roulette.NUMBERS; number++) bets.put(number, coin);
        return bets;
    }

    // ---- the rules ----

    @GameTest(template = EMPTY)
    public static void everyPlaceOnTheTableIsAsGood(GameTestHelper h) {
        int[] covers = new int[Roulette.PLACES];
        for (int place = 0; place < Roulette.PLACES; place++) {
            for (int number = 0; number < Roulette.NUMBERS; number++) if (Roulette.wins(place, number)) covers[place]++;
            same(36, (long) covers[place] * Roulette.pays(place), "what comes back out of 37 bets on place " + place);
        }
        // Every number is in one dozen, in one column and in three of the six fields at the bottom, and the 0 in none.
        for (int number = 0; number < Roulette.NUMBERS; number++) {
            int[] times = new int[3];
            for (int place = Roulette.DOZENS; place < Roulette.PLACES; place++) {
                if (Roulette.wins(place, number)) times[place < Roulette.COLUMNS ? 0 : place < Roulette.LOW ? 1 : 2]++;
            }
            int once = number == 0 ? 0 : 1;
            check(times[0] == once && times[1] == once && times[2] == 3 * once, "places for " + number + ": " + times[0] + " " + times[1] + " " + times[2]);
            same(number, Roulette.number(Roulette.pocket(number)), "number in the pocket of " + number);
        }
        // Next to each other on the wheel lie a red and a black one.
        for (int pocket = 1; pocket < 36; pocket++) {
            check(Roulette.isRed(Roulette.number(pocket)) != Roulette.isRed(Roulette.number(pocket + 1)), "two of one color at " + pocket);
        }
        check(Roulette.wins(Roulette.RED, 32) && Roulette.wins(Roulette.BLACK, 17) && Roulette.wins(Roulette.HIGH, 19) && Roulette.wins(Roulette.LOW, 18)
                && Roulette.wins(Roulette.EVEN, 36) && Roulette.wins(Roulette.ODD, 1) && Roulette.wins(Roulette.DOZENS + 1, 13)
                && Roulette.wins(Roulette.COLUMNS, 34) && Roulette.wins(Roulette.COLUMNS + 2, 3), "the names of the places are mixed up");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void reelsKeepALittle(GameTestHelper h) {
        long all = 0, wins = 0, best = 0;
        int stops = Reels.STOPS;
        for (int a = 0; a < stops; a++) for (int b = 0; b < stops; b++) for (int c = 0; c < stops; c++) {
            int times = Reels.pays(a, b, c);
            all += times;
            if (times >= 2) wins++;
            if (times == 250) best++;
        }
        long pulls = (long) stops * stops * stops;
        check(all * 100 >= pulls * 94 && all * 100 <= pulls * 95, "of 100 Quint come back " + all * 100.0 / pulls);
        check(wins * 6 >= pulls && best == 8, "wins: " + wins + ", three cores: " + best);
        same(3, Reels.pays(BONE, BONE, BONE), "three bones");
        same(0, Reels.pays(BONE, BONE, CANDLE), "two bones");
        same(1, Reels.pays(CANDLE, BONE, CANDLE), "two candles");
        same(10, Reels.pays(BAT, BAT, BAT), "three bats");
        same(2, Reels.pays(BONE, BAT, BAT), "two bats");
        same(20, Reels.pays(EYE, EYE, EYE), "three eyes");
        same(4, Reels.pays(MOON, MOON, CORE), "two moons");
        same(250, Reels.pays(CORE, CORE, CORE), "three cores");
        same(0, Reels.pays(BONE, CANDLE, BAT), "three different ones");
        h.succeed();
    }

    // ---- playing ----

    @GameTest(template = EMPTY)
    public static void rouletteCountsEveryQuintOnce(GameTestHelper h) {
        RouletteBlockEntity table = table(h);
        ServerPlayer first = guest(h, 10_000), second = guest(h, 5_000);
        // The second one has not bet yet, so the ball waits.
        check(table.bet(first, Map.of(17, 100L, Roulette.BLACK, 200L, Roulette.LOW, 300L, 5, 400L)), "the bets do not go on the table");
        check(!table.isMoving() && table.waiting() == RouletteBlockEntity.LAST_CALL, "the ball does not wait for the other player");
        same(10_000, balance(first), "balance before the ball rolls");
        check(!table.bet(first, Map.of(17, 100L)), "somebody bets twice");
        table.roll(17);
        same(10_000 - 1_000 + 3_600 + 400 + 600, balance(first), "balance after a number, black and low");
        same(5_000, balance(second), "balance of the one who did not bet");
        check(table.isMoving() && table.number() == 17, "the ball does not roll to 17");
        // Not a second time while it rolls.
        check(!table.bet(second, Map.of(17, 100L)) && !table.hasBet(second), "a bet when the number is known already");
        // Losing.
        CompoundTag still = table.saveWithoutMetadata();
        table.load(still);
        same(17, table.number(), "number after saving");
        leave(h, first, second);
        h.succeed();
    }

    /** When everybody has bet the ball rolls at once, and nobody hears before the end what has come out. */
    @GameTest(template = EMPTY, timeoutTicks = 2000)
    public static void rouletteRollsWhenEverybodyIsReady(GameTestHelper h) {
        RouletteBlockEntity table = table(h);
        ServerPlayer first = guest(h, 10_000), second = guest(h, 5_000);
        int[] rolled = new int[1];
        h.startSequence().thenWaitUntil(() -> check(h.getLevel().shouldTickBlocksAt(h.absolutePos(POS)), "asleep")).thenExecute(() -> {
            table.bet(first, everywhere(100));
            table.bet(second, everywhere(10));
            check(table.isMoving(), "the ball waits for nobody");
            same(9_900, balance(first), "balance of the first");
            same(4_990, balance(second), "balance of the second");
            rolled[0] = table.number();
        }).thenWaitUntil(() -> check(!table.isMoving(), "still rolling")).thenExecute(() -> {
            same(rolled[0], table.number(), "number in the end");
            same(9_900, balance(first), "balance of the first in the end");
            // Alone at the table it can go on at once.
            second.closeContainer();
            check(table.bet(first, everywhere(100)) && table.isMoving(), "no second game");
            same(9_800, balance(first), "balance after two games");
            same(4_990, balance(second), "balance of the one who left");
            same(2, table.numbers().size(), "numbers on the table");
            leave(h, first, second);
        }).thenSucceed();
    }

    /** Somebody who does not bet cannot keep the others waiting for ever, and whoever walks away loses nothing. */
    @GameTest(template = EMPTY, timeoutTicks = 3000)
    public static void lastCall(GameTestHelper h) {
        RouletteBlockEntity table = table(h);
        ServerPlayer first = guest(h, 10_000), second = guest(h, 5_000);
        h.startSequence().thenWaitUntil(() -> check(h.getLevel().shouldTickBlocksAt(h.absolutePos(POS)), "asleep")).thenExecute(() -> {
            table.bet(first, everywhere(100));
            first.closeContainer();
        }).thenWaitUntil(() -> check(table.waiting() == 0, "still waiting for nobody")).thenExecute(() -> {
            check(!table.isMoving() && !table.hasBet(first), "it plays without the player");
            same(10_000, balance(first), "balance of the one who walked away");
            h.useBlock(POS, first);
            check(table.bet(first, everywhere(100)) && !table.isMoving(), "no wait for the other");
        }).thenIdle(20).thenExecute(() -> check(table.waiting() > 0 && !table.isMoving(), "too fast: " + table.waiting()))
                .thenWaitUntil(() -> check(table.isMoving(), "the ball does not roll without the other")).thenExecute(() -> {
            same(9_900, balance(first), "balance after the last call");
            same(5_000, balance(second), "balance of the other");
            leave(h, first, second);
        }).thenSucceed();
    }

    /** What somebody has spent in the meantime is not on the table any more. */
    @GameTest(template = EMPTY)
    public static void nobodyBetsWhatIsGone(GameTestHelper h) {
        RouletteBlockEntity table = table(h);
        ServerPlayer first = guest(h, 10_000), second = guest(h, 5_000);
        check(table.bet(first, Map.of(17, 10_000L)), "no bet of everything");
        Wallet.of(first).set(first, 9_999);
        table.roll(17);
        same(9_999, balance(first), "balance after spending it elsewhere");
        same(5_000, balance(second), "balance of the other");
        leave(h, first, second);
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void badBetsAreRefused(GameTestHelper h) {
        RouletteBlockEntity table = table(h);
        ServerPlayer p = guest(h, 50_000);
        for (Map<Integer, Long> bad : java.util.List.<Map<Integer, Long>>of(Map.of(), Map.of(3, 0L), Map.of(3, -100L), Map.of(3, 200L, 4, -100L), Map.of(3, 50_001L),
                Map.of(3, 30_000L, 4, 30_000L), Map.of(-1, 100L), Map.of(Roulette.PLACES, 100L), Map.of(3, Long.MAX_VALUE, 4, Long.MAX_VALUE),
                Map.of(3, Long.MAX_VALUE, 4, Long.MIN_VALUE), Map.of(3, Long.MIN_VALUE))) {
            check(!table.bet(p, bad) && !table.isMoving() && table.waiting() == 0, "a bet that makes no sense: " + bad);
            same(50_000, balance(p), "balance after " + bad);
        }
        // More than the highest bet, by somebody who has it.
        Wallet.of(p).set(p, 10_000_000);
        check(!table.bet(p, Map.of(3, Settings.highestBet() + 1)) && !table.isMoving(), "more than the highest bet");
        check(!table.bet(p, everywhere(Settings.highestBet() / 30)), "all together more than the highest bet");
        same(10_000_000, balance(p), "balance in the end");
        check(table.bet(p, Map.of(3, Settings.highestBet())), "not even the highest bet");
        leave(h, p);
        h.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 2000)
    public static void skeletonPays(GameTestHelper h) {
        SkeletonBlockEntity skeleton = skeleton(h);
        ServerPlayer p = guest(h, 10_000);
        GameMenu menu = (GameMenu) p.containerMenu;
        skeleton.pull(p, 1_000, new int[]{BAT, CORE, BAT});
        same(11_000, balance(p), "balance after two bats");
        check(!menu.clickMenuButton(p, 0) && !skeleton.pull(p, 100), "a second pull while the reels turn");
        same(11_000, balance(p), "balance after a pull that does not count");
        h.startSequence().thenWaitUntil(() -> check(!skeleton.isMoving(), "still turning")).thenExecute(() -> {
            skeleton.pull(p, 100, new int[]{CORE, CORE, CORE});
            same(11_000 - 100 + 25_000, balance(p), "balance after three cores");
        }).thenWaitUntil(() -> check(!skeleton.isMoving(), "still turning after the second pull")).thenExecute(() -> {
            // By the button, and with luck.
            long before = balance(p);
            check(menu.clickMenuButton(p, 2) && skeleton.isMoving(), "the button does nothing");
            same(before - 10_000 + 10_000L * skeleton.times(), balance(p), "balance after a pull with the button");
            check(!menu.clickMenuButton(p, 3) && !menu.clickMenuButton(p, -1), "a button that is not there");
        }).thenWaitUntil(() -> check(!skeleton.isMoving(), "still turning after the button")).thenExecute(() -> {
            Wallet.of(p).set(p, 99);
            check(!menu.clickMenuButton(p, 0) && !skeleton.isMoving(), "a pull without enough Quint");
            same(99, balance(p), "balance of somebody poor");
            leave(h, p);
        }).thenSucceed();
    }

    /** The pictures in the menu are the ones that were paid for. */
    @GameTest(template = EMPTY)
    public static void reelsStopWhereTheyShould(GameTestHelper h) {
        SkeletonBlockEntity skeleton = skeleton(h);
        ServerPlayer p = guest(h, 1_000_000);
        for (int[] stops : new int[][]{{0, 0, 0}, {23, 1, 12}, {7, 7, 7}, {11, 23, 11}}) {
            skeleton.pull(p, 100, stops);
            SkeletonBlockEntity shown = new SkeletonBlockEntity(skeleton.getBlockPos(), skeleton.getBlockState());
            shown.handleUpdateTag(skeleton.getUpdateTag());
            check(shown.isMoving(), "the others do not see that it moves");
            shown.load(skeleton.saveWithoutMetadata());
            for (int reel = 0; reel < 3; reel++) {
                check(shown.picture(reel) == Reels.picture(stops[reel]), "picture on reel " + reel);
            }
            CompoundTag over = skeleton.getUpdateTag();
            over.putInt("Time", -1);
            shown.handleUpdateTag(over);
            for (int reel = 0; reel < 3; reel++) check(Math.abs(shown.position(reel, 0) - stops[reel]) < 0.001f, "reel " + reel + " stands at " + shown.position(reel, 0));
            check(shown.arm(0) == 0, "the arm is still down");
        }
        RouletteBlockEntity table = new RouletteBlockEntity(skeleton.getBlockPos(), Quinta.ROULETTE.get().defaultBlockState());
        CompoundTag tag = new CompoundTag();
        tag.putIntArray("Numbers", new int[]{17, 40, -3, 5});
        table.load(tag);
        same(2, table.numbers().size(), "numbers that exist");
        check(table.wheel(0) == 0 && table.height(0) == 0 && Math.abs(table.ball(0) - Roulette.pocket(17) * 360f / 37) < 0.01f, "the ball lies at " + table.ball(0));
        leave(h, p);
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = "no_games")
    public static void gamesCanBeSwitchedOff(GameTestHelper h) {
        SkeletonBlockEntity skeleton = skeleton(h);
        ServerPlayer p = guest(h, 1_000);
        var server = h.getLevel().getServer();
        check(Settings.gamesAreOn() && p.containerMenu.stillValid(p), "off already");
        TestServer.change(server, "highest_bet = 100000", "highest_bet = 500");
        long highest = Settings.highestBet();
        boolean tooHigh = skeleton.pull(p, 1_000), low = skeleton.pull(p, 100);
        TestServer.change(server, "highest_bet = 500", "highest_bet = 100000");
        String on = "\ton = true\n\t#The most Quint somebody can bet", off = on.replace("true", "false");
        TestServer.change(server, on, off);
        boolean valid = p.containerMenu.stillValid(p), pulled = skeleton(h).pull(p, 100);
        p.closeContainer();
        h.useBlock(POS, p);
        boolean opened = p.containerMenu instanceof GameMenu;
        TestServer.change(server, off, on);
        leave(h, p);
        check(highest == 500 && !tooHigh && low, "the highest bet does not count: " + highest + " " + tooHigh + " " + low);
        check(!valid, "the menu stays open");
        check(!pulled, "somebody plays");
        check(!opened, "it still opens");
        h.succeed();
    }

    // ---- the blocks ----

    private static int onTheGround(GameTestHelper h, Block block) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(POS)).inflate(3), e -> e.getItem().is(block.asItem()))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** Puts the block against the ground at POS, looking to the north. Its front points to the player then. */
    private static boolean put(GameTestHelper h, ServerPlayer p, Block block) {
        ItemStack stack = new ItemStack(block);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        p.setYRot(180);
        p.setXRot(60);
        BlockPos below = h.absolutePos(POS.below());
        h.setBlock(POS.below(), Blocks.STONE);
        stack.useOn(new BlockPlaceContext(new UseOnContext(p, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(below).add(0, 0.5, 0), Direction.UP, below, false))));
        return stack.isEmpty();
    }

    @GameTest(template = EMPTY)
    public static void gamesTakeUpTwoBlocks(GameTestHelper h) {
        ServerPlayer p = player(h);
        for (Block block : new Block[]{Quinta.ROULETTE.get(), Quinta.SKELETON.get()}) {
            boolean table = block == Quinta.ROULETTE.get();
            BlockPos right = table ? POS.east() : POS.above();
            // Breaking either half gives one back. In creative mode it gives nothing.
            for (BlockPos broken : new BlockPos[]{POS, right}) {
                for (GameType mode : new GameType[]{GameType.SURVIVAL, GameType.CREATIVE}) {
                    p.setGameMode(GameType.SURVIVAL);
                    check(put(h, p, block), block + " cannot be placed");
                    check(h.getBlockEntity(POS) instanceof GameBlockEntity && h.getBlockState(right).is(block) && h.getBlockEntity(right) == null, "not two halves: " + block);
                    h.useBlock(broken, p);
                    check(p.containerMenu instanceof GameMenu, "this half does not open: " + broken);
                    p.closeContainer();
                    p.setGameMode(mode);
                    p.gameMode.destroyBlock(h.absolutePos(broken));
                    check(h.getBlockState(POS).isAir() && h.getBlockState(right).isAir(), "something is left of " + block);
                    same(mode == GameType.SURVIVAL ? 1 : 0, onTheGround(h, block), "dropped by " + block + " in " + mode + " at " + broken);
                    h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(POS)).inflate(3)).forEach(Entity::discard);
                }
            }
            // Without room for the other half.
            p.setGameMode(GameType.SURVIVAL);
            h.setBlock(right, Blocks.STONE);
            if (table) {
                // The other way around there is room.
                check(put(h, p, block) && h.getBlockState(POS).is(block) && h.getBlockEntity(POS) == null, "not to the other side");
                check(h.getBlockEntity(POS.west()) instanceof RouletteBlockEntity, "no wheel on the left");
                h.setBlock(POS, Blocks.AIR);
                check(h.getBlockState(POS.west()).isAir(), "half a table");
                h.setBlock(POS.west(), Blocks.STONE);
            }
            check(!put(h, p, block) && h.getBlockState(POS).isAir(), "placed without room: " + block);
            h.setBlock(right, Blocks.AIR);
            h.setBlock(POS.west(), Blocks.AIR);
            h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(POS)).inflate(3)).forEach(Entity::discard);
        }
        h.succeed();
    }

    /** A collector nearby pays the player at the table, and counts the table once although it takes up two blocks. */
    @GameTest(template = EMPTY, timeoutTicks = 2000)
    public static void collectorsPayAtTheTable(GameTestHelper h) {
        table(h);
        ServerPlayer p = guest(h, 0);
        BlockPos at = new BlockPos(2, 2, 3);
        h.setBlock(at, Quinta.COLLECTOR.get());
        Quinta.COLLECTOR.get().setPlacedBy(h.getLevel(), h.absolutePos(at), h.getBlockState(at), p, new ItemStack(Quinta.COLLECTOR.get()));
        CollectorBlockEntity collector = (CollectorBlockEntity) h.getBlockEntity(at);
        CompoundTag tag = collector.saveWithoutMetadata();
        tag.putLong("Stored", 700);
        collector.load(tag);
        h.startSequence().thenWaitUntil(() -> {
            p.containerMenu.broadcastChanges();
            check(balance(p) >= 700, "nothing yet");
        }).thenExecute(() -> {
            p.closeContainer();
            h.useBlock(at, p);
            CollectorMenu menu = (CollectorMenu) p.containerMenu;
            int kinds = 0, tables = 0;
            for (int i = 0; i < CollectorMenu.users().size(); i++) {
                if (CollectorMenu.users().get(i) == Quinta.ROULETTE.get()) tables = menu.count(i);
                else kinds += menu.count(i);
            }
            same(1, tables, "tables near the collector");
            same(0, kinds, "other things near the collector");
            leave(h, p);
        }).thenSucceed();
    }
}
