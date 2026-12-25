package quinta.test;

import com.google.gson.JsonObject;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementRewards;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.advancements.FrameType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import quinta.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static quinta.test.QuintaTests.*;

/** The goals, which are advancements of the game itself. */
@GameTestHolder(Quinta.ID)
@PrefixGameTestTemplate(false)
public class GoalTests {
    private static final String KEY = "advancements.quinta.";

    private static Map<String, Advancement> goals(GameTestHelper h) {
        Map<String, Advancement> goals = new TreeMap<>();
        for (Advancement advancement : h.getLevel().getServer().getAdvancements().getAllAdvancements()) {
            ResourceLocation id = advancement.getId();
            if (id.getNamespace().equals(Quinta.ID) && id.getPath().startsWith("goals/")) goals.put(id.getPath().substring(6), advancement);
        }
        return goals;
    }

    /** These goals, and no others, have been reached since the last time we looked. */
    private static void reached(GameTestHelper h, ServerPlayer p, Set<String> before, String... names) {
        Set<String> now = new TreeSet<>(), expected = new TreeSet<>(before);
        goals(h).forEach((name, goal) -> {
            if (p.getAdvancements().getOrStartProgress(goal).isDone()) now.add(name);
        });
        expected.addAll(List.of(names));
        Set<String> early = new TreeSet<>(now), late = new TreeSet<>(expected);
        early.removeAll(expected);
        late.removeAll(now);
        check(early.isEmpty() && late.isEmpty(), "reached too early: " + early + ", not reached: " + late);
        before.addAll(now);
    }

    private static void receive(ServerPlayer p, Item item) {
        p.getInventory().add(new ItemStack(item));
        p.inventoryMenu.broadcastChanges();
    }

