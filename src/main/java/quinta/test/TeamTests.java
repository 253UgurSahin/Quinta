package quinta.test;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import quinta.*;

import java.util.ArrayList;
import java.util.List;

import static quinta.test.QuintaTests.*;

/** Light Collectors and what runs on their Quint, working together without touching. */
@GameTestHolder(Quinta.ID)
@PrefixGameTestTemplate(false)
public class TeamTests {
    /** A collector with a torch on top, put down by this player. */
    private static CollectorBlockEntity collector(GameTestHelper h, BlockPos pos, Block kind, ServerPlayer owner) {
        h.setBlock(pos, kind);
        h.setBlock(pos.above(), Blocks.TORCH);
        BlockPos at = h.absolutePos(pos);
        if (owner != null) kind.setPlacedBy(h.getLevel(), at, h.getBlockState(pos), owner, new ItemStack(kind));
        return (CollectorBlockEntity) h.getBlockEntity(pos);
    }

    private static CollectorMenu menu(GameTestHelper h, BlockPos pos, ServerPlayer p) {
        p.setShiftKeyDown(false);
        h.useBlock(pos, p);
        check(p.containerMenu instanceof CollectorMenu, "a right-click does not open the collector");
        return (CollectorMenu) p.containerMenu;
    }

    private static void fill(CollectorBlockEntity collector, long amount) {
        CompoundTag tag = collector.saveWithoutMetadata();
        tag.putLong("Stored", amount);
        collector.load(tag);
    }

