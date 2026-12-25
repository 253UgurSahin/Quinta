package quinta;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.core.file.FileWatcher;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.toml.TomlFormat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.fml.config.ModConfig;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * What the owner of a world can change, in the file serverconfig/quinta-server.toml of that world. Forge shows this
 * file to every player who joins. Events tells them when it changes while they are playing.
 */
public final class Settings {
    private static final int MOST = 1_000_000_000;

    private static final ForgeConfigSpec.ConfigValue<List<? extends Number>> COLLECTORS;
    private static final ForgeConfigSpec.IntValue COLLECTOR_RANGE;
    private static final ForgeConfigSpec.IntValue WARD_RANGE, WARD_PER_MINUTE;
    private static final ForgeConfigSpec.IntValue HARVEST_RANGE, HARVEST_SECONDS, HARVEST_PERCENT;
    private static final ForgeConfigSpec.DoubleValue FURNACE_SECONDS;
    private static final ForgeConfigSpec.IntValue FURNACE_PERCENT;
    private static final ForgeConfigSpec.IntValue MENDING_POINTS, MENDING_PERCENT;
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> PRICES, RITUALS_OFF;
    private static final ForgeConfigSpec.BooleanValue GAMES_ON;
    private static final ForgeConfigSpec.IntValue HIGHEST_BET;
    private static final ForgeConfigSpec.IntValue VESSEL_ROOM, SOUL_PRICE;
    private static final ForgeConfigSpec.IntValue MOON_PERCENT, MOON_STRENGTH, MOON_BOUNTY, TRADER_PERCENT;
    static final ForgeConfigSpec SPEC;

    static {
        var file = new ForgeConfigSpec.Builder();

        file.comment("These are the settings of Quinta for this world. Change something and save the file. It counts after a few seconds.",
                "To get a default back, delete the line.").push("prices");
        PRICES = file.comment("Your own prices, in Quint. They go before the prices of Quinta itself.",
                        "Example: items = [\"minecraft:diamond=10000\", \"minecraft:dirt=0\"]",
                        "With 0 an item has no price, so nobody can buy or sell it. What is made from it changes along.")
                .defineListAllowEmpty("items", List.of(), line -> line instanceof String);
        file.pop();

        file.push("light_collectors");
        COLLECTORS = file.comment("Quint per second in full daylight, for Light Collector I, II, III, IV and V.")
                .define("quint_per_second", List.of(8, 40, 200, 500, 1000), value -> value instanceof List<?> list
                        && list.size() == 5 && list.stream().allMatch(rate -> rate instanceof Number number
                        && number.longValue() >= 0 && number.longValue() <= MOST));
        COLLECTOR_RANGE = file.comment("They work together with everything that uses Quint within this many blocks.",
                "With 1 that is only what stands next to them.").defineInRange("range", 16, 1, 64);
        file.pop();

        file.push("quint_vessel");
        VESSEL_ROOM = file.comment("How much Quint fits in a Quint Vessel.").defineInRange("room", 1_000_000, 1000, MOST);
        file.pop();

        file.push("soul_collector");
        SOUL_PRICE = file.comment("What it costs to catch one Soul, in Quint.").defineInRange("quint_per_soul", 250, 0, MOST);
        file.pop();

        file.push("ward_candle");
        WARD_RANGE = file.comment("No monsters appear within this many blocks.").defineInRange("range", 24, 0, 128);
        WARD_PER_MINUTE = file.comment("Quint it burns per minute.").defineInRange("quint_per_minute", 60, 0, MOST);
        file.pop();

        file.push("harvest_candle");
        HARVEST_RANGE = file.comment("It helps crops within this many blocks. With 4 that is a field of 9 by 9.")
                .defineInRange("range", 4, 0, 16);
        HARVEST_SECONDS = file.comment("It helps one crop every so many seconds.").defineInRange("seconds", 5, 1, 3600);
        HARVEST_PERCENT = file.comment("What that costs. 100 is the price of Bone Meal, 50 is half of that and 0 is free.")
                .defineInRange("price_percent", 100, 0, 100_000);
        file.pop();

        file.push("alchemists_furnace");
        FURNACE_SECONDS = file.comment("Seconds it takes to smelt an item. An ordinary furnace takes 10.")
                .defineInRange("seconds", 5.0, 0.05, 3600.0);
        FURNACE_PERCENT = file.comment("What that costs. 100 is the price of the Coal an ordinary furnace would burn, and 0 is free.")
                .defineInRange("price_percent", 100, 0, 100_000);
        file.pop();

        file.push("mending_charm");
        MENDING_POINTS = file.comment("Points of damage it repairs per second.").defineInRange("points_per_second", 1, 1, 10_000);
        MENDING_PERCENT = file.comment("What that costs. 100 is what the damage takes off the price of the item.",
                        "Below 100, players can earn Quint by repairing and selling.")
                .defineInRange("price_percent", 100, 0, 100_000);
        file.pop();

        file.push("black_magic");
        RITUALS_OFF = file.comment("Rituals that nobody can do in this world. These are all of them: "
                        + Arrays.stream(Ritual.values()).map(Ritual::id).collect(Collectors.joining(", ")) + ".",
                "Example: rituals_off = [\"blood_moon\", \"storm\"]").defineListAllowEmpty("rituals_off", List.of(), name -> name instanceof String);
        file.pop();

        file.push("blood_moon");
        MOON_PERCENT = file.comment("How often a full moon turns red by itself, in percent. A full moon comes once in eight nights. With 0 it takes a ritual.")
                .defineInRange("by_itself_percent", 25, 0, 100);
        MOON_STRENGTH = file.comment("How much more health and damage monsters have that appear under it, in percent.")
                .defineInRange("stronger_percent", 30, 0, 1000);
        MOON_BOUNTY = file.comment("Quint for every monster you killed, when you live until sunrise. It counts up to a hundred of them.")
                .defineInRange("quint_per_monster", 100, 0, 1_000_000);
        file.pop();

        file.push("night_trader");
        TRADER_PERCENT = file.comment("How often the Night Trader visits a player, in percent of all nights.").defineInRange("nights_percent", 20, 0, 100);
        file.pop();

        file.push("games_of_chance");
        GAMES_ON = file.comment("Whether the Roulette Table and the One-Armed Skeleton work. They only play for Quint.").define("on", true);
        HIGHEST_BET = file.comment("The most Quint somebody can bet at once.").defineInRange("highest_bet", 100_000, 100, MOST);
        file.pop();

        SPEC = file.build();
    }

