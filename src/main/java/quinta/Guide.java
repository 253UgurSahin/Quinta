package quinta;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * What is in the Book of Quint. How that looks is up to GuideScreen. The words are in the language file: the title of
 * a page under guide.quinta.(name of the page), a text under guide.quinta.(name of the text).
 */
public final class Guide {
    /** Something on a page. The parts of a page are put below each other. */
    public interface Part {}

    /** A paragraph. Anything in it that may differ from world to world is worked out when it is read. */
    public record Text(String name, List<Supplier<String>> numbers) implements Part {}

    /** A paragraph about the recipe that the reader picked on this page. There is one for each of them. */
    public record Picked(List<Text> texts) implements Part {}

    /** A paragraph that opens with a word in red, found under the same name with .lead behind it. */
    public record Rule(String name) implements Part {}

    /** A line with an item in front of it that leads to the page about that item. */
    public record Step(Supplier<? extends ItemLike> item, String name) implements Part {}

    /** A few items next to each other, which lead to their own pages. */
    public record Row(List<Supplier<? extends ItemLike>> items) implements Part {}

    /** Something that no recipe makes, shown large. This page is the one about it. */
    public record Picture(Supplier<? extends ItemLike> item) implements Part {}

    /** How to make something. If there are more recipes, the reader picks one from a row of items. */
    public record Recipes(List<String> names) implements Part {}

    /** Blocks to put together, shown in 3D with a list of what it takes. */
    public record Setup(List<Placed> blocks) implements Part {
        public long quintPerSecond() {
            return blocks.stream().map(placed -> placed.state.get().getBlock())
                    .mapToLong(block -> block instanceof CollectorBlock collector ? collector.maxRate() : 0).sum();
        }
    }

    /** A block in a setup: x is to the right, y up, and z towards the reader. */
    public record Placed(int x, int y, int z, Supplier<BlockState> state) {}

    /** Parts that are in the book only once. */
    public enum Special implements Part { EMBLEM, GOALS, CONTENTS, VALUES, RITUALS, OFFERINGS, LIGHT, POCKET, CHEST, SHIFTING }

    public record Page(String name, List<Part> parts) {}

    /** Starts on a left page, so it has an even number of pages. It is called after the first. */
    public record Chapter(Supplier<? extends ItemLike> icon, List<Page> pages) {}

    /** A page, with one of the recipes on it. */
    public record Place(int page, int recipe) {
        /** Which two pages that is, when the book lies open there. */
        public int spread() {
            return page / 2;
        }
    }

    private static final Supplier<BlockState> CONDENSER = () -> Quinta.CONDENSER.get().defaultBlockState()
            .setValue(CondenserBlock.FACING, Direction.SOUTH).setValue(CondenserBlock.LIT, true);
    private static final Supplier<BlockState> CHEST = () -> Blocks.CHEST.defaultBlockState()
            .setValue(ChestBlock.FACING, Direction.SOUTH);

    public static final Setup SMALL_SETUP = new Setup(List.of(placed(-1, 0, 0, Quinta.COLLECTOR),
            new Placed(0, 0, 0, CONDENSER), new Placed(1, 0, 0, CHEST)));
    public static final Setup BIG_SETUP = new Setup(List.of(placed(-1, 1, 0, Quinta.COLLECTOR_5),
            placed(1, 1, 0, Quinta.COLLECTOR_5), placed(0, 1, -1, Quinta.COLLECTOR_5), placed(0, 2, 0, Quinta.COLLECTOR_5),
            new Placed(0, 1, 0, CONDENSER), new Placed(0, 0, 0, CHEST)));

