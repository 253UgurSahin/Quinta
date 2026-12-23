package quinta.test;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import quinta.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BooleanSupplier;

import static quinta.test.QuintaTests.*;

/** The file in which the owner of a world changes prices and speeds. In a batch of its own: it counts for the whole server. */
@GameTestHolder(Quinta.ID)
@PrefixGameTestTemplate(false)
public class SettingsTests {
    private static void write(Path file, String text) {
        try {
            Files.writeString(file, text);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static String change(String text, String from, String to) {
        check(text.contains(from), "no \"" + from + "\" in the settings: " + text);
        return text.replace(from, to);
    }

    /** The server looks at the file once a second. A test server is in such a hurry that this takes thousands of ticks. */
    private static void sleep(int milliseconds) {
        try {
            Thread.sleep(milliseconds);
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    private static void waitFor(BooleanSupplier change, String what) {
        if (change.getAsBoolean()) return;
        sleep(50);
        check(false, "not yet: " + what);
    }

    @GameTest(template = EMPTY, batch = "settings", timeoutTicks = 2000)
    public static void settingsCountWithoutARestart(GameTestHelper h) throws IOException {
        Path file = h.getLevel().getServer().getWorldPath(LevelResource.ROOT).resolve("serverconfig/quinta-server.toml");
        String before = Files.readString(file), text = before;
        text = change(text, "items = []", "items = [\"minecraft:diamond=10,000\", \"#minecraft:logs = 500\", \"minecraft:birch_log=7\", "
                + "\"minecraft:cobblestone=0\", \"nonsense\", \"minecraft:nothing_like_it=5\", \"#minecraft:no_such_tag=5\", \"minecraft:apple=-3\"]");
        text = change(text, "quint_per_second = [8, 40, 200, 500, 1000]", "quint_per_second = [15, 40, 200, 500, 2000]");
        text = change(text, "range = 24", "range = 10");
        String changed = text;
        long apple = Values.of(Items.APPLE);
        CollectorBlock first = (CollectorBlock) Quinta.COLLECTOR.get(), last = (CollectorBlock) Quinta.COLLECTOR_5.get();
        long[] start = new long[1];
        h.startSequence().thenExecute(() -> {
            // Somebody saves with a program that empties the file first, and takes its time to fill it again.
            write(file, "");
            start[0] = System.nanoTime();
        }).thenWaitUntil(() -> waitFor(() -> System.nanoTime() - start[0] > 500_000_000, "half a second")).thenExecute(() -> {
            same(9216, Values.of(Items.DIAMOND), "diamond while somebody is saving");
            check(read(file).isEmpty(), "something else is in the file already: " + read(file));
            write(file, changed);
        }).thenWaitUntil(() -> waitFor(() -> Values.of(Items.DIAMOND) == 10_000, "diamond")).thenExecute(() -> {
            same(500, Values.of(Items.OAK_LOG), "oak log, by its tag");
            same(7, Values.of(Items.BIRCH_LOG), "birch log, which has a price of its own");
            same(0, Values.of(Items.COBBLESTONE), "cobblestone");
            same(apple, Values.of(Items.APPLE), "apple, with a price below zero");
            same(10_000 * 9, Values.of(Items.DIAMOND_BLOCK), "what is made of diamonds");
            same(15, first.maxRate(), "first collector");
            same(2000 * 1250, last.capacity(), "room in the last collector");
            same(10, Settings.wardRange(), "range of the Ward Candle");
            // Something that makes no sense gets the default back, in the file as well. A number that is too low becomes the lowest.
            write(file, change(change(changed, "range = 10", "range = \"far\""), "quint_per_minute = 60", "quint_per_minute = -5"));
        }).thenWaitUntil(() -> waitFor(() -> Settings.wardRange() == 24, "range that makes no sense")).thenExecute(() -> {
            same(10_000, Values.of(Items.DIAMOND), "diamond after a mistake elsewhere");
            String repaired = read(file);
            check(repaired.contains("range = 24") && repaired.contains("quint_per_minute = 0"), "not repaired: " + repaired);
            // With a typing error in it nothing can be read, so everything stays as it was.
            write(file, change(changed, "quint_per_second = [15, 40", "quint_per_second = [99, 40") + "\n[oops");
            sleep(1500);
        }).thenIdle(60).thenExecute(() -> {
            same(10_000, Values.of(Items.DIAMOND), "diamond after a typing error");
            same(15, first.maxRate(), "first collector after a typing error");
            // The same when somebody throws the file away.
            try {
                Files.delete(file);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
            sleep(1500);
        }).thenIdle(60).thenExecute(() -> {
            same(10_000, Values.of(Items.DIAMOND), "diamond without a file");
            same(15, first.maxRate(), "first collector without a file");
            write(file, before);
        }).thenWaitUntil(() -> waitFor(() -> Values.of(Items.DIAMOND) == 9216, "diamond in the end")).thenExecute(() -> {
            same(1, Values.of(Items.COBBLESTONE), "cobblestone in the end");
            same(8, first.maxRate(), "first collector in the end");
        }).thenSucceed();
    }
}