    private Settings() {}

    @SuppressWarnings("unchecked")
    private static <T> T get(ForgeConfigSpec.ConfigValue<T> setting) {
        Map<ForgeConfigSpec.ConfigValue<?>, Object> ours = inUse;
        if (ours != null) return (T) ours.get(setting);
        // On a server of somebody else. There is no file yet while a player is still looking for a world.
        return SPEC.isLoaded() ? setting.get() : setting.getDefault();
    }

    /** What is in the file, with defaults for what is missing or makes no sense. */
    private static Map<ForgeConfigSpec.ConfigValue<?>, Object> parse(byte[] file) {
        CommentedConfig settings = TomlFormat.instance().createParser().parse(new ByteArrayInputStream(file));
        SPEC.correct(settings);
        Map<ForgeConfigSpec.ConfigValue<?>, Object> values = new HashMap<>();
        for (var setting : List.of(PRICES, COLLECTORS, RITUALS_OFF, GAMES_ON)) values.put(setting, settings.get(setting.getPath()));
        for (var setting : List.of(COLLECTOR_RANGE, WARD_RANGE, WARD_PER_MINUTE, HARVEST_RANGE, HARVEST_SECONDS, HARVEST_PERCENT, FURNACE_PERCENT,
                MENDING_POINTS, MENDING_PERCENT, HIGHEST_BET, VESSEL_ROOM, SOUL_PRICE, MOON_PERCENT, MOON_STRENGTH, MOON_BOUNTY, TRADER_PERCENT)) {
            values.put(setting, settings.<Number>get(setting.getPath()).intValue());
        }
        values.put(FURNACE_SECONDS, settings.<Number>get(FURNACE_SECONDS.getPath()).doubleValue());
        return values;
    }

    /** Prices as "item=amount". */
    static List<? extends String> prices() {
        return get(PRICES);
    }

    /** Quint per second in full light, for a collector of level 0 to 4. */
    static long collectorRate(int level) {
        return get(COLLECTORS).get(level).longValue();
    }

    /** How far collectors and blocks that use Quint can be apart. */
    public static int collectorRange() {
        return get(COLLECTOR_RANGE);
    }

    static long vesselRoom() {
        return get(VESSEL_ROOM);
    }

    static long soulPrice() {
        return get(SOUL_PRICE);
    }

    /** How often a full moon turns red by itself. */
    static int redMoonPercent() {
        return get(MOON_PERCENT);
    }

    static int redMoonStrength() {
        return get(MOON_STRENGTH);
    }