    public static final List<Chapter> CHAPTERS = List.of(
            new Chapter(Quinta.BOOK, List.of(
                    page("book", Special.EMBLEM, Special.GOALS),
                    page("contents", Special.CONTENTS))),
            new Chapter(Quinta.CORE, List.of(
                    page("quint", text("quint.value"), text("quint.use"), Special.VALUES),
                    page("first_steps", new Step(Quinta.INGOT, "first_steps.quintium"),
                            new Step(Quinta.TABLE, "first_steps.table"),
                            new Step(Quinta.DAGGER, "first_steps.souls"),
                            new Step(Quinta.DARK_CORE, "first_steps.dark_core"),
                            new Step(Quinta.COLLECTOR, "first_steps.collector")),
                    page("quintium", recipes("quintium_ingot", "quintium_block"), text("quintium.text")),
                    page("quint_core", recipes("quint_core"), text("quint_core.text"),
                            new Row(List.of(Quinta.TABLE, Quinta.DARK_CORE, Quinta.POUCHES.get(Pouch.COPPER), Quinta.COFFERS.get(Coffer.COPPER),
                                    Quinta.STONE, Quinta.CHARM, Quinta.ROULETTE))))),
            new Chapter(Quinta.TABLE, List.of(
                    page("exchange_table", recipes("exchange_table", "portable_exchange_table"),
                            new Picked(List.of(text("exchange_table.text"), text("portable_exchange_table.text")))),
                    page("trade", new Rule("trade.sell"), new Rule("trade.buy"), new Rule("trade.filter"),
                            new Rule("trade.forget")),
                    page("quint_coins", new Recipes(Quinta.COINS.stream().map(coin -> coin.getId().getPath()).toList()),
                            new Picked(Quinta.COINS.stream().map(coin -> text("quint_coins.text", () -> valueOf(coin))).toList())),
                    page("paying", new Rule("paying.take"), new Rule("paying.give"), new Rule("paying.add")),
                    page("market_stall", recipes("market_stall"), text("market_stall.text"), text("market_stall.shown")),
                    page("keeping_shop", new Rule("keeping_shop.sell"), new Rule("keeping_shop.price"),
                            new Rule("keeping_shop.earn"), new Rule("keeping_shop.safe")))),
            new Chapter(Quinta.CIRCLE, List.of(
                    page("black_magic", recipes("ritual_dagger"), text("black_magic.text")),
                    page("souls", new Picture(Quinta.SOUL), new Rule("souls.take"), new Rule("souls.more")),
                    page("magic_circle", recipes("magic_circle"), text("magic_circle.text"), text("magic_circle.water")),
                    page("doing", new Rule("doing.candles"), new Rule("doing.offerings"), new Rule("doing.stay"), new Rule("doing.fail")),
                    page("rituals", Special.RITUALS),
                    page("what_it_takes", Special.OFFERINGS),
                    page("dark_core", new Picture(Quinta.DARK_CORE), text("dark_core.text"),
                            new Row(List.of(Quinta.COLLECTOR, Quinta.CONDENSER, Quinta.SMELTER, Quinta.WARD_CANDLE, Quinta.HARVEST_CANDLE,
                                    Quinta.SOUL_COLLECTOR))),
                    page("servant", new Rule("servant.fight"), new Rule("servant.sit"), new Rule("servant.arm"), new Rule("servant.heal")))),
            new Chapter(Quinta.SCYTHE, List.of(
                    page("the_dead", new Rule("the_dead.where"), new Rule("the_dead.map"), new Rule("the_dead.coffin"), new Rule("the_dead.again")),
                    page("soul_reapers", new Rule("soul_reapers.book"), new Rule("soul_reapers.levels"), new Rule("soul_reapers.bows")),
                    page("gravekeeper", new Picture(Quinta.SCYTHE), new Rule("gravekeeper.fight"), new Rule("gravekeeper.scythe")),
                    page("countess", new Picture(Quinta.CHALICE), new Rule("countess.fight"), new Rule("countess.chalice")),
                    page("blood_moon", new Rule("blood_moon.when"), new Rule("blood_moon.monsters"), new Rule("blood_moon.midnight"),
                            new Rule("blood_moon.morning")),
                    page("night_trader", new Rule("night_trader.when"), new Rule("night_trader.sells"), new Rule("night_trader.manners")))),
            new Chapter(Quinta.COLLECTOR, List.of(
                    page("light_collectors", new Recipes(Quinta.COLLECTORS.stream().map(level -> level.getId().getPath()).toList()),
                            text("light_collectors.text")),
                    page("light", Special.LIGHT, text("light.lantern"), text("light.full")),
                    page("taking", new Rule("taking.look"), new Rule("taking.take"), new Rule("taking.others")),
                    page("together", text("together.takes", () -> number(Settings.collectorRange())),
                            new Row(List.of(Quinta.CONDENSER, Quinta.SMELTER, Quinta.WARD_CANDLE, Quinta.HARVEST_CANDLE, Quinta.VESSEL, Quinta.SOUL_COLLECTOR)),
                            text("together.pays"),
                            new Row(List.of(Quinta.TABLE, Quinta.CIRCLE, Quinta.ROULETTE, Quinta.SKELETON))),
                    page("lenses", recipes("sun_lens", "moon_lens", "far_lens"),
                            new Picked(List.of(text("sun_lens.text"), text("moon_lens.text"), text("far_lens.text"))), text("lenses.use")),
                    page("keeping", recipes("quint_vessel", "soul_collector"), new Picked(List.of(
                            text("quint_vessel.text", () -> Values.format(Settings.vesselRoom())),
                            text("soul_collector.text", () -> number(SoulCollectorBlockEntity.RANGE), () -> Values.format(Settings.soulPrice()))))))),
            new Chapter(Quinta.CONDENSER, List.of(
                    page("condenser", recipes("condenser"), text("condenser.text"), text("condenser.hoppers")),
                    page("condensing", new Rule("condensing.choose"), new Rule("condensing.feed"), new Rule("condensing.chest")),
                    page("small_setup", SMALL_SETUP, text("small_setup.text")),
                    page("big_setup", BIG_SETUP, text("big_setup.text", () -> secondsFor(Items.DIAMOND, BIG_SETUP))))),
            new Chapter(Quinta.SMELTER, List.of(
                    page("alchemists_furnace", recipes("alchemists_furnace"), text("alchemists_furnace.text"),
                            text("alchemists_furnace.speed", () -> Values.format(SmelterBlockEntity.price(1)), Guide::smeltingTime)),
                    page("feeding", new Rule("feeding.tube"), new Rule("feeding.collector"), new Rule("feeding.chest"),
                            new Rule("feeding.hopper")),
                    page("magic_candles", recipes("ward_candle", "harvest_candle"), new Picked(List.of(
                            text("ward_candle.text", () -> number(Settings.wardRange()), () -> Values.format(Settings.wardPerMinute() * 60L)),
                            text("harvest_candle.text", () -> number(Settings.harvestRange()), () -> Values.format(Settings.harvestPrice()))))),
                    page("burning", new Rule("burning.light"), new Rule("burning.out"), new Rule("burning.feed"),
                            new Rule("burning.spawners")))),
            new Chapter(Quinta.POUCHES.get(Pouch.COPPER), List.of(
                    page("pouches", new Recipes(Arrays.stream(Pouch.values()).map(pouch -> pouch.id() + "_pouch").toList()),
                            text("pouches.text")),
                    page("pocket", Special.POCKET, text("pocket.shared"), text("pocket.safe"), text("pocket.nested")),
                    page("chests", new Recipes(Arrays.stream(Coffer.values()).map(chest -> chest.id() + "_chest").toList()),
                            text("chests.text"), text("chests.sort")),
                    page("lock", Special.CHEST, new Rule("lock.turn"), new Rule("lock.hoppers")))),
            new Chapter(Quinta.STONE, List.of(
                    page("shifting_stone", recipes("shifting_stone"), text("shifting_stone.text"),
                            text("shifting_stone.price")),
                    page("shifting", Special.SHIFTING, text("shifting.use"), text("shifting.size")),
                    page("mending_charm", recipes("mending_charm"), text("mending_charm.text"), text("mending_charm.price")),
                    page("mending", new Rule("mending.cost"), new Rule("mending.hands"), new Rule("mending.sleep")))),
            new Chapter(Quinta.ROULETTE, List.of(
                    page("games", recipes("roulette_table", "one_armed_skeleton"),
                            new Picked(List.of(text("roulette_table.text"), text("one_armed_skeleton.text")))),
                    page("playing", new Rule("playing.roulette"), new Rule("playing.skeleton"), new Rule("playing.luck")))),
            new Chapter(Quinta.SKULL_CANDLE, List.of(
                    page("decoration", recipes("gilded_planks", "gilded_stairs", "gilded_slab", "parchment_block", "red_damask"),
                            text("decoration.text")),
                    page("candles", recipes("dripping_candles", "skull_candle", "candelabra", "smoking_bottle"),
                            text("candles.text")))));

