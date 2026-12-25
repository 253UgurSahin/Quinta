package quinta.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;
import quinta.*;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Run with ./gradlew runGameTestServer. Not part of the finished jar. */
@GameTestHolder(Quinta.ID)
@PrefixGameTestTemplate(false)
public class QuintaTests {
    static final String EMPTY = "test_empty";
    static final BlockPos POS = new BlockPos(2, 2, 2);

    static void check(boolean ok, String message) {
        if (!ok) throw new net.minecraft.gametest.framework.GameTestAssertException(message);
    }

    static void same(long expected, long actual, String what) {
        check(expected == actual, what + ": expected " + expected + ", got " + actual);
    }

    static ServerPlayer player(GameTestHelper h) {
        var server = h.getLevel().getServer();
        ServerPlayer player = new ServerPlayer(server, h.getLevel(), new GameProfile(UUID.randomUUID(), "tester"));
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        connection.setProtocol(ConnectionProtocol.PLAY);
        new ServerGamePacketListenerImpl(server, connection, player);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos at = h.absolutePos(POS);
        player.moveTo(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5);
        player.getInventory().clearContent();
        return player;
    }

    @GameTest(template = EMPTY)
    public static void valuesFollowRecipes(GameTestHelper h) {
        same(1, Values.of(Items.COBBLESTONE), "cobblestone");
        same(288, Values.of(Items.IRON_INGOT), "iron");
        same(32, Values.of(Items.IRON_NUGGET), "iron nugget");
        same(2592, Values.of(Items.IRON_BLOCK), "iron block");
        same(8, Values.of(Items.OAK_PLANKS), "planks");
        same(9216 * 3 + 4 * 2, Values.of(Items.DIAMOND_PICKAXE), "diamond pickaxe");
        check(Values.of(Items.NETHERITE_CHESTPLATE) > Values.of(Items.DIAMOND_CHESTPLATE), "netherite chestplate");
        same(0, Values.of(Items.BEDROCK), "bedrock");
        same((72 + 288 + 2304 + 64 + 256) / 2, Values.of(Quinta.INGOT.get()), "quintium");
        for (Item item : List.of(Quinta.CORE.get(), Quinta.STONE.get(), Quinta.TABLE.get().asItem(), Quinta.PORTABLE_TABLE.get())) {
            check(Values.of(item) > 0, item + " has no value");
        }
        // What needs a Dark Core is not for sale: that takes a ritual.
        for (Item item : List.of(Quinta.DARK_CORE.get(), Quinta.CONDENSER.get().asItem(), Quinta.SMELTER.get().asItem(),
                Quinta.COLLECTOR.get().asItem(), Quinta.COLLECTOR_5.get().asItem(), Quinta.WARD_CANDLE.get().asItem(),
                Quinta.HARVEST_CANDLE.get().asItem())) {
            same(0, Values.of(item), "value of " + item);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void noRecipeMakesProfit(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var formulas = Values.formulas(server.getRecipeManager(), server.registryAccess());
        Quinta.LOG.info("No value: {}", net.minecraft.core.registries.BuiltInRegistries.ITEM.stream()
                .filter(i -> Values.of(i) == 0).map(Item::toString).sorted().toList());
        check(formulas.size() > 900, "only " + formulas.size() + " recipes read");
        var bad = Values.profitable(formulas, Values.all());
        check(bad.isEmpty(), "profitable recipes: " + bad.stream().map(f -> f.id().toString()).toList());
        h.succeed();
    }

    /** Starting with nothing but the game's own overworld items, everything of ours must be within reach. */
    @GameTest(template = EMPTY)
    public static void everythingIsMadeFromTheOverworld(GameTestHelper h) {
        Set<Item> reachable = new HashSet<>(Set.of(Items.DIAMOND, Items.EMERALD, Items.REDSTONE, Items.STONE, Items.DEEPSLATE, Items.SMOOTH_STONE,
                Items.OAK_PLANKS, Items.CRAFTING_TABLE, Items.IRON_INGOT, Items.GOLD_INGOT, Items.COPPER_INGOT, Items.LAPIS_LAZULI,
                Items.HOPPER, Items.CHEST, Items.GLASS, Items.FURNACE, Items.LEATHER, Items.STRING, Items.BOOK,
                Items.COPPER_BLOCK, Items.IRON_BLOCK, Items.GOLD_BLOCK, Items.DIAMOND_BLOCK, Items.EMERALD_BLOCK,
                Items.BRICKS, Items.ANVIL, Items.IRON_NUGGET, Items.GOLD_NUGGET, Items.CANDLE, Items.RED_WOOL, Items.WHITE_WOOL,
                Items.GUNPOWDER, Items.BONE, Items.ROTTEN_FLESH, Items.SPIDER_EYE, Items.WHEAT, Items.CARROT, Items.POTATO, Items.BEETROOT,
                Items.DARK_OAK_PLANKS, Items.PAPER, Items.BONE_BLOCK, Items.BONE_MEAL, Items.INK_SAC, Items.GLASS_BOTTLE,
                Items.RED_DYE, Items.GREEN_DYE, Items.BLACK_WOOL, Items.LEVER, Items.IRON_BARS, Items.POLISHED_DEEPSLATE, Items.AMETHYST_BLOCK, Items.ENDER_PEARL));
        // Those who sleep in the crypts and chapels of the overworld have these.
        reachable.addAll(Set.of(Quinta.SCYTHE.get(), Quinta.CHALICE.get()));
        // For the rituals. Endermen and monsters that leave souls are at home in the overworld too.
        Set<Item> offered = Set.of(Items.OBSIDIAN, Items.BONE, Items.ROTTEN_FLESH, Items.SPIDER_EYE, Items.IRON_SWORD, Items.IRON_HELMET,
                Items.BONE_BLOCK, Items.STRING, Items.LEATHER, Items.SADDLE, Items.HAY_BLOCK, Items.GOLDEN_CARROT, Items.GOLDEN_APPLE, Items.LEAD,
                Items.CLOCK, Items.POPPY, Items.GLASS_BOTTLE, Items.REDSTONE, Items.ENDER_PEARL, Items.SPYGLASS, Items.GLOW_INK_SAC, Items.PAPER,
                Items.FEATHER, Items.INK_SAC, Items.GOLD_INGOT, Items.CHAIN, Items.SUNFLOWER, Items.GLASS, Items.LIGHTNING_ROD, Items.LILY_PAD,
                Items.KELP, Items.RED_DYE, Items.GUNPOWDER, Items.BOOK, Items.IRON_HOE, Items.AMETHYST_SHARD, Items.LAPIS_LAZULI, Items.COMPASS);
        for (Ritual ritual : Ritual.values()) for (Item item : ritual.offerings()) {
            check(offered.contains(item) || item == Quinta.CORE.get() || item == Quinta.DARK_CORE.get(), ritual + " takes " + item);
        }
        var server = h.getLevel().getServer();
        var ours = Values.formulas(server.getRecipeManager(), server.registryAccess()).stream()
                .filter(f -> f.id().getNamespace().equals(Quinta.ID)).toList();
        boolean found = true;
        while (found) {
            found = false;
            for (var f : ours) {
                if (f.inputs().stream().allMatch(options -> options.stream().anyMatch(reachable::contains))) {
                    found |= reachable.add(f.output());
                }
            }
            if (reachable.contains(Quinta.DAGGER.get())) found |= reachable.add(Quinta.SOUL.get());
            if (reachable.containsAll(List.of(Quinta.SOUL.get(), Quinta.CORE.get(), Quinta.CIRCLE.get().asItem()))) {
                found |= reachable.add(Quinta.DARK_CORE.get());
            }
        }
        for (var f : ours) check(reachable.contains(f.output()), f.id() + " needs something else: " + f.inputs());
        for (Item item : BuiltInRegistries.ITEM) {
            if (own(item)) check(reachable.contains(item), item + " cannot be made");
        }
        h.succeed();
    }

    private static boolean own(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(Quinta.ID);
    }

    /** The mod uses the ores of the game and leaves the world alone. */
    @GameTest(template = EMPTY)
    public static void theModHasNoOresOfItsOwn(GameTestHelper h) {
        var features = h.getLevel().registryAccess().registryOrThrow(Registries.PLACED_FEATURE).keySet();
        check(features.stream().noneMatch(id -> id.getNamespace().equals(Quinta.ID)), "something of ours grows in the world");
        for (Block block : BuiltInRegistries.BLOCK) {
            if (own(block.asItem())) check(!block.defaultBlockState().is(Tags.Blocks.ORES), block + " is an ore");
        }
        var server = h.getLevel().getServer();
        var alloy = Values.formulas(server.getRecipeManager(), server.registryAccess()).stream()
                .filter(f -> f.id().equals(Quinta.id("quintium_ingot"))).findFirst().orElseThrow();
        Set<Item> parts = new HashSet<>();
        alloy.inputs().forEach(parts::addAll);
        check(parts.equals(Set.of(Items.COPPER_INGOT, Items.IRON_INGOT, Items.GOLD_INGOT, Items.REDSTONE, Items.LAPIS_LAZULI)),
                "quintium is made of " + parts);
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void blocksDropThemselves(GameTestHelper h) {
        ItemStack iron = new ItemStack(Items.IRON_PICKAXE);
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!own(block.asItem())) continue;
            var drops = Block.getDrops(block.defaultBlockState(), h.getLevel(), h.absolutePos(POS), null, null, iron);
            check(drops.size() == 1 && drops.get(0).is(block.asItem()), block + " drops " + drops);
        }
        h.succeed();
    }

    /**
     * Otherwise players could keep buying a block, breaking it and selling what drops, for free Quint.
     * A few Quint are fine: leaves give a stick now and then, and any log is worth more than that.
     */
    @GameTest(template = EMPTY)
    public static void noBlockIsWorthMoreBroken(GameTestHelper h) {
        List<ItemStack> tools = new ArrayList<>();
        for (Item item : List.of(Items.NETHERITE_PICKAXE, Items.NETHERITE_AXE, Items.NETHERITE_SHOVEL, Items.NETHERITE_HOE)) {
            ItemStack fortune = new ItemStack(item);
            fortune.enchant(Enchantments.BLOCK_FORTUNE, 3);
            tools.add(new ItemStack(item));
            tools.add(fortune);
        }
        tools.add(new ItemStack(Items.SHEARS));
        List<String> wrong = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            long whole = Values.of(block.asItem());
            if (whole <= 0) continue;
            for (ItemStack tool : tools) {
                double broken = averageDrops(h, block, tool, 40);
                // Only measure precisely where it might go wrong.
                if (broken > whole) broken = averageDrops(h, block, tool, 4000);
                if (broken > whole + 8) {
                    wrong.add(block + " " + whole + " -> " + Math.round(broken) + " with " + tool.getItem()
                            + (tool.isEnchanted() ? " and fortune" : ""));
                }
            }
        }
        check(wrong.isEmpty(), wrong.size() + " loopholes: " + wrong);
        h.succeed();
    }