    static int redMoonBounty() {
        return get(MOON_BOUNTY);
    }

    static int traderPercent() {
        return get(TRADER_PERCENT);
    }

    public static int wardRange() {
        return get(WARD_RANGE);
    }

    static int wardPerMinute() {
        return get(WARD_PER_MINUTE);
    }

    public static int harvestRange() {
        return get(HARVEST_RANGE);
    }

    static int harvestSeconds() {
        return get(HARVEST_SECONDS);
    }

    /** What the Harvest Candle burns to help one crop. */
    static long harvestPrice() {
        return percent(Values.of(Items.BONE_MEAL), get(HARVEST_PERCENT), 1);
    }

    /** How much faster than an ordinary furnace. */
    static double furnaceSpeed() {
        return 10 / get(FURNACE_SECONDS);
    }

    /** What the furnace burns for something that takes this many ticks in an ordinary furnace. */
    static long furnacePrice(int ticks) {
        // A piece of coal burns for 1600 ticks, which is enough for eight items.
        return percent(Values.saturatedMultiply(Values.of(Items.COAL), ticks), get(FURNACE_PERCENT), 1600);
    }

    static int mendingPoints() {
        return get(MENDING_POINTS);
    }

    /** What the charm takes for one point of damage. */
    static long mendingPrice(Item item, int maxDamage) {
        return percent(Values.of(item), get(MENDING_PERCENT), maxDamage);
    }

    static boolean isOff(Ritual ritual) {
        return get(RITUALS_OFF).stream().anyMatch(ritual.id()::equalsIgnoreCase);
    }

    public static boolean gamesAreOn() {
        return get(GAMES_ON);
    }

    public static long highestBet() {
        return get(HIGHEST_BET);
    }

    /** Rounded up, so that nobody gains by paying in small parts. Only 0 percent makes it free. */
    private static long percent(long value, int percent, int parts) {
        long whole = Values.saturatedMultiply(value, percent);
        long share = 100L * parts;
        return percent == 0 ? 0 : Math.max(1, whole / share + (whole % share > 0 ? 1 : 0));
    }

    // ---- when the file changes ----

    /** The settings of the world that is open on this computer, or null. Nobody else changes these, unlike what Forge has. */
    private static volatile Map<ForgeConfigSpec.ConfigValue<?>, Object> inUse;
    /** The file with those settings, the file at the last look, and since when it was like that. */
    private static byte[] used, seen;
    private static long since;

    private static ModConfig config() {
        return ConfigTracker.INSTANCE.fileMap().get(Quinta.ID + "-server.toml");
    }

    /** The file as it is now, or null when it is not there. */
    private static byte[] read() {
        try {
            return Files.readAllBytes(config().getFullPath());
        } catch (IOException e) {
            return null;
        }
    }

    /** Forge has read the file already, and repaired it where that was needed. */
    static void worldOpens() {
        used = seen = read();
        inUse = used == null ? null : parse(used);
        try {
            // Forge looks for changes too, but it reads a file that somebody is still saving, and then puts all the defaults
            // in. It also misses a file that is saved in two steps. So from now on only haveChanged() looks.
            FileWatcher.defaultInstance().setWatch(config().getFullPath(), () -> {});
        } catch (IOException e) {
            Quinta.LOG.warn("Quinta: Forge keeps an eye on the settings too", e);
        }
    }

    static void worldCloses() {
        inUse = null;
    }

    /** Whether the owner saved other settings. If so, they are in use from now on. */
    static boolean haveChanged() {
        byte[] now = read();
        if (!Arrays.equals(now, seen)) {
            seen = now;
            since = System.nanoTime();
        }
        // Wait a second, because somebody may still be writing.
        if (now == null || Arrays.equals(now, used) || System.nanoTime() - since < 1_000_000_000) return false;
        used = now;
        try {
            inUse = parse(now);
        } catch (ParsingException e) {
            Quinta.LOG.warn("Quinta: there is a mistake in the settings, so nothing changed. {}", e.getMessage());
            return false;
        }
        // Forge has to know as well, or it would put the old settings back when the server stops. It also puts a default
        // in the file where something makes no sense.
        var data = (CommentedFileConfig) config().getConfigData();
        data.load();
        SPEC.acceptConfig(data);
        used = seen = read();
        return true;
    }

    /** What to tell the players about. */
    static byte[] file() {
        return used;
    }

    /** The settings of the server this player is on. */
    static void replace(byte[] file) {
        config().acceptSyncedConfig(file);
    }
}