    /** The menu tells what is going on, and the button moves the Quint to the balance of whoever clicks it. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void collectorOpens(GameTestHelper h) {
        ServerPlayer owner = player(h), guest = player(h);
        CollectorBlockEntity collector = collector(h, POS, Quinta.COLLECTOR_2.get(), owner);
        h.startSequence().thenIdle(70).thenExecute(() -> {
            CollectorMenu menu = menu(h, POS, guest);
            check(collector.stored() >= 60, "too little in it: " + collector.stored());
            same(collector.stored(), menu.stored(), "Quint in the menu");
            same(14, menu.light(), "light of a torch");
            same(14 * 40 / 15, menu.rate(), "Quint per second in the menu");
            same(40 * 1250, menu.capacity(), "room in the menu");
            check(menu.weather() == CollectorMenu.Weather.LAMPS, "weather under a torch: " + menu.weather());
            for (int user = 0; user < CollectorMenu.users().size(); user++) same(0, menu.count(user), "users of kind " + user);
            same(0, Wallet.of(guest).balance(), "balance after only looking");
            long stored = collector.stored();
            check(!menu.clickMenuButton(guest, 5), "there is no button 5");
            check(menu.clickMenuButton(guest, CollectorMenu.TAKE), "the button does nothing");
            same(stored, Wallet.of(guest).balance(), "balance after the button");
            same(0, collector.stored(), "left in the collector");
            menu.broadcastChanges();
            same(0, menu.stored(), "left in the menu");
            check(menu.stillValid(guest), "the menu closes by itself");
            guest.moveTo(guest.getX() + 20, guest.getY(), guest.getZ());
            check(!menu.stillValid(guest), "the menu works from far away");
        }).thenSucceed();
    }

    /** Why it goes slowly or not at all. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void collectorTellsAboutTheLight(GameTestHelper h) {
        ServerPlayer p = player(h);
        BlockPos dark = new BlockPos(0, 2, 0), closed = new BlockPos(4, 2, 0), lamp = new BlockPos(0, 2, 4);
        for (BlockPos pos : List.of(dark, closed, lamp)) h.setBlock(pos, Quinta.COLLECTOR.get());
        h.setBlock(closed.above(), Blocks.STONE);
        h.setBlock(lamp.above(), Blocks.JACK_O_LANTERN);
        h.startSequence().thenIdle(40).thenExecute(() -> {
            check(menu(h, closed, p).weather() == CollectorMenu.Weather.COVERED, "weather under a stone: " + menu(h, closed, p).weather());
            same(0, menu(h, closed, p).rate(), "Quint under a stone");
            check(menu(h, lamp, p).weather() == CollectorMenu.Weather.LAMPS, "weather under a lantern: " + menu(h, lamp, p).weather());
            same(8, menu(h, lamp, p).rate(), "Quint under a lantern");
        }).thenSucceed();
    }

    /** What several blocks need is shared evenly, and nothing goes to waste when one of them is full. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void quintIsSharedEvenly(GameTestHelper h) {
        BlockPos middle = POS;
        SmelterBlockEntity a = FireTests.furnace(h, middle.offset(2, 0, 2)), b = FireTests.furnace(h, middle.offset(-2, 0, -2)),
                full = FireTests.furnace(h, middle.offset(2, 0, -2));
        full.accept(Long.MAX_VALUE);
        long most = full.stored();
        CollectorBlockEntity collector = collector(h, middle, Quinta.COLLECTOR_4.get(), null);
        h.startSequence().thenWaitUntil(() -> check(a.stored() > 0, "nothing yet")).thenExecute(() -> {
            check(Math.abs(a.stored() - b.stored()) <= 1, "not even: " + a.stored() + " and " + b.stored());
            check(a.stored() * 2 >= 460, "only " + a.stored() + " each in the first second");
            same(0, collector.stored(), "kept while others need it");
        }).thenWaitUntil(() -> check(collector.stored() > 0, "nothing left over yet")).thenExecute(() -> {
            same(most, a.stored(), "in the first furnace");
            same(most, b.stored(), "in the second furnace");
            same(most, full.stored(), "in the full furnace");
        }).thenSucceed();
    }

    /** At an Exchange Table the Quint of your own collectors comes to you. That of somebody else does not. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void tableBringsTheQuintOfItsOwner(GameTestHelper h) {
        ServerPlayer p = player(h), other = player(h);
        h.setBlock(POS, Quinta.TABLE.get());
        CollectorBlockEntity mine = collector(h, POS.offset(2, 0, 0), Quinta.COLLECTOR.get(), p),
                theirs = collector(h, POS.offset(-2, 0, 0), Quinta.COLLECTOR_5.get(), other),
                old = collector(h, POS.offset(0, 0, 2), Quinta.COLLECTOR_2.get(), null);
        fill(mine, 1000);
        fill(theirs, 5000);
        fill(old, 300);
        h.useBlock(POS, p);
        ExchangeMenu menu = (ExchangeMenu) p.containerMenu;
        menu.broadcastChanges();
        same(1300, Wallet.of(p).balance(), "balance at the table");
        same(0, mine.stored() + old.stored(), "left in the collectors");
        same(5000, theirs.stored(), "in the collector of somebody else");
        same(2, menu.collectors(), "collectors in the menu");
        h.startSequence().thenIdle(65).thenExecute(() -> {
            fill(mine, 500);
            for (int tick = 0; tick < 20; tick++) menu.broadcastChanges();
            same(0, mine.stored(), "left in the collector while the table is open");
            same(14 * 8 / 15 + 14 * 40 / 15, menu.income(), "per second in the menu");
            other.closeContainer();
            h.useBlock(POS, other);
            other.containerMenu.broadcastChanges();
            check(Wallet.of(other).balance() >= 5000, "the owner of the other collector has " + Wallet.of(other).balance());
        }).thenSucceed();
    }

    /** The portable table does the same, wherever the player stands. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void portableTableCollectsToo(GameTestHelper h) {
        ServerPlayer p = player(h);
        fill(collector(h, POS.offset(2, 0, 0), Quinta.COLLECTOR.get(), p), 1000);
        ItemStack table = new ItemStack(Quinta.PORTABLE_TABLE.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, table);
        table.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        p.containerMenu.broadcastChanges();
        same(1000, Wallet.of(p).balance(), "balance");
        same(1, ((ExchangeMenu) p.containerMenu).collectors(), "collectors in the menu");
        h.succeed();
    }

    /** The owner is saved. Collectors from before there were owners belong to everybody. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void collectorRemembersItsOwner(GameTestHelper h) {
        ServerPlayer p = player(h);
        CollectorBlockEntity collector = collector(h, POS, Quinta.COLLECTOR.get(), p);
        CompoundTag saved = collector.saveWithoutMetadata();
        check(saved.hasUUID("Owner") && saved.getUUID("Owner").equals(p.getUUID()), "owner not saved: " + saved);
        CollectorBlockEntity copy = new CollectorBlockEntity(collector.getBlockPos(), collector.getBlockState());
        copy.load(saved);
        check(copy.saveWithoutMetadata().equals(saved), "changed on the way: " + copy.saveWithoutMetadata());
        saved.remove("Owner");
        copy.load(saved);
        check(!copy.saveWithoutMetadata().contains("Owner"), "an owner out of nowhere");
        h.succeed();
    }

    // ---- the real distance, in a batch of its own ----

    @BeforeBatch(batch = "far")
    public static void farther(ServerLevel level) {
        TestServer.reach(level.getServer(), TestServer.NEAR, TestServer.FAR);
    }

    @AfterBatch(batch = "far")
    public static void closer(ServerLevel level) {
        TestServer.reach(level.getServer(), TestServer.FAR, TestServer.NEAR);
    }

    /** Sixteen blocks away still counts, on all sides and across the border of a chunk, and seventeen does not. */
    @GameTest(template = EMPTY, batch = "far", timeoutTicks = 2000)
    public static void quintTravelsSixteenBlocks(GameTestHelper h) {
        // High above the rooms, where nothing else is.
        BlockPos place = POS.above(60);
        ServerPlayer p = player(h);
        p.moveTo(h.absolutePos(place).getCenter());
        List<BlockPos> inside = new ArrayList<>(), outside = new ArrayList<>();
        for (int[] way : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}, {1, 1, -1}}) {
            inside.add(place.offset(way[0] * 16, way[1] * 16, way[2] * 16));
            outside.add(place.offset(way[0] * 17, way[1] * 17, way[2] * 17));
        }
        inside.forEach(pos -> h.setBlock(pos, Quinta.CONDENSER.get()));
        outside.forEach(pos -> h.setBlock(pos, Quinta.SMELTER.get()));
        List<CondenserBlockEntity> condensers = inside.stream().map(pos -> (CondenserBlockEntity) h.getBlockEntity(pos)).toList();
        condensers.forEach(condenser -> condenser.setTarget(Items.DIAMOND));
        collector(h, place, Quinta.COLLECTOR_4.get(), p);
        h.startSequence().thenWaitUntil(() -> condensers.forEach(condenser -> check(condenser.stored() > 0, "nothing yet at " + condenser.getBlockPos())))
                .thenExecute(() -> {
                    for (BlockPos pos : outside) same(0, ((SmelterBlockEntity) h.getBlockEntity(pos)).stored(), "seventeen blocks away at " + pos);
                    CollectorMenu menu = menu(h, place, p);
                    same(inside.size(), menu.count(0), "Condensers in the menu");
                    same(0, menu.count(1), "furnaces in the menu");
                    p.moveTo(h.absolutePos(inside.get(3)).getCenter());
                    h.useBlock(inside.get(3), p);
                    same(1, ((CondenserMenu) p.containerMenu).collectors(), "collectors in the menu of a Condenser");
                    p.moveTo(h.absolutePos(outside.get(3)).getCenter());
                    h.useBlock(outside.get(3), p);
                    same(0, ((SmelterMenu) p.containerMenu).collectors(), "collectors in the menu of a furnace that is too far away");
                    for (BlockPos pos : inside) h.setBlock(pos, Blocks.AIR);
                    for (BlockPos pos : outside) h.setBlock(pos, Blocks.AIR);
                    h.setBlock(place.above(), Blocks.AIR);
                    h.setBlock(place, Blocks.AIR);
                }).thenSucceed();
    }
}