    /** The first of the goals, which has the others behind it. */
    public static final ResourceLocation GOALS = Quinta.id("goals/root");

    public static final List<Page> PAGES = CHAPTERS.stream().flatMap(chapter -> chapter.pages.stream()).toList();

    private Guide() {}

    /** The place in the book where this item is explained, or null. */
    public static Place find(Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        if (!id.getNamespace().equals(Quinta.ID)) return null;
        for (int page = 0; page < PAGES.size(); page++) {
            for (Part part : PAGES.get(page).parts) {
                int recipe = part instanceof Recipes recipes ? recipes.names.indexOf(id.getPath())
                        : part instanceof Picture picture && picture.item.get().asItem() == item ? 0 : -1;
                if (recipe >= 0) return new Place(page, recipe);
            }
        }
        return null;
    }

    /** The two pages where this chapter begins. */
    public static int start(Chapter chapter) {
        return PAGES.indexOf(chapter.pages.get(0)) / 2;
    }

    private static String secondsFor(Item item, Setup setup) {
        return String.format(Locale.ROOT, "%.1f", (double) Values.of(item) / setup.quintPerSecond());
    }

    private static String valueOf(Supplier<? extends ItemLike> item) {
        return Values.format(Values.of(item.get().asItem()));
    }

    /** In seconds, for something that takes ten in an ordinary furnace. */
    private static String smeltingTime() {
        return new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(10 / Settings.furnaceSpeed());
    }

    private static String number(int number) {
        return String.valueOf(number);
    }

    private static Page page(String name, Part... parts) {
        return new Page(name, List.of(parts));
    }

    @SafeVarargs
    private static Text text(String name, Supplier<String>... numbers) {
        return new Text(name, List.of(numbers));
    }

    private static Recipes recipes(String... names) {
        return new Recipes(List.of(names));
    }

    private static Placed placed(int x, int y, int z, Supplier<Block> block) {
        return new Placed(x, y, z, () -> block.get().defaultBlockState());
    }
}