    /** Puts a block down by hand, on top of the block below it. */
    static void place(GameTestHelper h, ServerPlayer p, Block block, BlockPos pos) {
        BlockPos below = h.absolutePos(pos.below());
        ItemStack stack = new ItemStack(block);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(below), Direction.UP, below, false)));
        h.assertBlockPresent(block, pos);
    }

    /** Every goal is there, with its words and a place of its own on the tab. */
    @GameTest(template = EMPTY)
    public static void goalsAreComplete(GameTestHelper h) throws IOException {
        JsonObject words = words();
        Set<String> written = new TreeSet<>();
        for (String key : words.keySet()) {
            if (key.startsWith(KEY) && key.endsWith(".title")) written.add(key.substring(KEY.length(), key.length() - 6));
        }
        Map<String, Advancement> goals = goals(h);
        check(goals.keySet().equals(written), "goals " + goals.keySet() + ", but words for " + written);
        same(50, goals.size(), "goals");
        Advancement root = goals.get("root");
        check(root.getId().equals(Guide.GOALS), "the book opens something else");
        check(Quinta.class.getResource("/assets/quinta/" + root.getDisplay().getBackground().getPath()) != null, "no background");
        Set<String> places = new HashSet<>();
        goals.forEach((name, goal) -> {
            DisplayInfo display = goal.getDisplay();
            check(words.has(KEY + name + ".description"), "no description of " + name);
            check(!display.getIcon().isEmpty(), "no icon for " + name);
            check(goal.getRoot() == root, name + " is on another tab");
            // The first one is only there to show the tab, so nobody hears about it.
            check(display.shouldShowToast() != (goal == root) && display.shouldAnnounceChat() != (goal == root), "message for " + name);
            check((goal.getRewards() != AdvancementRewards.EMPTY) == (display.getFrame() == FrameType.CHALLENGE), "reward for " + name);
            check(places.add(display.getX() + ", " + display.getY()), name + " is on top of another goal");
            // The window is 234 wide and a goal takes 28.
            check(display.getX() <= 7, name + " is too far to the right");
        });
        h.succeed();
    }

    /** Playing through the goals: each is reached by doing what it says, and not a moment before. */
    @GameTest(template = EMPTY, batch = "goals")
    public static void goalsAreReachedOneByOne(GameTestHelper h) {
        ServerPlayer p = player(h);
        p.initInventoryMenu();
        Set<String> done = new TreeSet<>();
        reached(h, p, done);
        CriteriaTriggers.TICK.trigger(p);
        reached(h, p, done, "root");
        receive(p, Items.DIAMOND);
        receive(p, Items.BOOK);
        reached(h, p, done);
        receive(p, Quinta.BOOK.get());
        reached(h, p, done, "forbidden_reading");
        receive(p, Quinta.INGOT.get());
        reached(h, p, done, "fifth_element");
        receive(p, Quinta.CORE.get());
        reached(h, p, done, "heart_of_magic");

        // Black magic. RitualTests does the rituals for real; here it is only about which one counts for what.
        receive(p, Quinta.DAGGER.get());
        reached(h, p, done);
        receive(p, Quinta.SOUL.get());
        reached(h, p, done, "soul_collector");
        receive(p, Quinta.DARK_CORE.get());
        reached(h, p, done, "heart_of_darkness");
        int rituals = 0;
        for (Ritual ritual : Ritual.values()) {
            Feat.RITUAL.done(p, new ItemStack(ritual.offerings().get(0)), ++rituals);
            switch (ritual) {
                case SERVANT -> reached(h, p, done, "skeleton_crew");
                case RETURN -> reached(h, p, done, "the_dark_arts");
                case PACT -> reached(h, p, done, "cheating_death");
                case BLOOD_MOON -> reached(h, p, done, "red_sky_at_night", "master_of_the_dark_arts");
                default -> reached(h, p, done);
            }
        }

        // Games of chance: playing, and winning much enough at the right one.
        Feat.GAMBLE.done(p, new ItemStack(Quinta.SKELETON.get()), 0);
        reached(h, p, done, "try_your_luck");
        Feat.GAMBLE.done(p, new ItemStack(Quinta.SKELETON.get()), 10);
        Feat.GAMBLE.done(p, new ItemStack(Quinta.ROULETTE.get()), 3);
        reached(h, p, done);
        Feat.GAMBLE.done(p, new ItemStack(Quinta.ROULETTE.get()), 36);
        reached(h, p, done, "on_the_nose");
        Feat.GAMBLE.done(p, new ItemStack(Quinta.SKELETON.get()), 20);
        reached(h, p, done, "the_skeleton_smiles");

        // Trading. Only having a table is not enough.
        receive(p, Quinta.TABLE.get().asItem());
        reached(h, p, done);
        Wallet wallet = Wallet.of(p);
        ExchangeMenu menu = new ExchangeMenu(1, p.getInventory());
        check(!wallet.sell(p, new ItemStack(Items.BEDROCK)), "sold bedrock");
        menu.take(p, Items.DIAMOND, false);
        reached(h, p, done);
        wallet.sell(p, new ItemStack(Items.DIAMOND));
        reached(h, p, done, "everything_has_a_price");
        menu.take(p, Items.EMERALD, true);
        reached(h, p, done);
        menu.take(p, Items.DIAMOND, true);
        reached(h, p, done, "fair_trade");
        receive(p, Quinta.PORTABLE_TABLE.get());
        reached(h, p, done, "wandering_trader");
        wallet.set(p, 999_999);
        reached(h, p, done);
        wallet.add(p, 1);
        reached(h, p, done, "quintillionaire");
        wallet.set(p, 99_999_999);
        reached(h, p, done);
        wallet.add(p, 1);
        reached(h, p, done, "richer_than_the_king");
        // The diamond was the first item. Selling the same thing again does not count.
        wallet.set(p, 0);
        List<Item> goods = new ArrayList<>(Values.all().keySet());
        goods.remove(Items.DIAMOND);
        for (int i = 0; i < 98; i++) wallet.sell(p, new ItemStack(goods.get(i)));
        for (int i = 0; i < 98; i++) wallet.sell(p, new ItemStack(goods.get(i)));
        reached(h, p, done);
        wallet.sell(p, new ItemStack(goods.get(98)));
        reached(h, p, done, "general_store");
        for (int i = 99; i < 498; i++) wallet.sell(p, new ItemStack(goods.get(i)));
        reached(h, p, done);
        wallet.sell(p, new ItemStack(goods.get(498)));
        reached(h, p, done, "everything_must_go");

        // Light. The lantern has to be on a collector, not on something else.
        h.setBlock(new BlockPos(0, 1, 0), Blocks.STONE);
        h.setBlock(new BlockPos(2, 1, 0), Quinta.COLLECTOR_2.get());
        place(h, p, Blocks.JACK_O_LANTERN, new BlockPos(0, 2, 0));
        place(h, p, Blocks.PUMPKIN, new BlockPos(2, 2, 0));
        reached(h, p, done);
        h.setBlock(new BlockPos(2, 2, 0), Blocks.AIR);
        place(h, p, Blocks.JACK_O_LANTERN, new BlockPos(2, 2, 0));
        reached(h, p, done, "night_shift");
        receive(p, Quinta.COLLECTOR.get().asItem());
        reached(h, p, done, "catch_the_sun");
        receive(p, Quinta.COLLECTOR_4.get().asItem());
        reached(h, p, done);
        receive(p, Quinta.COLLECTOR_5.get().asItem());
        reached(h, p, done, "enlightened");
        // It also counts when the lantern was there first.
        ServerPlayer other = player(h);
        h.setBlock(new BlockPos(4, 1, 0), Blocks.STONE);
        h.setBlock(new BlockPos(4, 3, 0), Blocks.JACK_O_LANTERN);
        place(h, other, Quinta.COLLECTOR_3.get(), new BlockPos(4, 2, 0));
        reached(h, other, new TreeSet<>(), "night_shift");

        // Pouches, in any order.
        receive(p, Quinta.POUCHES.get(Pouch.GOLDEN).get());
        reached(h, p, done, "bag_of_tricks");
        for (Pouch pouch : List.of(Pouch.COPPER, Pouch.EMERALD, Pouch.IRON)) receive(p, Quinta.POUCHES.get(pouch).get());
        reached(h, p, done);
        receive(p, Quinta.POUCHES.get(Pouch.DIAMOND).get());
        reached(h, p, done, "mixed_bag");

        // Chests. Having one is not enough, it has to be locked, and that is not the same as unlocking it.
        for (Coffer chest : Coffer.values()) {
            reached(h, p, done);
            receive(p, Quinta.COFFERS.get(chest).get().asItem());
        }
        reached(h, p, done, "treasure_chamber");
        BlockPos chest = new BlockPos(0, 2, 2);
        h.setBlock(chest.below(), Blocks.STONE);
        place(h, p, Quinta.COFFERS.get(Coffer.COPPER).get(), chest);
        h.useBlock(chest, p);
        reached(h, p, done);
        ((CofferMenu) p.containerMenu).clickMenuButton(p, CofferMenu.TURN_KEY);
        reached(h, p, done, "under_lock_and_key");
        p.closeContainer();

        // Shifting: 24 blocks of the 25, and then all of them.
        for (BlockPos pos : BlockPos.betweenClosed(0, 4, 0, 4, 4, 4)) h.setBlock(pos, Blocks.WHITE_WOOL);
        BlockPos middle = new BlockPos(2, 4, 2), corner = new BlockPos(0, 4, 4);
        h.setBlock(corner, Blocks.GLASS);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Quinta.STONE.get()));
        for (int i = 0; i < 2; i++) p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        reached(h, p, done);
        shift(h, p, middle);
        reached(h, p, done, "shapeshifter");
        h.setBlock(corner, h.getBlockState(middle).getBlock());
        shift(h, p, middle);
        reached(h, p, done, "sweeping_change");

        // Coins. Only a whole stack of golden ones is a hoard.
        p.getInventory().clearContent();
        receive(p, Quinta.IRON_COIN.get());
        reached(h, p, done, "cold_hard_quint");
        for (int i = 0; i < 63; i++) receive(p, Quinta.GOLDEN_COIN.get());
        receive(p, Quinta.COPPER_COIN.get());
        reached(h, p, done);
        receive(p, Quinta.GOLDEN_COIN.get());
        reached(h, p, done, "dragon_hoard");

        // A stall with something in it that is not for sale does not count.
        TradeTests.stall(h, p);
        StallMenu stall = TradeTests.visit(h, p);
        TradeTests.offer(stall, p, 0, new ItemStack(Items.APPLE, 5), 0);
        stall.removed(p);
        reached(h, p, done);
        stall.setPrice(0, 10);
        stall.removed(p);
        reached(h, p, done, "open_for_business");

        // Repaired completely, and not just a little.
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        pickaxe.setDamageValue(2);
        p.getInventory().setItem(20, pickaxe);
        p.getInventory().setItem(21, new ItemStack(Quinta.CHARM.get()));
        CharmTests.seconds(p, 1);
        same(1, pickaxe.getDamageValue(), "damage of the pickaxe");
        reached(h, p, done);
        CharmTests.seconds(p, 1);
        reached(h, p, done, "good_as_new");

        // The other candle does not count.
        BlockPos candle = new BlockPos(0, 1, 4);
        p.getInventory().clearContent();
        h.setBlock(candle, Quinta.HARVEST_CANDLE.get());
        h.useBlock(candle, p);
        reached(h, p, done);
        h.setBlock(candle, Quinta.WARD_CANDLE.get());
        h.useBlock(candle, p);
        reached(h, p, done, "sleep_tight");
        h.setBlock(candle, Blocks.AIR);

        // All of the decoration.
        List<Block> decoration = List.of(Quinta.GILDED_PLANKS.get(), Quinta.GILDED_STAIRS.get(), Quinta.GILDED_SLAB.get(),
                Quinta.PARCHMENT.get(), Quinta.DAMASK.get(), Quinta.CANDLES.get(), Quinta.SKULL_CANDLE.get(), Quinta.CANDELABRA.get(),
                Quinta.BOTTLE.get());
        for (Block block : decoration) receive(p, block.asItem());
        reached(h, p, done);
        receive(p, Quinta.CIRCLE.get().asItem());
        reached(h, p, done, "dark_and_cozy");

        // The night. A sword without the right book does not count, and neither does anybody else who dies.
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(net.minecraft.world.item.enchantment.Enchantments.MOB_LOOTING, 3);
        p.getInventory().add(sword.copy());
        p.inventoryMenu.broadcastChanges();
        reached(h, p, done);
        sword.enchant(Quinta.SOUL_REAPER.get(), 1);
        p.getInventory().add(sword);
        p.inventoryMenu.broadcastChanges();
        reached(h, p, done, "grim_reaper");
        kill(h, p, Quinta.NOSFERATU.get());
        reached(h, p, done);
        kill(h, p, Quinta.GRAVEKEEPER.get());
        reached(h, p, done, "rest_in_peace");
        kill(h, p, Quinta.COUNTESS.get());
        reached(h, p, done, "the_last_drop");
        Feat.DEAL.done(p, new ItemStack(Items.ENDER_PEARL), 1);
        reached(h, p, done, "midnight_market");
        Feat.SURVIVE.done(p, ItemStack.EMPTY, 19);
        reached(h, p, done);
        Feat.SURVIVE.done(p, ItemStack.EMPTY, 20);
        reached(h, p, done, "night_of_the_living");
        Feat.FIT_LENS.done(p, new ItemStack(Quinta.LENSES.get(Lens.SUN).get()), 1);
        reached(h, p, done, "through_the_looking_glass");
        receive(p, Quinta.VESSEL.get().asItem());
        reached(h, p, done, "for_a_rainy_day");
        Feat.CATCH_SOUL.done(p, new ItemStack(Quinta.SOUL.get()), 1);
        reached(h, p, done, "ghost_in_the_cage");

        // What is left takes a condenser or a fire: see the next tests.
        Set<String> rest = new TreeSet<>(goals(h).keySet());
        rest.removeAll(done);
        check(rest.equals(Set.of("out_of_thin_air", "hands_off", "diamonds_from_daylight", "the_great_work",
                "playing_with_fire", "green_light")), "never reached: " + rest);
        h.succeed();
    }

    private static void kill(GameTestHelper h, ServerPlayer p, net.minecraft.world.entity.EntityType<?> who) {
        CriteriaTriggers.PLAYER_KILLED_ENTITY.trigger(p, who.create(h.getLevel()), p.damageSources().playerAttack(p));
    }

    /** What a condenser does counts for everyone who is near when it happens. */
    @GameTest(template = EMPTY, batch = "goals_condenser", timeoutTicks = 200)
    public static void goalsCountWhatACondenserDoes(GameTestHelper h) {
        ServerPlayer near = player(h), far = player(h);
        // High up, where the machines that other tests left behind are too far away to count.
        near.moveTo(near.getX(), h.absolutePos(POS).getY() + 15, near.getZ());
        far.moveTo(far.getX(), h.absolutePos(POS).getY() + 18, far.getZ());
        List<ServerPlayer> players = List.of(near, far);
        players.forEach(h.getLevel()::addNewPlayer);
        Set<String> done = new TreeSet<>();
        CondenserBlockEntity c = ironMaker(h, POS);
        h.startSequence().thenIdle(10).thenExecute(() -> {
            same(4, ready(c), "iron made");
            reached(h, near, done, "root", "out_of_thin_air");
            h.setBlock(POS.below(), Blocks.BARREL);
        }).thenIdle(10).thenExecute(() -> {
            same(0, ready(c), "iron left in the condenser");
            reached(h, near, done, "hands_off");
            // Three of level V and one of level IV are not enough.
            for (BlockPos side : List.of(POS.above(), POS.east(), POS.west())) h.setBlock(side, Quinta.COLLECTOR_5.get());
            h.setBlock(POS.north(), Quinta.COLLECTOR_4.get());
            c.items().setStackInSlot(0, new ItemStack(Items.REDSTONE, 20));
        }).thenIdle(10).thenExecute(() -> {
            check(iron(h, POS.below()) >= 8, "nothing made with three collectors");
            reached(h, near, done);
            // Four of them that do nothing do not count either.
            c.setTarget(Items.AIR);
            h.setBlock(POS.north(), Quinta.COLLECTOR_5.get());
        }).thenIdle(10).thenExecute(() -> {
            reached(h, near, done);
            c.setTarget(Items.IRON_INGOT);
            c.items().setStackInSlot(0, new ItemStack(Items.REDSTONE, 20));
        }).thenIdle(10).thenExecute(() -> {
            reached(h, near, done, "the_great_work");
            c.setTarget(Items.DIAMOND);
            c.items().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 33));
        }).thenIdle(10).thenExecute(() -> {
            reached(h, near, done, "diamonds_from_daylight");
            reached(h, far, new TreeSet<>(), "root");
            players.forEach(player -> h.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED));
        }).thenSucceed();
    }

    /** The same goes for an Alchemist's Furnace and a Harvest Candle. */
    @GameTest(template = EMPTY, batch = "goals_fire", timeoutTicks = 600)
    public static void goalsCountWhatFireDoes(GameTestHelper h) {
        ServerPlayer near = player(h), far = player(h);
        near.moveTo(near.getX(), h.absolutePos(POS).getY() + 15, near.getZ());
        far.moveTo(far.getX(), h.absolutePos(POS).getY() + 18, far.getZ());
        List<ServerPlayer> players = List.of(near, far);
        players.forEach(h.getLevel()::addNewPlayer);
        Set<String> done = new TreeSet<>();
        SmelterBlockEntity furnace = FireTests.furnace(h, POS);
        furnace.accept(16);
        furnace.items().setStackInSlot(0, new ItemStack(Items.RAW_IRON));
        BlockPos pos = new BlockPos(0, 2, 0), wheat = new BlockPos(0, 2, 1);
        MagicCandleBlockEntity candle = FireTests.candle(h, pos, Quinta.HARVEST_CANDLE.get());
        Wallet.of(near).set(near, 160);
        h.useBlock(pos, near);
        h.startSequence().thenIdle(50).thenExecute(() -> reached(h, near, done, "root"))
                .thenWaitUntil(() -> check(furnace.stored() == 0, "nothing smelted")).thenExecute(() -> {
                    reached(h, near, done, "playing_with_fire");
                    h.setBlock(wheat.below(), Blocks.FARMLAND);
                    h.setBlock(wheat, Blocks.WHEAT);
                }).thenWaitUntil(() -> check(candle.stored() < 160, "the wheat gets no help")).thenExecute(() -> {
                    reached(h, near, done, "green_light");
                    reached(h, far, new TreeSet<>(), "root");
                    players.forEach(player -> h.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED));
                }).thenSucceed();
    }

    /** Whoever already had a lot of Quint before there were goals gets what they deserve when they join. */
    @GameTest(template = EMPTY)
    public static void goalsCountWhatPlayersAlreadyHave(GameTestHelper h) {
        CompoundTag old = new CompoundTag();
        old.putLong("Balance", 1_500_000);
        ListTag learned = new ListTag();
        Values.all().keySet().stream().limit(120)
                .forEach(item -> learned.add(StringTag.valueOf(BuiltInRegistries.ITEM.getKey(item).toString())));
        old.put("Learned", learned);
        ServerPlayer rich = player(h), poor = player(h);
        Wallet.of(rich).load(old);
        for (ServerPlayer p : List.of(rich, poor)) MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(p));
        reached(h, rich, new TreeSet<>(), "quintillionaire", "general_store");
        reached(h, poor, new TreeSet<>());
        h.succeed();
    }
}
