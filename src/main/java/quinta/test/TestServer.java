package quinta.test;

import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import quinta.Events;
import quinta.Quinta;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** The rooms of the tests are close together, so here collectors only reach as far as their own room. */
@Mod.EventBusSubscriber(modid = Quinta.ID)
public final class TestServer {
    static final int NEAR = 2, FAR = 16;

    private TestServer() {}

    @SubscribeEvent
    public static void start(ServerStartedEvent event) {
        if (!(event.getServer() instanceof GameTestServer)) return;
        reach(event.getServer(), FAR, NEAR);
        // What happens by chance at night would get in the way.
        change(event.getServer(), "by_itself_percent = 25\n", "by_itself_percent = 0\n");
        change(event.getServer(), "nights_percent = 20\n", "nights_percent = 0\n");
    }

    /** How far collectors reach, from now on. */
    static void reach(MinecraftServer server, int from, int to) {
        change(server, "range = " + from + "\n", "range = " + to + "\n");
    }

    /** Changes a line of the settings, and counts at once. */
    static void change(MinecraftServer server, String from, String to) {
        Path file = server.getWorldPath(LevelResource.ROOT).resolve("serverconfig/quinta-server.toml");
        try {
            String text = Files.readString(file).replace("\r", "");
            int place = text.indexOf(from);
            if (place < 0 || text.indexOf(from, place + 1) >= 0) throw new IllegalStateException("not once in the settings: " + from + " in " + text);
            Files.writeString(file, text.replace(from, to));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        Events.serverStarts(new ServerAboutToStartEvent(server));
    }
}
