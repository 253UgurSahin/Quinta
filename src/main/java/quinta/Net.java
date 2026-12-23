package quinta;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/** Messages between server and client. */
public final class Net {
    private static final String VERSION = "5";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(Quinta.id("main"), () -> VERSION,
            VERSION::equals, VERSION::equals);

    private Net() {}

    /** Server to client: the value of every item. */
    public record ValueList(Map<Item, Long> values) {
        void write(FriendlyByteBuf buf) {
            buf.writeMap(values, Net::writeItem, FriendlyByteBuf::writeVarLong);
        }

        static ValueList read(FriendlyByteBuf buf) {
            return new ValueList(buf.readMap(Net::readItem, FriendlyByteBuf::readVarLong));
        }
    }

    /** Server to client: the new balance and newly learned items, or all of them when reset is true. */
    public record WalletUpdate(long balance, List<Item> learned, boolean reset) {
        void write(FriendlyByteBuf buf) {
            buf.writeVarLong(balance);
            buf.writeCollection(learned, Net::writeItem);
            buf.writeBoolean(reset);
        }

        static WalletUpdate read(FriendlyByteBuf buf) {
            return new WalletUpdate(buf.readVarLong(), buf.readList(Net::readItem), buf.readBoolean());
        }
    }

    /** Client to server: the player clicked an item in the exchange table. */
    public record Take(Item item, boolean wholeStack) {
        void write(FriendlyByteBuf buf) {
            writeItem(buf, item);
            buf.writeBoolean(wholeStack);
        }

        static Take read(FriendlyByteBuf buf) {
            return new Take(readItem(buf), buf.readBoolean());
        }
    }

    /** Server to client: the settings, when they change while the player is there. */
    public record SettingsFile(byte[] file) {
        void write(FriendlyByteBuf buf) {
            buf.writeByteArray(file);
        }

        static SettingsFile read(FriendlyByteBuf buf) {
            return new SettingsFile(buf.readByteArray());
        }
    }

    /** Client to server: the owner of the stall that is open asks this for each of the items in a slot. */
    public record Price(int slot, long price) {
        void write(FriendlyByteBuf buf) {
            buf.writeVarInt(slot);
            buf.writeVarLong(price);
        }

        static Price read(FriendlyByteBuf buf) {
            return new Price(buf.readVarInt(), buf.readVarLong());
        }
    }

    /** Server to client: whether the moon is red now. */
    public record RedMoon(boolean red) {
        void write(FriendlyByteBuf buf) {
            buf.writeBoolean(red);
        }

        static RedMoon read(FriendlyByteBuf buf) {
            return new RedMoon(buf.readBoolean());
        }
    }

    /** Client to server: all bets of this player at a Roulette Table, so much for each place. */
    public record Bets(Map<Integer, Long> bets) {
        void write(FriendlyByteBuf buf) {
            buf.writeMap(bets, FriendlyByteBuf::writeVarInt, FriendlyByteBuf::writeVarLong);
        }

        static Bets read(FriendlyByteBuf buf) {
            return new Bets(buf.readMap(FriendlyByteBuf::readVarInt, FriendlyByteBuf::readVarLong));
        }
    }

    /** Server to client: what a player bets and wins in the game that begins now. */
    public record Outcome(long bet, long win) {
        void write(FriendlyByteBuf buf) {
            buf.writeVarLong(bet);
            buf.writeVarLong(win);
        }

        static Outcome read(FriendlyByteBuf buf) {
            return new Outcome(buf.readVarLong(), buf.readVarLong());
        }
    }

    private static void writeItem(FriendlyByteBuf buf, Item item) {
        buf.writeVarInt(BuiltInRegistries.ITEM.getId(item));
    }

    private static Item readItem(FriendlyByteBuf buf) {
        return BuiltInRegistries.ITEM.byId(buf.readVarInt());
    }

    static void register() {
        CHANNEL.registerMessage(0, ValueList.class, ValueList::write, ValueList::read,
                handler((msg, player) -> Values.replace(msg.values)), Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(1, WalletUpdate.class, WalletUpdate::write, WalletUpdate::read,
                handler((msg, player) -> ClientWallet.update(msg)), Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(2, Take.class, Take::write, Take::read, handler((msg, player) -> {
            if (player != null && player.containerMenu instanceof ExchangeMenu menu && menu.stillValid(player)) {
                menu.take(player, msg.item, msg.wholeStack);
            }
        }), Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(3, SettingsFile.class, SettingsFile::write, SettingsFile::read, handler((msg, player) -> {
            // Whoever plays in their own world has the file already.
            if (ServerLifecycleHooks.getCurrentServer() == null) Settings.replace(msg.file);
        }), Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(4, Price.class, Price::write, Price::read, handler((msg, player) -> {
            if (player != null && player.containerMenu instanceof StallMenu menu && menu.stillValid(player)) {
                menu.setPrice(msg.slot, msg.price);
            }
        }), Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(5, RedMoon.class, RedMoon::write, RedMoon::read,
                handler((msg, player) -> Skies.redHere = msg.red), Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(6, Bets.class, Bets::write, Bets::read, handler((msg, player) -> {
            if (player != null && player.containerMenu instanceof RouletteMenu menu && menu.stillValid(player)) menu.bet(player, msg.bets);
        }), Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(7, Outcome.class, Outcome::write, Outcome::read,
                handler((msg, player) -> GameMenu.arrived(msg)), Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    private static <T> BiConsumer<T, Supplier<NetworkEvent.Context>> handler(BiConsumer<T, ServerPlayer> action) {
        return (msg, context) -> {
            context.get().enqueueWork(() -> action.accept(msg, context.get().getSender()));
            context.get().setPacketHandled(true);
        };
    }

    public static void toPlayer(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    public static void toServer(Object message) {
        CHANNEL.sendToServer(message);
    }
}
