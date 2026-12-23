package quinta;

import com.mojang.brigadier.arguments.LongArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.MissingMappingsEvent;

@Mod.EventBusSubscriber(modid = Quinta.ID)
public final class Events {
    private Events() {}

    @SubscribeEvent
    public static void addLoader(AddReloadListenerEvent event) {
        event.addListener(new Values.Loader());
    }

    @SubscribeEvent
    public static void serverStarts(ServerAboutToStartEvent event) {
        Settings.worldOpens();
        recalculate(event.getServer());
    }

    @SubscribeEvent
    public static void serverStopped(ServerStoppedEvent event) {
        Settings.worldCloses();
    }

    /** The owner of the world saved other settings: they count for who is playing already, too. */
    @SubscribeEvent
    public static void checkSettings(TickEvent.ServerTickEvent event) {
        MinecraftServer server = event.getServer();
        if (event.phase != TickEvent.Phase.END || server.getTickCount() % 20 != 0 || !Settings.haveChanged()) return;
        recalculate(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Net.toPlayer(player, new Net.SettingsFile(Settings.file()));
            Net.toPlayer(player, new Net.ValueList(Values.all()));
        }
        Quinta.LOG.info("Quinta: the new settings are in use");
    }

    /** Fires when a player joins, and for everyone at once after /reload. */
    @SubscribeEvent
    public static void sendValues(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            recalculate(event.getPlayerList().getServer());
            event.getPlayerList().getPlayers().forEach(player -> Net.toPlayer(player, new Net.ValueList(Values.all())));
        } else {
            Net.toPlayer(event.getPlayer(), new Net.ValueList(Values.all()));
        }
    }

    /** Monsters that appear by themselves in the dark stay away from a burning Ward Candle. */
    @SubscribeEvent
    public static void monsterAppears(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType() == MobSpawnType.NATURAL && isKeptAway(event)) event.setResult(Event.Result.DENY);
    }

    /** Phantoms and patrols do not ask first. Monsters from spawners, raids and spells are not kept away. */
    @SubscribeEvent
    public static void monsterAppeared(MobSpawnEvent.FinalizeSpawn event) {
        boolean byItself = event.getSpawnType() == MobSpawnType.NATURAL || event.getSpawnType() == MobSpawnType.PATROL;
        if (byItself && isKeptAway(event)) event.setSpawnCancelled(true);
    }

    private static boolean isKeptAway(MobSpawnEvent event) {
        return event.getEntity().getType().getCategory() == MobCategory.MONSTER && event.getLevel() instanceof ServerLevel level
                && WardCandleBlockEntity.guards(level, BlockPos.containing(event.getX(), event.getY(), event.getZ()));
    }

    /** Sneaking with something in either hand would go past the block, so nobody could put out a candle or empty a collector. */
    @SubscribeEvent
    public static void sneakToBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getEntity().isSecondaryUseActive() || event.getEntity().getMainHandItem().getItem() instanceof BlockItem) return;
        Block block = event.getLevel().getBlockState(event.getPos()).getBlock();
        if (block instanceof MagicCandleBlock || block instanceof CollectorBlock) event.setUseBlock(Event.Result.ALLOW);
    }

    /** Only the owner can take down a Market Stall or a locked chest, whatever tool or trick somebody uses. */
    @SubscribeEvent
    public static void breakProperty(BlockEvent.BreakEvent event) {
        BlockState state = event.getState();
        if (state.getBlock() instanceof StallBlock && !StallBlock.mayBreak(state, event.getLevel(), event.getPos(), event.getPlayer())
                || state.getBlock() instanceof CofferBlock && !CofferBlock.mayBreak(state, event.getLevel(), event.getPos(), event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    private static void recalculate(MinecraftServer server) {
        Values.recalculate(server.getRecipeManager(), server.registryAccess());
    }

    @SubscribeEvent
    public static void addWallet(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof Player) event.addCapability(Quinta.id("wallet"), new Wallet.Provider());
    }

    /** Dying or leaving the End makes a new player object: carry the wallet over. */
    @SubscribeEvent
    public static void keepWallet(PlayerEvent.Clone event) {
        Player old = event.getOriginal();
        old.reviveCaps();
        Wallet.of(event.getEntity()).load(Wallet.of(old).save());
        old.invalidateCaps();
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        Wallet wallet = Wallet.of(event.getEntity());
        wallet.sendAll(event.getEntity());
        wallet.checkGoals(event.getEntity());
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        Wallet.of(event.getEntity()).sendAll(event.getEntity());
    }

    /** Things from older versions. Version 0.2 had an ore of its own; what is left of it becomes iron ore. */
    @SubscribeEvent
    public static void renamed(MissingMappingsEvent event) {
        for (var mapping : event.getMappings(ForgeRegistries.Keys.BLOCKS, Quinta.ID)) {
            switch (mapping.getKey().getPath()) {
                case "quintium_ore" -> mapping.remap(Blocks.IRON_ORE);
                case "deepslate_quintium_ore" -> mapping.remap(Blocks.DEEPSLATE_IRON_ORE);
                default -> {}
            }
        }
        for (var mapping : event.getMappings(ForgeRegistries.Keys.ITEMS, Quinta.ID)) {
            switch (mapping.getKey().getPath()) {
                case "quint_crystal" -> mapping.remap(Quinta.CORE.get());
                case "raw_quintium" -> mapping.remap(Quinta.INGOT.get());
                case "quintium_ore" -> mapping.remap(Items.IRON_ORE);
                case "deepslate_quintium_ore" -> mapping.remap(Items.DEEPSLATE_IRON_ORE);
                default -> {}
            }
        }
    }

    /** /quinta add|set &lt;players&gt; &lt;amount&gt;, for operators and testing. */
    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        var root = Commands.literal("quinta").requires(source -> source.hasPermission(2));
        for (String action : new String[]{"add", "set"}) {
            root.then(Commands.literal(action).then(Commands.argument("players", EntityArgument.players())
                    .then(Commands.argument("amount", LongArgumentType.longArg(0)).executes(context -> {
                        long amount = LongArgumentType.getLong(context, "amount");
                        var players = EntityArgument.getPlayers(context, "players");
                        for (ServerPlayer player : players) {
                            Wallet wallet = Wallet.of(player);
                            if (action.equals("add")) wallet.add(player, amount);
                            else wallet.set(player, amount);
                            context.getSource().sendSuccess(() -> Component.translatable("message.quinta.balance",
                                    player.getDisplayName(), Values.format(wallet.balance())), true);
                        }
                        return players.size();
                    }))));
        }
        event.getDispatcher().register(root);
    }

    @Mod.EventBusSubscriber(modid = Quinta.ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    static final class Setup {
        @SubscribeEvent
        public static void capabilities(RegisterCapabilitiesEvent event) {
            event.register(Wallet.class);
        }

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent event) {
            event.enqueueWork(Feat::register);
        }
    }
}