    private static double averageDrops(GameTestHelper h, Block block, ItemStack tool, int times) {
        double total = 0;
        for (int i = 0; i < times; i++) {
            for (ItemStack drop : Block.getDrops(block.defaultBlockState(), h.getLevel(), h.absolutePos(POS), null, null, tool)) {
                total += Values.sellValue(drop) * drop.getCount();
            }
        }
        return total / times;
    }

    /** Condensers saved by version 0.1.0 had nine slots in and nine out. */
    @GameTest(template = EMPTY)
    public static void oldCondenserKeepsItsItems(GameTestHelper h) {
        ItemStackHandler old = new ItemStackHandler(18);
        old.setStackInSlot(8, new ItemStack(Items.REDSTONE, 3));
        old.setStackInSlot(9, new ItemStack(Items.IRON_INGOT, 35));
        CompoundTag tag = new CompoundTag();
        tag.put("Items", old.serializeNBT());
        h.setBlock(POS, Quinta.CONDENSER.get());
        CondenserBlockEntity c = (CondenserBlockEntity) h.getBlockEntity(POS);
        c.load(tag);
        same(3, c.items().getStackInSlot(8).getCount(), "input");
        same(35, c.items().getStackInSlot(CondenserBlockEntity.INPUTS).getCount(), "output");
        h.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void higherCollectorsMakeMore(GameTestHelper h) {
        List<Block> tiers = List.of(Quinta.COLLECTOR.get(), Quinta.COLLECTOR_2.get(), Quinta.COLLECTOR_3.get(),
                Quinta.COLLECTOR_4.get(), Quinta.COLLECTOR_5.get());
        for (int i = 0; i < 5; i++) {
            h.setBlock(new BlockPos(i, 2, 2), tiers.get(i));
            h.setBlock(new BlockPos(i, 3, 2), Blocks.TORCH);
        }
        h.runAfterDelay(60, () -> {
            long before = 0;
            for (int i = 0; i < 5; i++) {
                long stored = ((CollectorBlockEntity) h.getBlockEntity(new BlockPos(i, 2, 2))).stored();
                check(stored > before * 2, "level " + (i + 1) + " stored " + stored + ", previous " + before);
                before = stored;
            }
            h.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public static void everyShiftableBlockHasAValue(GameTestHelper h) {
        for (List<Block> group : ShiftGroups.all()) {
            for (Block block : group) check(Values.of(block.asItem()) > 0, block + " has no value");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void tableSellsAndBuys(GameTestHelper h) {
        h.setBlock(POS, Quinta.TABLE.get());
        ServerPlayer p = player(h);
        Wallet w = Wallet.of(p);
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new ExchangeMenu(id, inv,
                ContainerLevelAccess.create(h.getLevel(), h.absolutePos(POS))), Quinta.TABLE.get().getName()));
        ExchangeMenu menu = (ExchangeMenu) p.containerMenu;

        // Through the sell slot.
        menu.setCarried(new ItemStack(Items.IRON_INGOT, 10));
        menu.clicked(0, 0, ClickType.PICKUP, p);
        menu.broadcastChanges();
        same(2880, w.balance(), "balance after sale");
        check(w.knows(Items.IRON_INGOT) && menu.slots.get(0).getItem().isEmpty(), "iron learned and slot empty");
        // Shift-click from the hotbar; a half-worn pickaxe brings in about half.
        ItemStack worn = new ItemStack(Items.IRON_PICKAXE);
        worn.setDamageValue(worn.getMaxDamage() / 2);
        long half = Values.of(Items.IRON_PICKAXE) / 2;
        p.getInventory().setItem(0, worn);
        menu.clicked(ExchangeMenu.FIRST_INVENTORY + 27, 0, ClickType.QUICK_MOVE, p);
        same(2880 + half, w.balance(), "balance after worn pickaxe");
        // An unknown or worthless item cannot be bought, and items with contents cannot be sold.
        menu.take(p, Items.DIAMOND, false);
        check(menu.getCarried().isEmpty(), "bought an unknown item");
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.getOrCreateTag().put("BlockEntityTag", new CompoundTag());
        p.getInventory().setItem(0, box);
        menu.clicked(ExchangeMenu.FIRST_INVENTORY + 27, 0, ClickType.QUICK_MOVE, p);
        check(!p.getInventory().getItem(0).isEmpty(), "sold a filled shulker box");
        // Buying.
        w.set(p, 288 * 5 + 100);
        menu.take(p, Items.IRON_INGOT, false);
        same(1, menu.getCarried().getCount(), "cursor");
        menu.take(p, Items.IRON_INGOT, true);
        same(4, p.getInventory().countItem(Items.IRON_INGOT), "inventory");
        same(100, w.balance(), "balance after buying");
        menu.take(p, Items.IRON_INGOT, false);
        same(1, menu.getCarried().getCount(), "bought without money");
        // A full inventory costs nothing.
        for (int i = 0; i < 36; i++) p.getInventory().setItem(i, new ItemStack(Items.STICK, 64));
        w.set(p, 100_000);
        menu.take(p, Items.IRON_INGOT, true);
        same(100_000, w.balance(), "balance with full inventory");
        // The forget slot takes the item off the list, but the player keeps it.
        same(1, menu.getCarried().getCount(), "cursor before forgetting");
        menu.clicked(ExchangeMenu.FORGET, 0, ClickType.PICKUP, p);
        check(!w.knows(Items.IRON_INGOT) && w.knows(Items.IRON_PICKAXE), "only iron forgotten");
        same(1, menu.getCarried().getCount(), "cursor after forgetting");
        h.succeed();
    }

    /** The portable table works without a table nearby, for as long as the player carries it. */
    @GameTest(template = EMPTY)
    public static void portableTableWorksAnywhere(GameTestHelper h) {
        ServerPlayer p = player(h);
        Wallet w = Wallet.of(p);
        ItemStack table = new ItemStack(Quinta.PORTABLE_TABLE.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, table);
        check(table.use(h.getLevel(), p, InteractionHand.MAIN_HAND).getResult().consumesAction(), "does not open");
        check(p.containerMenu instanceof ExchangeMenu, "opens " + p.containerMenu);
        ExchangeMenu menu = (ExchangeMenu) p.containerMenu;
        int held = ExchangeMenu.FIRST_INVENTORY + 27 + p.getInventory().selected;
        // Selling and buying, far away from where it was opened too.
        p.getInventory().setItem(9, new ItemStack(Items.IRON_INGOT, 10));
        menu.clicked(ExchangeMenu.FIRST_INVENTORY, 0, ClickType.QUICK_MOVE, p);
        same(2880, w.balance(), "balance after sale");
        p.moveTo(p.getX() + 500, p.getY(), p.getZ());
        check(menu.stillValid(p), "closed on the way");
        menu.take(p, Items.IRON_INGOT, true);
        same(10, p.getInventory().countItem(Items.IRON_INGOT), "iron bought");
        // It cannot be sold to itself, whichever way the player tries.
        menu.clicked(held, 0, ClickType.QUICK_MOVE, p);
        menu.clicked(ExchangeMenu.SELL, p.getInventory().selected, ClickType.SWAP, p);
        check(p.getMainHandItem().is(Quinta.PORTABLE_TABLE.get()), "the table was sold to itself");
        menu.clicked(held, 0, ClickType.PICKUP, p);
        check(menu.stillValid(p), "closed while the table is on the cursor");
        menu.clicked(ExchangeMenu.SELL, 0, ClickType.PICKUP, p);
        menu.broadcastChanges();
        check(menu.getCarried().is(Quinta.PORTABLE_TABLE.get()), "the table was put into itself");
        same(0, w.balance(), "balance after trying to sell it");
        // Gone is gone.
        menu.clicked(-999, 0, ClickType.PICKUP, p);
        check(!menu.stillValid(p), "still open without the table");
        // The table at home does buy it.
        long value = Values.of(Quinta.PORTABLE_TABLE.get());
        same(Values.of(Quinta.TABLE.get().asItem()) + 4 * Values.of(Quinta.QUINTIUM_BLOCK.get().asItem()) + 2 * Values.of(Quinta.CORE.get())
                + 2 * Values.of(Items.EMERALD_BLOCK), value, "value of the table");
        p.getInventory().setItem(9, new ItemStack(Quinta.PORTABLE_TABLE.get()));
        new ExchangeMenu(1, p.getInventory()).clicked(ExchangeMenu.FIRST_INVENTORY, 0, ClickType.QUICK_MOVE, p);
        same(value, w.balance(), "balance after selling it at home");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void walletIsSavedAndKeptAfterDeath(GameTestHelper h) {
        ServerPlayer p = player(h);
        Wallet.of(p).sell(p, new ItemStack(Items.DIAMOND, 2));
        CompoundTag saved = p.saveWithoutId(new CompoundTag());
        ServerPlayer loaded = player(h);
        loaded.load(saved);
        same(18432, Wallet.of(loaded).balance(), "loaded balance");
        check(Wallet.of(loaded).knows(Items.DIAMOND), "loaded knowledge");
        p.discard();
        ServerPlayer fresh = player(h);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
                new net.minecraftforge.event.entity.player.PlayerEvent.Clone(fresh, p, true));
        same(18432, Wallet.of(fresh).balance(), "balance after death");
        h.succeed();
    }

    private static PouchMenu open(ServerPlayer p, Pouch pouch) {
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Quinta.POUCHES.get(pouch).get()));
        p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
        return (PouchMenu) p.containerMenu;
    }

    @GameTest(template = EMPTY)
    public static void pouchesKeepWhatIsInThem(GameTestHelper h) {
        ServerPlayer p = player(h);
        for (Pouch pouch : Pouch.values()) {
            p.getInventory().clearContent();
            PouchMenu menu = open(p, pouch);
            // Shift-click from the player's own first row into the pouch, a different amount for each kind.
            ItemStack named = new ItemStack(Items.DIAMOND, 10 + pouch.rows);
            named.setHoverName(net.minecraft.network.chat.Component.literal(pouch.id()));
            p.getInventory().setItem(9, named);
            menu.clicked(pouch.slots(), 0, ClickType.QUICK_MOVE, p);
            check(p.getInventory().getItem(9).isEmpty(), pouch + " did not take the diamonds");
            // The very last slot works too.
            p.getInventory().setItem(10, new ItemStack(Items.APPLE, 3));
            menu.clicked(pouch.slots() + 1, 0, ClickType.PICKUP, p);
            menu.clicked(pouch.slots() - 1, 0, ClickType.PICKUP, p);
            check(menu.getCarried().isEmpty(), pouch + " did not take the apples");
            p.closeContainer();
        }
        CompoundTag saved = p.saveWithoutId(new CompoundTag());
        ServerPlayer loaded = player(h), fresh = player(h), other = player(h);
        loaded.load(saved);
        p.discard();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
                new net.minecraftforge.event.entity.player.PlayerEvent.Clone(fresh, p, true));
        for (Pouch pouch : Pouch.values()) {
            for (ServerPlayer owner : List.of(loaded, fresh)) {
                PouchMenu menu = open(owner, pouch);
                ItemStack diamonds = menu.slots.get(0).getItem();
                same(10 + pouch.rows, diamonds.getCount(), pouch + " diamonds");
                check(diamonds.getHoverName().getString().equals(pouch.id()), pouch + " mixed up with another kind");
                same(3, menu.slots.get(pouch.slots() - 1).getItem().getCount(), pouch + " apples");
                // And out again.
                menu.clicked(0, 0, ClickType.QUICK_MOVE, owner);
                check(menu.slots.get(0).getItem().isEmpty(), pouch + " kept the diamonds");
                owner.closeContainer();
            }
            check(open(other, pouch).slots.get(0).getItem().isEmpty(), "another player can see what is in " + pouch);
        }
        same(12 + 13 + 14 + 15 + 16, loaded.getInventory().countItem(Items.DIAMOND), "diamonds taken out");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void pouchesDoNotFitInPouches(GameTestHelper h) {
        ServerPlayer p = player(h);
        PouchMenu menu = open(p, Pouch.IRON);
        int held = Pouch.IRON.slots() + 27 + p.getInventory().selected;
        menu.clicked(held, 0, ClickType.QUICK_MOVE, p);
        menu.clicked(0, p.getInventory().selected, ClickType.SWAP, p);
        check(p.getMainHandItem().is(Quinta.POUCHES.get(Pouch.IRON).get()), "the pouch went into itself");
        check(menu.stillValid(p), "closed while the pouch is there");
        // Picking the pouch up with the mouse keeps the menu open, throwing it away does not.
        menu.clicked(held, 0, ClickType.PICKUP, p);
        check(menu.stillValid(p), "closed while the pouch is on the cursor");
        menu.clicked(0, 0, ClickType.PICKUP, p);
        check(!menu.getCarried().isEmpty() && menu.slots.get(0).getItem().isEmpty(), "the pouch was put into itself");
        menu.clicked(-999, 0, ClickType.PICKUP, p);
        check(!menu.stillValid(p), "still open without a pouch");
        h.succeed();
    }

    static InteractionResult shift(GameTestHelper h, ServerPlayer p, BlockPos pos) {
        ItemStack stone = p.getMainHandItem();
        BlockPos at = h.absolutePos(pos);
        return stone.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)));
    }

    @GameTest(template = EMPTY)
    public static void stoneShiftsBlocks(GameTestHelper h) {
        ServerPlayer p = player(h);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Quinta.STONE.get()));
        h.setBlock(POS, Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        shift(h, p, POS);
        h.assertBlockProperty(POS, RotatedPillarBlock.AXIS, Direction.Axis.X);
        h.assertBlockPresent(Blocks.SPRUCE_LOG, POS);
        p.setShiftKeyDown(true);
        shift(h, p, POS);
        h.assertBlockPresent(Blocks.OAK_LOG, POS);
        p.setShiftKeyDown(false);
        // Gravel to clay costs 60, so it needs Quint.
        h.setBlock(POS, Blocks.GRAVEL);
        shift(h, p, POS);
        h.assertBlockPresent(Blocks.GRAVEL, POS);
        Wallet.of(p).set(p, 100);
        shift(h, p, POS);
        h.assertBlockPresent(Blocks.CLAY, POS);
        same(40, Wallet.of(p).balance(), "balance after shifting");
        // 3 x 3
        p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        for (BlockPos pos : BlockPos.betweenClosed(1, 2, 1, 3, 2, 3)) h.setBlock(pos, Blocks.STONE);
        h.setBlock(new BlockPos(1, 2, 1), Blocks.GLASS);
        shift(h, p, POS);
        h.assertBlockPresent(Blocks.COBBLESTONE, new BlockPos(3, 2, 3));
        h.assertBlockPresent(Blocks.GLASS, new BlockPos(1, 2, 1));
        h.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void collectorMakesQuintFromLight(GameTestHelper h) {
        h.setBlock(POS, Quinta.COLLECTOR.get());
        h.setBlock(POS.above(), Blocks.TORCH);
        ServerPlayer p = player(h);
        h.runAfterDelay(90, () -> {
            CollectorBlockEntity collector = (CollectorBlockEntity) h.getBlockEntity(POS);
            long stored = collector.stored();
            check(stored >= 3 * 7 && stored <= 6 * 8, "stored " + stored);
            // Sneaking takes it at once, without the menu.
            p.setShiftKeyDown(true);
            h.useBlock(POS, p);
            check(p.containerMenu == p.inventoryMenu, "a menu opened");
            same(stored, Wallet.of(p).balance(), "collected");
            same(0, collector.stored(), "left in collector");
            h.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void condenserMakesTheChosenItem(GameTestHelper h) {
        h.setBlock(POS, Quinta.CONDENSER.get());
        CondenserBlockEntity c = (CondenserBlockEntity) h.getBlockEntity(POS);
        ServerPlayer p = player(h);
        h.useBlock(POS, p);
        CondenserMenu menu = (CondenserMenu) p.containerMenu;
        menu.setCarried(new ItemStack(Items.IRON_INGOT));
        menu.clicked(CondenserMenu.TARGET, 0, ClickType.PICKUP, p);
        same(1, menu.getCarried().getCount(), "the example item is kept");
        check(c.target() == Items.IRON_INGOT, "target");
        IItemHandler pipe = c.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).resolve().orElseThrow();
        check(ItemHandlerHelper.insertItem(pipe, new ItemStack(Items.BEDROCK), false).getCount() == 1, "took bedrock");
        check(ItemHandlerHelper.insertItem(pipe, new ItemStack(Items.REDSTONE, 20), false).isEmpty(), "refused redstone");
        check(pipe.extractItem(0, 1, true).isEmpty(), "pipe can take out inputs");
        h.runAfterDelay(20, () -> {
            // 20 x 64 = 1280 = 4 iron and 128 left over.
            same(4, c.items().getStackInSlot(CondenserBlockEntity.INPUTS).getCount(), "iron made");
            same(128, c.stored(), "left over");
            same(4, pipe.extractItem(CondenserBlockEntity.INPUTS, 64, true).getCount(), "pipe output");
            CompoundTag saved = c.saveWithoutMetadata();
            CondenserBlockEntity copy = new CondenserBlockEntity(c.getBlockPos(), c.getBlockState());
            copy.load(saved);
            check(copy.target() == Items.IRON_INGOT && copy.stored() == 128, "saved condenser");
            h.succeed();
        });
    }

    /** Lighting and putting out the fire changes the block, which must not touch what is inside. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void condenserBurnsOnlyWhileWorking(GameTestHelper h) {
        h.setBlock(POS, Quinta.CONDENSER.get().defaultBlockState().setValue(CondenserBlock.FACING, Direction.WEST));
        CondenserBlockEntity c = (CondenserBlockEntity) h.getBlockEntity(POS);
        h.assertBlockProperty(POS, CondenserBlock.LIT, false);
        c.items().setStackInSlot(0, new ItemStack(Items.REDSTONE, 20));
        h.runAfterDelay(10, () -> {
            h.assertBlockProperty(POS, CondenserBlock.LIT, false);
            c.setTarget(Items.IRON_INGOT);
        });
        h.runAfterDelay(25, () -> h.assertBlockProperty(POS, CondenserBlock.LIT, true));
        h.runAfterDelay(100, () -> {
            h.assertBlockProperty(POS, CondenserBlock.LIT, false);
            h.assertBlockProperty(POS, CondenserBlock.FACING, Direction.WEST);
            check(h.getBlockEntity(POS) == c && c.target() == Items.IRON_INGOT && c.stored() == 128, "condenser was reset");
            same(4, c.items().getStackInSlot(CondenserBlockEntity.INPUTS).getCount(), "iron made");
            h.succeed();
        });
    }

    /** Otherwise a tower of collectors would catch the same light over and over. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void coveredCollectorOnlyCountsItsCover(GameTestHelper h) {
        CollectorBlock block = (CollectorBlock) Quinta.COLLECTOR_5.get();
        BlockPos tower = new BlockPos(1, 2, 1), slab = new BlockPos(3, 2, 1), lamp = new BlockPos(1, 2, 3), glass = new BlockPos(3, 2, 3);
        for (BlockPos pos : List.of(tower, tower.above(), slab, lamp, glass)) h.setBlock(pos, block);
        h.setBlock(tower.above(2), Blocks.TORCH);
        h.setBlock(slab.above(), Blocks.STONE_SLAB);
        h.setBlock(slab.above(2), Blocks.TORCH);
        h.setBlock(lamp.above(), Blocks.GLOWSTONE);
        h.setBlock(glass.above(), Blocks.GLASS);
        h.setBlock(glass.above(2), Blocks.TORCH);
        h.runAfterDelay(40, () -> {
            same(0, block.rate(h.getLevel(), h.absolutePos(tower)), "under another collector");
            same(0, block.rate(h.getLevel(), h.absolutePos(slab)), "under a slab");
            same(1000, block.rate(h.getLevel(), h.absolutePos(lamp)), "under glowstone");
            check(block.rate(h.getLevel(), h.absolutePos(tower.above())) >= 900, "under a torch");
            check(block.rate(h.getLevel(), h.absolutePos(glass)) >= 800, "under glass");
            h.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void collectorFeedsCondenser(GameTestHelper h) {
        h.setBlock(POS, Quinta.COLLECTOR_3.get());
        h.setBlock(POS.above(), Blocks.TORCH);
        h.setBlock(POS.east(), Quinta.CONDENSER.get());
        CondenserBlockEntity c = (CondenserBlockEntity) h.getBlockEntity(POS.east());
        c.setTarget(Items.REDSTONE);
        h.succeedWhen(() -> check(c.items().getStackInSlot(CondenserBlockEntity.INPUTS).getCount() >= 5, "no redstone yet"));
    }

    static CondenserBlockEntity ironMaker(GameTestHelper h, BlockPos pos) {
        h.setBlock(pos, Quinta.CONDENSER.get());
        CondenserBlockEntity c = (CondenserBlockEntity) h.getBlockEntity(pos);
        c.setTarget(Items.IRON_INGOT);
        c.items().setStackInSlot(0, new ItemStack(Items.REDSTONE, 20)); // worth 4 iron
        return c;
    }

    static int ready(CondenserBlockEntity c) {
        int count = 0;
        for (int slot = CondenserBlockEntity.INPUTS; slot < CondenserBlockEntity.SLOTS; slot++) count += c.items().getStackInSlot(slot).getCount();
        return count;
    }

    static int iron(GameTestHelper h, BlockPos pos) {
        return ((Container) h.getBlockEntity(pos)).countItem(Items.IRON_INGOT);
    }

    /** No hopper needed in between, on whatever side the chest is. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void condenserFillsChestsNextToIt(GameTestHelper h) {
        record Pair(BlockPos condenser, Direction side, Block chest) {}
        List<Pair> pairs = List.of(new Pair(new BlockPos(0, 2, 0), Direction.EAST, Blocks.CHEST),
                new Pair(new BlockPos(0, 2, 3), Direction.DOWN, Blocks.BARREL),
                new Pair(new BlockPos(4, 2, 0), Direction.UP, Blocks.SHULKER_BOX),
                new Pair(new BlockPos(4, 2, 3), Direction.SOUTH, Blocks.TRAPPED_CHEST),
                new Pair(new BlockPos(2, 4, 2), Direction.NORTH, Blocks.RED_SHULKER_BOX));
        for (Pair pair : pairs) {
            h.setBlock(pair.condenser.relative(pair.side), pair.chest);
            ironMaker(h, pair.condenser);
        }
        h.runAfterDelay(20, () -> {
            for (Pair pair : pairs) {
                same(4, iron(h, pair.condenser.relative(pair.side)), "iron in the " + pair.chest);
                same(0, ready((CondenserBlockEntity) h.getBlockEntity(pair.condenser)), "iron left next to the " + pair.chest);
            }
            h.succeed();
        });
    }

    /** A hopper or another condenser may be what feeds this one, and a furnace or dispenser is no place to store things. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void condenserLeavesOtherBlocksAlone(GameTestHelper h) {
        h.setBlock(POS.above(), Blocks.HOPPER);
        h.setBlock(POS.north(), Blocks.DISPENSER);
        h.setBlock(POS.south(), Blocks.DROPPER);
        h.setBlock(POS.east(), Blocks.FURNACE);
        h.setBlock(POS.west(), Quinta.CONDENSER.get());
        CondenserBlockEntity c = ironMaker(h, POS), other = (CondenserBlockEntity) h.getBlockEntity(POS.west());
        h.runAfterDelay(40, () -> {
            same(4, ready(c), "iron still in the condenser");
            for (BlockPos pos : List.of(POS.above(), POS.north(), POS.south(), POS.east())) {
                check(((Container) h.getBlockEntity(pos)).isEmpty(), "something in " + h.getBlockState(pos).getBlock());
            }
            for (int slot = 0; slot < CondenserBlockEntity.SLOTS; slot++) {
                check(other.items().getStackInSlot(slot).isEmpty(), "something in the other condenser");
            }
            h.succeed();
        });
    }

    /** Both halves of a double chest are used. What does not fit stays in the condenser until there is room. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void fullChestLosesNothing(GameTestHelper h) {
        BlockPos near = new BlockPos(2, 2, 3), far = near.east();
        var chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
        h.setBlock(near, chest.setValue(ChestBlock.TYPE, ChestType.LEFT));
        h.setBlock(far, chest.setValue(ChestBlock.TYPE, ChestType.RIGHT));
        for (BlockPos half : List.of(near, far)) {
            Container box = (Container) h.getBlockEntity(half);
            for (int slot = 0; slot < box.getContainerSize(); slot++) box.setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        ((Container) h.getBlockEntity(far)).setItem(13, new ItemStack(Items.IRON_INGOT, 61));
        CondenserBlockEntity c = ironMaker(h, POS);
        h.runAfterDelay(40, () -> {
            same(64, iron(h, far), "iron in the far half");
            same(1, ready(c), "iron that does not fit");
            ((Container) h.getBlockEntity(near)).setItem(5, ItemStack.EMPTY);
        });
        h.runAfterDelay(60, () -> {
            same(64, iron(h, far), "iron in the far half at the end");
            same(1, iron(h, near), "iron in the near half");
            same(0, ready(c), "iron left behind");
            same(128, c.stored(), "Quint left over");
            h.succeed();
        });
    }

    // ---- the Book of Quint ----

    /** Every title and text in the book is there, with a place for each number. */
    @GameTest(template = EMPTY)
    public static void bookHasAllItsWords(GameTestHelper h) throws IOException {
        JsonObject words = words();
        for (Guide.Chapter chapter : Guide.CHAPTERS) {
            check(chapter.pages().size() % 2 == 0, chapter.pages().get(0).name() + " does not end on a right page");
        }
        for (Guide.Page page : Guide.PAGES) {
            word(words, page.name(), 0);
            for (Guide.Part part : page.parts()) {
                if (part instanceof Guide.Text text) word(words, text.name(), text.numbers().size());
                if (part instanceof Guide.Step step) word(words, step.name(), 0);
                if (part instanceof Guide.Picked picked) {
                    picked.texts().forEach(text -> word(words, text.name(), text.numbers().size()));
                    check(page.parts().stream().anyMatch(other -> other instanceof Guide.Recipes recipes
                            && recipes.names().size() == picked.texts().size()), "not one text for every recipe on " + page.name());
                }
                if (part instanceof Guide.Rule rule) {
                    word(words, rule.name(), 0);
                    word(words, rule.name() + ".lead", 0);
                }
            }
        }
        h.succeed();
    }

    /** Everything the mod says. */
    static JsonObject words() throws IOException {
        try (var in = new InputStreamReader(Quinta.class.getResourceAsStream("/assets/quinta/lang/en_us.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }

    private static void word(JsonObject words, String name, int numbers) {
        text(words, "guide.quinta." + name, numbers);
    }

    private static void text(JsonObject words, String name, int numbers) {
        check(words.has(name), "no words for " + name);
        same(numbers, words.get(name).getAsString().split("%s", -1).length - 1, "numbers in " + name);
    }

    /** Some texts are looked up by the name of a block, so nobody sees it in the code when one is missing. */
    @GameTest(template = EMPTY)
    public static void everythingHasItsText(GameTestHelper h) throws IOException {
        JsonObject words = words();
        int found = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            if (!own(item)) continue;
            text(words, item.getDescriptionId(), 0);
            List<Component> lines = new ArrayList<>();
            item.appendHoverText(new ItemStack(item), h.getLevel(), lines, TooltipFlag.NORMAL);
            for (Component line : lines) {
                if (!(line.getContents() instanceof TranslatableContents contents)) continue;
                text(words, contents.getKey(), contents.getArgs().length);
                found++;
            }
        }
        check(found > 15, "only " + found + " lines");
        Map.of("out", 1, "dark", 0, "no_quint", 0, "free", 0, "added", 2, "full", 1, "minutes", 1)
                .forEach((message, numbers) -> text(words, "message.quinta.candle." + message, numbers));
        h.succeed();
    }

    /** Whatever the mod adds can be looked up, with a recipe that fits on the page. */
    @GameTest(template = EMPTY)
    public static void bookExplainsEveryItem(GameTestHelper h) {
        var server = h.getLevel().getServer();
        for (Guide.Page page : Guide.PAGES) {
            for (Guide.Part part : page.parts()) {
                if (!(part instanceof Guide.Recipes recipes)) continue;
                for (String name : recipes.names()) {
                    var recipe = server.getRecipeManager().byKey(Quinta.id(name)).orElse(null);
                    check(recipe != null, "no recipe for " + name);
                    check(recipe.canCraftInDimensions(3, 3) && recipe.getIngredients().size() <= 9, name + " does not fit in a grid");
                    Item made = recipe.getResultItem(server.registryAccess()).getItem();
                    check(BuiltInRegistries.ITEM.getKey(made).equals(Quinta.id(name)), name + " makes " + made);
                }
            }
        }
        for (Item item : BuiltInRegistries.ITEM) {
            check((Guide.find(item) != null) == (own(item) && item != Quinta.BOOK.get()), "page of " + item);
        }
        check(Guide.find(Quinta.COLLECTOR_3.get().asItem()).recipe() == 2, "the third collector is not the third recipe");
        h.succeed();
    }

    /** The pages about the Quint Core and the Dark Core show what they are for, and the one about collectors who uses their Quint. */
    @GameTest(template = EMPTY)
    public static void bookTellsWhatCoresAreFor(GameTestHelper h) {
        var server = h.getLevel().getServer();
        ItemStack core = new ItemStack(Quinta.CORE.get());
        List<Guide.Row> rows = new ArrayList<>();
        Guide.PAGES.forEach(page -> page.parts().forEach(part -> {
            if (part instanceof Guide.Row row) rows.add(row);
        }));
        same(4, rows.size(), "rows of items");
        for (int row = 0; row < 2; row++) {
            ItemStack heart = row == 0 ? core : new ItemStack(Quinta.DARK_CORE.get());
            for (var item : rows.get(row).items()) {
                if (item == Quinta.DARK_CORE) continue;
                var recipe = server.getRecipeManager().byKey(BuiltInRegistries.ITEM.getKey(item.get().asItem())).orElseThrow();
                check(recipe.getIngredients().stream().anyMatch(part -> part.test(heart)), item.get() + " is made without a core");
            }
        }
        check(Ritual.DARK_CORE.offerings().contains(Quinta.CORE.get()), "a Dark Core is made without a core");
        List<Item> near = new ArrayList<>();
        for (int row = 2; row < 4; row++) rows.get(row).items().forEach(item -> near.add(item.get().asItem()));
        check(near.equals(CollectorMenu.users().stream().map(Block::asItem).toList()), "the book says " + near + " use the Quint of collectors");
        h.succeed();
    }

    /** The recipe is known from the first moment, and reading the book asks nothing of a server. */
    @GameTest(template = EMPTY)
    public static void bookIsThereFromTheStart(GameTestHelper h) {
        ServerPlayer p = player(h);
        CriteriaTriggers.TICK.trigger(p);
        check(p.getRecipeBook().contains(Quinta.id("book_of_quint")), "a new player does not know the recipe");
        ItemStack book = new ItemStack(Quinta.BOOK.get());
        check(book.is(ItemTags.BOOKSHELF_BOOKS), "does not fit in a bookshelf");
        p.setItemInHand(InteractionHand.MAIN_HAND, book);
        check(book.use(h.getLevel(), p, InteractionHand.MAIN_HAND).getResult().consumesAction(), "does not open");
        same(1, p.getMainHandItem().getCount(), "books left after reading");
        h.succeed();
    }

    /** What the book says about light: the numbers in the table, and how long a collector can go on. */
    @GameTest(template = EMPTY)
    public static void bookIsRightAboutLight(GameTestHelper h) {
        int[][] rates = {{8, 6, 2}, {40, 32, 10}, {200, 160, 53}, {500, 400, 133}, {1000, 800, 266}};
        for (int level = 0; level < rates.length; level++) {
            CollectorBlock collector = (CollectorBlock) Quinta.COLLECTORS.get(level).get();
            same(rates[level][0], collector.rate(15), "level " + (level + 1) + " in the sun");
            same(rates[level][1], collector.rate(12), "level " + (level + 1) + " in the rain");
            same(rates[level][2], collector.rate(4), "level " + (level + 1) + " at night");
            same(20, collector.capacity() / collector.maxRate() / 60, "minutes of sun that fit in level " + (level + 1));
        }
        h.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void smallSetupWorks(GameTestHelper h) {
        setupWorks(h, Guide.SMALL_SETUP, Items.COBBLESTONE);
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void bigSetupWorks(GameTestHelper h) {
        setupWorks(h, Guide.BIG_SETUP, Items.IRON_INGOT);
    }

    /** Built exactly like in the book and with light on every collector, the item ends up in the chest at full speed. */
    private static void setupWorks(GameTestHelper h, Guide.Setup setup, Item target) {
        BlockPos chest = null;
        CondenserBlockEntity condenser = null;
        for (Guide.Placed placed : setup.blocks()) {
            BlockPos pos = POS.offset(placed.x(), placed.y(), placed.z());
            check(h.getBlockState(pos).isAir(), "two blocks in the same place");
            h.setBlock(pos, placed.state().get());
            if (h.getBlockEntity(pos) instanceof CondenserBlockEntity found) condenser = found;
            if (placed.state().get().is(Blocks.CHEST)) chest = pos;
        }
        for (Guide.Placed placed : setup.blocks()) {
            if (!(placed.state().get().getBlock() instanceof CollectorBlock)) continue;
            BlockPos above = POS.offset(placed.x(), placed.y() + 1, placed.z());
            check(h.getBlockState(above).isAir(), "no light can reach the collector under " + above);
            h.setBlock(above, Blocks.LIGHT);
        }
        condenser.setTarget(target);
        CondenserBlockEntity maker = condenser;
        BlockPos goal = chest;
        h.runAfterDelay(100, () -> {
            int made = ((Container) h.getBlockEntity(goal)).countItem(target);
            check(made > 0, "nothing in the chest");
            double seconds = (double) (made * Values.of(target) + maker.stored()) / setup.quintPerSecond();
            // With one of four collectors in the wrong place this would be 3.75.
            check(seconds > 3.9 && seconds < 5.1, "made what takes " + seconds + " seconds in 5 seconds");
            h.succeed();
        });
    }
}
