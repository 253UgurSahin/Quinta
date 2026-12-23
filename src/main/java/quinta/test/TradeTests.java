package quinta.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import quinta.*;

import java.util.List;

import static quinta.test.QuintaTests.*;

/** Quint that goes from one player to another: coins and the Market Stall. */
@GameTestHolder(Quinta.ID)
@PrefixGameTestTemplate(false)
public class TradeTests {
    // ---- coins ----

    private static void use(ServerPlayer p) {
        p.setItemInHand(InteractionHand.MAIN_HAND, p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND).getObject());
    }

    /** From the balance to coins and back, without a Quint more or less. */
    @GameTest(template = EMPTY)
    public static void coinsAreWorthWhatTheySay(GameTestHelper h) {
        long[] values = {100, 1000, 10_000};
        ServerPlayer giver = player(h), friend = player(h);
        for (int i = 0; i < values.length; i++) {
            Item coin = Quinta.COINS.get(i).get();
            same(values[i], Values.of(coin), coin.toString());
            Wallet from = Wallet.of(giver), to = Wallet.of(friend);
            from.set(giver, 0);
            to.set(friend, 0);
            // The first one has to be made, and using it teaches the player to buy more.
            giver.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(coin));
            use(giver);
            check(giver.getMainHandItem().isEmpty(), coin + " is still there");
            check(from.knows(coin), coin + " is not on the wheel");
            from.set(giver, values[i] * 64);
            new ExchangeMenu(1, giver.getInventory()).take(giver, coin, true);
            same(0, from.balance(), "balance after taking out coins");
            same(64, giver.getInventory().countItem(coin), "coins taken out");
            // The friend uses one, and then all the others.
            friend.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(coin, 64));
            friend.setShiftKeyDown(false);
            use(friend);
            same(values[i], to.balance(), "balance after one coin");
            same(63, friend.getMainHandItem().getCount(), "coins left");
            friend.setShiftKeyDown(true);
            use(friend);
            same(values[i] * 64, to.balance(), "balance after all coins");
            check(friend.getMainHandItem().isEmpty(), "coins left after using all of them");
        }
        h.succeed();
    }

    /** A coin that some other mod put data on cannot be sold. It must not disappear for nothing. */
    @GameTest(template = EMPTY)
    public static void strangeCoinsStayWhereTheyAre(GameTestHelper h) {
        ServerPlayer p = player(h);
        ItemStack coins = new ItemStack(Quinta.GOLDEN_COIN.get(), 5);
        coins.getOrCreateTag().putInt("SomethingElse", 1);
        p.setItemInHand(InteractionHand.MAIN_HAND, coins);
        use(p);
        p.setShiftKeyDown(true);
        use(p);
        same(5, p.getMainHandItem().getCount(), "strange coins");
        same(0, Wallet.of(p).balance(), "balance");
        // A name is fine.
        ItemStack named = new ItemStack(Quinta.GOLDEN_COIN.get(), 5);
        named.setHoverName(Component.literal("Rent"));
        p.setItemInHand(InteractionHand.MAIN_HAND, named);
        use(p);
        same(50_000, Wallet.of(p).balance(), "balance after coins with a name");
        h.succeed();
    }

    // ---- the Market Stall ----

    private static final BlockPos TOP = POS.above();

    /** Put down by hand, so that it belongs to this player. */
    static StallBlockEntity stall(GameTestHelper h, ServerPlayer owner) {
        h.setBlock(POS.below(), Blocks.STONE);
        GoalTests.place(h, owner, Quinta.STALL.get(), POS);
        owner.getInventory().clearContent();
        h.assertBlockProperty(TOP, StallBlock.HALF, DoubleBlockHalf.UPPER);
        return (StallBlockEntity) h.getBlockEntity(POS);
    }

    static StallMenu visit(GameTestHelper h, ServerPlayer p) {
        h.useBlock(POS, p);
        check(p.containerMenu instanceof StallMenu, "the stall does not open");
        StallMenu menu = (StallMenu) p.containerMenu;
        menu.broadcastChanges();
        return menu;
    }

    /** The owner puts this in the first free place, for this price each. */
    static void offer(StallMenu menu, ServerPlayer owner, int slot, ItemStack stack, long price) {
        menu.setCarried(stack);
        menu.clicked(slot, 0, ClickType.PICKUP, owner);
        check(menu.getCarried().isEmpty(), "the stall did not take " + stack);
        menu.setPrice(slot, price);
    }

    @GameTest(template = EMPTY)
    public static void stallSellsToOthers(GameTestHelper h) {
        ServerPlayer owner = player(h), buyer = player(h);
        Wallet purse = Wallet.of(buyer);
        StallBlockEntity stall = stall(h, owner);
        StallMenu mine = visit(h, owner);
        check(mine.isMine(), "the owner is a customer");
        // With shift too. The price starts at what the item is worth.
        owner.getInventory().setItem(9, new ItemStack(Items.DIAMOND, 10));
        mine.clicked(StallMenu.GOODS, 0, ClickType.QUICK_MOVE, owner);
        same(9216, mine.price(0), "price to begin with");
        mine.setPrice(0, 500);
        offer(mine, owner, 5, new ItemStack(Items.OAK_LOG, 64), 40);
        owner.closeContainer();

        purse.set(buyer, 2000);
        StallMenu shop = visit(h, buyer);
        check(!shop.isMine(), "the customer owns the stall");
        same(500, shop.price(0), "price of a diamond");
        shop.clicked(0, 0, ClickType.PICKUP, buyer);
        check(shop.getCarried().is(Items.DIAMOND) && shop.getCarried().getCount() == 1, "not one diamond on the cursor");
        same(1500, purse.balance(), "balance after one diamond");
        shop.clicked(0, 0, ClickType.PICKUP, buyer);
        same(2, shop.getCarried().getCount(), "diamonds on the cursor");
        // Other things do not fit on the cursor now, and cost nothing.
        shop.clicked(5, 0, ClickType.PICKUP, buyer);
        same(1000, purse.balance(), "balance after a click that did not fit");
        shop.setCarried(ItemStack.EMPTY);
        // With shift as many as there is Quint for: 25 logs for 1000.
        shop.clicked(5, 0, ClickType.QUICK_MOVE, buyer);
        same(25, buyer.getInventory().countItem(Items.OAK_LOG), "logs");
        same(0, purse.balance(), "balance after the logs");
        same(39, stall.goods().getStackInSlot(5).getCount(), "logs left");
        shop.clicked(0, 0, ClickType.PICKUP, buyer);
        shop.clicked(0, 0, ClickType.QUICK_MOVE, buyer);
        same(8, stall.goods().getStackInSlot(0).getCount(), "diamonds left for someone without Quint");
        check(shop.stillValid(buyer), "closed after buying");
        // The Quint waits for the owner, who gets it once.
        same(0, Wallet.of(owner).balance(), "balance of the owner before coming back");
        mine = visit(h, owner);
        same(2000, Wallet.of(owner).balance(), "earned");
        same(2000, mine.earned(), "shown as earned");
        // While the stall is open it comes in at once.
        purse.set(buyer, 40);
        shop.clicked(5, 0, ClickType.QUICK_MOVE, buyer);
        same(0, purse.balance(), "balance after one more log");
        mine.broadcastChanges();
        same(2040, Wallet.of(owner).balance(), "earned while it was open");
        owner.closeContainer();
        visit(h, owner);
        same(2040, Wallet.of(owner).balance(), "earned twice");
        h.succeed();
    }

    /** Every way to click on something, tried by someone who does not own it. */
    @GameTest(template = EMPTY)
    public static void customersCannotTakeAnything(GameTestHelper h) {
        ServerPlayer owner = player(h), thief = player(h);
        StallBlockEntity stall = stall(h, owner);
        StallMenu mine = visit(h, owner);
        offer(mine, owner, 0, new ItemStack(Items.DIAMOND, 10), 0);
        offer(mine, owner, 1, new ItemStack(Items.EMERALD, 10), 1_000_000);
        owner.closeContainer();
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            thief.setGameMode(mode);
            thief.getInventory().clearContent();
            Wallet.of(thief).set(thief, 999_999);
            StallMenu shop = visit(h, thief);
            for (int slot = 0; slot < 2; slot++) {
                for (ClickType type : ClickType.values()) {
                    for (int button = 0; button < 3; button++) shop.clicked(slot, button, type, thief);
                }
                shop.quickMoveStack(thief, slot);
            }
            check(shop.getCarried().isEmpty() && thief.getInventory().isEmpty(), "got something for free: " + shop.getCarried());
            same(999_999, Wallet.of(thief).balance(), "balance of the thief");
            // Gathering everything that looks like what is on the cursor.
            shop.setCarried(new ItemStack(Items.DIAMOND));
            thief.getInventory().setItem(9, new ItemStack(Items.DIAMOND));
            shop.clicked(StallMenu.GOODS, 0, ClickType.PICKUP_ALL, thief);
            same(1, shop.getCarried().getCount(), "diamonds gathered");
            // Nor can anything be put in or be given another price.
            shop.clicked(3, 0, ClickType.PICKUP, thief);
            shop.setCarried(ItemStack.EMPTY);
            thief.getInventory().setItem(10, new ItemStack(Items.DIRT, 5));
            shop.clicked(StallMenu.GOODS + 1, 0, ClickType.QUICK_MOVE, thief);
            shop.clicked(3, 1, ClickType.SWAP, thief);
            shop.setPrice(0, 1);
            shop.setPrice(1, 1);
            check(stall.goods().getStackInSlot(2).isEmpty() && stall.goods().getStackInSlot(3).isEmpty(), "someone else filled the stall");
            thief.closeContainer();
        }
        mine = visit(h, owner);
        same(10, stall.goods().getStackInSlot(0).getCount(), "diamonds");
        same(10, stall.goods().getStackInSlot(1).getCount(), "emeralds");
        same(0, mine.price(0), "price of the diamonds");
        same(1_000_000, mine.price(1), "price of the emeralds");
        same(0, mine.earned(), "earned");
        h.succeed();
    }

    /** Nobody pays a price they have not seen. When the owner changes something, the customers have to look again. */
    @GameTest(template = EMPTY)
    public static void pricesDoNotChangeUnseen(GameTestHelper h) {
        ServerPlayer owner = player(h), buyer = player(h);
        stall(h, owner);
        StallMenu mine = visit(h, owner);
        offer(mine, owner, 0, new ItemStack(Items.DIAMOND, 10), 10);
        Wallet.of(buyer).set(buyer, 1_000_000);
        StallMenu shop = visit(h, buyer);
        check(shop.stillValid(buyer), "closed for no reason");
        mine.setPrice(0, 100_000);
        check(!shop.stillValid(buyer), "the price changed while the customer was looking");
        shop = visit(h, buyer);
        mine.clicked(0, 0, ClickType.PICKUP, owner);
        mine.setCarried(new ItemStack(Items.DIRT, 10));
        mine.clicked(0, 0, ClickType.PICKUP, owner);
        check(!shop.stillValid(buyer), "the goods changed while the customer was looking");
        // Too much, or less than nothing, is not a price.
        mine.setPrice(0, Long.MAX_VALUE);
        same(999_999_999_999L, mine.price(0), "highest price");
        mine.setPrice(0, -5);
        same(0, mine.price(0), "lowest price");
        mine.setPrice(-1, 5);
        mine.setPrice(StallMenu.GOODS, 5);
        h.succeed();
    }

    /** The price stays when everything is sold, and starts again for something else. */
    @GameTest(template = EMPTY)
    public static void stallRemembersPrices(GameTestHelper h) {
        ServerPlayer owner = player(h), buyer = player(h);
        stall(h, owner);
        StallMenu mine = visit(h, owner);
        offer(mine, owner, 0, new ItemStack(Items.DIAMOND, 2), 7);
        Wallet.of(buyer).set(buyer, 1000);
        visit(h, buyer).clicked(0, 0, ClickType.QUICK_MOVE, buyer);
        check(mine.slots.get(0).getItem().isEmpty(), "not sold out");
        mine.setCarried(new ItemStack(Items.DIAMOND, 3));
        mine.clicked(0, 0, ClickType.PICKUP, owner);
        same(7, mine.price(0), "price of new diamonds");
        mine.clicked(0, 0, ClickType.PICKUP, owner);
        mine.setCarried(new ItemStack(Items.IRON_INGOT, 3));
        mine.clicked(0, 0, ClickType.PICKUP, owner);
        same(288, mine.price(0), "price of iron");
        // What has no value at the Exchange Table gets no price by itself, but it can be sold.
        offer(mine, owner, 1, new ItemStack(Items.BEDROCK, 3), 25);
        same(25, mine.price(1), "price of bedrock");
        Wallet.of(buyer).set(buyer, 30);
        visit(h, buyer).clicked(1, 0, ClickType.QUICK_MOVE, buyer);
        same(1, buyer.getInventory().countItem(Items.BEDROCK), "bedrock bought");
        h.succeed();
    }

    /** What an item carries goes along: a name, enchantments, or what is in a shulker box. */
    @GameTest(template = EMPTY)
    public static void stallSellsTheItemItself(GameTestHelper h) {
        ServerPlayer owner = player(h), buyer = player(h);
        StallBlockEntity stall = stall(h, owner);
        StallMenu mine = visit(h, owner);
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        CompoundTag inside = new CompoundTag();
        inside.putString("Long", "x".repeat(5000));
        box.getOrCreateTag().put("BlockEntityTag", inside);
        box.setHoverName(Component.literal("Starter kit"));
        ItemStack before = box.copy();
        offer(mine, owner, 0, box, 1000);
        // Everyone around gets to see the box, but not all that is in it.
        CompoundTag shown = stall.getUpdateTag();
        ListTag goods = shown.getList("Shown", Tag.TAG_COMPOUND);
        same(1, goods.size(), "goods on the counter");
        check(ItemStack.of(goods.getCompound(0)).is(Items.SHULKER_BOX), "something else on the counter");
        check(shown.sizeInBytes() < 2000, "sends " + shown.sizeInBytes() + " bytes to everyone around");
        check(!shown.contains("Prices") && !shown.contains("Earned") && !shown.contains("Goods"), "tells everyone " + shown.getAllKeys());
        Wallet.of(buyer).set(buyer, 1000);
        visit(h, buyer).clicked(0, 0, ClickType.QUICK_MOVE, buyer);
        check(ItemStack.matches(before, buyer.getInventory().getItem(0)), "got " + buyer.getInventory().getItem(0).getTag());
        same(0, stall.getUpdateTag().getList("Shown", Tag.TAG_COMPOUND).size(), "goods on the counter of an empty stall");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void fullInventoryCostsNothing(GameTestHelper h) {
        ServerPlayer owner = player(h), buyer = player(h);
        stall(h, owner);
        offer(visit(h, owner), owner, 0, new ItemStack(Items.DIAMOND, 10), 10);
        for (int i = 0; i < 36; i++) buyer.getInventory().setItem(i, new ItemStack(Items.STICK, 64));
        buyer.getInventory().setItem(20, new ItemStack(Items.DIAMOND, 61));
        Wallet.of(buyer).set(buyer, 1000);
        StallMenu shop = visit(h, buyer);
        shop.clicked(0, 0, ClickType.QUICK_MOVE, buyer);
        same(64, buyer.getInventory().countItem(Items.DIAMOND), "diamonds that fit");
        same(970, Wallet.of(buyer).balance(), "balance after three");
        shop.clicked(0, 0, ClickType.QUICK_MOVE, buyer);
        same(970, Wallet.of(buyer).balance(), "balance after none");
        // With room and Quint for more it is still only what there is.
        buyer.getInventory().clearContent();
        shop.clicked(0, 0, ClickType.QUICK_MOVE, buyer);
        same(7, buyer.getInventory().countItem(Items.DIAMOND), "the last diamonds");
        same(900, Wallet.of(buyer).balance(), "balance after the last ones");
        for (ClickType type : List.of(ClickType.PICKUP, ClickType.QUICK_MOVE)) shop.clicked(0, 0, type, buyer);
        same(900, Wallet.of(buyer).balance(), "balance after nothing");
        h.succeed();
    }

    /** Only the owner takes it down, from either half. What was in it comes out, and so does the Quint it earned. */
    @GameTest(template = EMPTY)
    public static void onlyTheOwnerBreaksTheStall(GameTestHelper h) {
        for (BlockPos half : List.of(POS, TOP)) {
            ServerPlayer owner = player(h), other = player(h);
            StallBlockEntity stall = stall(h, owner);
            offer(visit(h, owner), owner, 0, new ItemStack(Items.DIAMOND, 10), 10);
            owner.closeContainer();
            Wallet.of(other).set(other, 1000);
            visit(h, other).clicked(0, 0, ClickType.QUICK_MOVE, other);
            other.closeContainer();
            offer(visit(h, owner), owner, 1, new ItemStack(Items.EMERALD, 3), 10);
            owner.closeContainer();
            Wallet.of(owner).set(owner, 0);
            visit(h, other).clicked(1, 0, ClickType.PICKUP, other);
            other.closeContainer();
            for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
                other.setGameMode(mode);
                for (BlockPos pos : List.of(POS, TOP)) {
                    check(!other.gameMode.destroyBlock(h.absolutePos(pos)), "someone else broke it in " + mode);
                    check(h.getBlockState(pos).getDestroyProgress(other, h.getLevel(), h.absolutePos(pos)) == 0, "it cracks for someone else");
                }
            }
            check(h.getBlockEntity(POS) == stall && h.getBlockState(TOP).is(Quinta.STALL.get()), "the stall is damaged");
            check(h.getBlockState(half).getDestroyProgress(owner, h.getLevel(), h.absolutePos(half)) > 0, "the owner cannot break it");
            check(owner.gameMode.destroyBlock(h.absolutePos(half)), "the owner cannot break it");
            check(h.getBlockState(POS).isAir() && h.getBlockState(TOP).isAir(), "half of it is still there");
            same(10, Wallet.of(owner).balance(), "earned but not collected yet");
            h.assertItemEntityCountIs(Quinta.STALL.get().asItem(), POS, 3, 1);
            h.assertItemEntityCountIs(Items.EMERALD, POS, 3, 2);
            h.assertItemEntityCountIs(Items.DIAMOND, POS, 3, 0);
            clean(h);
        }
        h.succeed();
    }

    private static void clean(GameTestHelper h) {
        h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(POS)).inflate(5)).forEach(ItemEntity::discard);
    }

    /** In creative mode it is gone without dropping a new one, but the goods are not lost. */
    @GameTest(template = EMPTY)
    public static void stallInCreativeMode(GameTestHelper h) {
        for (BlockPos half : List.of(POS, TOP)) {
            ServerPlayer owner = player(h);
            stall(h, owner);
            offer(visit(h, owner), owner, 0, new ItemStack(Items.DIAMOND, 10), 10);
            owner.closeContainer();
            owner.setGameMode(GameType.CREATIVE);
            check(owner.gameMode.destroyBlock(h.absolutePos(half)), "the owner cannot break it");
            check(h.getBlockState(POS).isAir() && h.getBlockState(TOP).isAir(), "half of it is still there");
            h.assertItemEntityCountIs(Quinta.STALL.get().asItem(), POS, 3, 0);
            h.assertItemEntityCountIs(Items.DIAMOND, POS, 3, 10);
            clean(h);
        }
        h.succeed();
    }

    /** Explosions, pistons, water and hoppers do not get at the goods either. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void stallIsSafe(GameTestHelper h) {
        ServerPlayer owner = player(h);
        StallBlockEntity stall = stall(h, owner);
        offer(visit(h, owner), owner, 0, new ItemStack(Items.DIAMOND, 10), 10);
        owner.closeContainer();
        owner.discard();
        var at = h.absoluteVec(net.minecraft.world.phys.Vec3.atCenterOf(POS));
        h.getLevel().explode(null, at.x + 1, at.y + 0.5, at.z, 4, Level.ExplosionInteraction.TNT);
        check(h.getBlockEntity(POS) == stall && h.getBlockState(TOP).is(Quinta.STALL.get()), "blown up");
        for (var type : List.of(EntityType.WITHER, EntityType.ENDER_DRAGON)) {
            check(!h.getBlockState(POS).canEntityDestroy(h.getLevel(), h.absolutePos(POS), type.create(h.getLevel())), "no match for " + type);
        }
        clean(h);
        h.setBlock(POS.below(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        h.setBlock(POS.north(), Blocks.PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.DirectionalBlock.FACING, Direction.SOUTH));
        h.setBlock(TOP.north(), Blocks.REDSTONE_BLOCK);
        for (Direction side : Direction.values()) {
            check(!stall.getCapability(ForgeCapabilities.ITEM_HANDLER, side).isPresent(), "pipes can reach the goods");
        }
        h.runAfterDelay(30, () -> {
            check(h.getBlockEntity(POS) == stall && h.getBlockState(TOP).is(Quinta.STALL.get()), "pushed away");
            same(10, stall.goods().getStackInSlot(0).getCount(), "diamonds");
            h.assertContainerEmpty(POS.below());
            h.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public static void stallIsSaved(GameTestHelper h) {
        ServerPlayer owner = player(h), buyer = player(h);
        StallBlockEntity stall = stall(h, owner);
        StallMenu mine = visit(h, owner);
        offer(mine, owner, 0, new ItemStack(Items.DIAMOND, 10), 1_000_000_007L);
        offer(mine, owner, 11, new ItemStack(Items.BEDROCK, 1), 3);
        owner.closeContainer();
        Wallet.of(buyer).set(buyer, 1_000_000_010L);
        StallMenu shop = visit(h, buyer);
        shop.clicked(0, 0, ClickType.QUICK_MOVE, buyer);
        shop.clicked(11, 0, ClickType.QUICK_MOVE, buyer);
        same(0, Wallet.of(buyer).balance(), "balance of the buyer");
        CompoundTag saved = stall.saveWithoutMetadata();
        StallBlockEntity copy = new StallBlockEntity(stall.getBlockPos(), stall.getBlockState());
        copy.load(saved);
        check(copy.saveWithoutMetadata().equals(saved), "not the same after loading: " + copy.saveWithoutMetadata());
        // Loaded over the one in the world, as if the server had been away.
        stall.load(saved);
        mine = visit(h, owner);
        check(mine.isMine(), "forgot whose stall it is");
        same(9, mine.slots.get(0).getItem().getCount(), "diamonds");
        same(1_000_000_007L, mine.price(0), "price of the diamonds");
        same(3, mine.price(11), "price of what is sold out");
        same(1_000_000_010L, mine.earned(), "earned");
        h.succeed();
    }

    /** One that a command put there belongs to whoever opens it first. */
    @GameTest(template = EMPTY)
    public static void stallWithoutOwner(GameTestHelper h) {
        h.setBlock(POS, Quinta.STALL.get());
        h.setBlock(TOP, Quinta.STALL.get().defaultBlockState().setValue(StallBlock.HALF, DoubleBlockHalf.UPPER));
        ServerPlayer first = player(h), second = player(h);
        // From the upper half as well.
        h.useBlock(TOP, first);
        check(first.containerMenu instanceof StallMenu menu && menu.isMine(), "the first is not the owner");
        check(!visit(h, second).isMine(), "the second is an owner too");
        h.succeed();
    }

    /** There has to be room for both halves. */
    @GameTest(template = EMPTY)
    public static void stallNeedsRoom(GameTestHelper h) {
        ServerPlayer p = player(h);
        h.setBlock(POS.below(), Blocks.STONE);
        h.setBlock(TOP, Blocks.STONE);
        ItemStack stack = new ItemStack(Quinta.STALL.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        shift(h, p, POS.below());
        check(h.getBlockState(POS).isAir() && stack.getCount() == 1, "stands with its head in a stone");
        h.succeed();
    }

    /** Whoever runs the server can take a stall away, but does not get what was earned with it. */
    @GameTest(template = EMPTY)
    public static void operatorTakesTheStallAway(GameTestHelper h) {
        ServerPlayer owner = player(h), buyer = player(h), operator = player(h);
        stall(h, owner);
        offer(visit(h, owner), owner, 0, new ItemStack(Items.DIAMOND, 10), 10);
        owner.closeContainer();
        Wallet.of(buyer).set(buyer, 30);
        visit(h, buyer).clicked(0, 0, ClickType.QUICK_MOVE, buyer);
        buyer.closeContainer();
        same(0, Wallet.of(buyer).balance(), "balance of the buyer");
        var operators = h.getLevel().getServer().getPlayerList().getOps();
        operators.add(new ServerOpListEntry(operator.getGameProfile(), 2, false));
        check(!operator.gameMode.destroyBlock(h.absolutePos(POS)), "an operator breaks it by accident, in survival mode");
        operator.setGameMode(GameType.CREATIVE);
        boolean broken = operator.gameMode.destroyBlock(h.absolutePos(TOP));
        operators.remove(operator.getGameProfile());
        check(broken && h.getBlockState(POS).isAir() && h.getBlockState(TOP).isAir(), "an operator cannot take it away");
        same(0, Wallet.of(operator).balance(), "balance of the operator");
        h.assertItemEntityCountIs(Items.DIAMOND, POS, 3, 7);
        clean(h);
        h.succeed();
    }

    /** Whatever a customer clicks on, they have what they paid for. */
    @GameTest(template = EMPTY)
    public static void clickingAroundCostsWhatItSays(GameTestHelper h) {
        ServerPlayer owner = player(h), buyer = player(h);
        StallBlockEntity stall = stall(h, owner);
        Item[] kinds = {Items.DIAMOND, Items.EMERALD, Items.IRON_PICKAXE};
        int[] counts = {50, 64, 1}, prices = {7, 11, 13};
        for (int k = 0; k < 3; k++) offer(visit(h, owner), owner, k, new ItemStack(kinds[k], counts[k]), prices[k]);
        owner.closeContainer();
        Wallet.of(buyer).set(buyer, 1000);
        buyer.getInventory().setItem(3, new ItemStack(Items.STICK, 64));
        StallMenu shop = visit(h, buyer);
        var random = new java.util.Random(6);
        for (int i = 0; i < 3000; i++) {
            // Mostly the goods, and the inventory below them.
            int slot = random.nextInt(random.nextBoolean() ? 3 : shop.slots.size());
            int button = random.nextInt(2);
            switch (random.nextInt(5)) {
                case 0 -> shop.clicked(slot, button, ClickType.PICKUP, buyer);
                // Not every time, or everything is sold at once.
                case 1 -> shop.clicked(slot, button, i % 9 == 0 || slot > 2 ? ClickType.QUICK_MOVE : ClickType.PICKUP, buyer);
                case 2 -> shop.clicked(slot, random.nextInt(9), ClickType.SWAP, buyer);
                case 3 -> shop.clicked(slot, button, ClickType.PICKUP_ALL, buyer);
                default -> {
                    shop.clicked(-999, AbstractContainerMenu.getQuickcraftMask(0, button), ClickType.QUICK_CRAFT, buyer);
                    for (int n = 0; n < 4; n++) {
                        shop.clicked(random.nextInt(shop.slots.size()), AbstractContainerMenu.getQuickcraftMask(1, button), ClickType.QUICK_CRAFT, buyer);
                    }
                    shop.clicked(-999, AbstractContainerMenu.getQuickcraftMask(2, button), ClickType.QUICK_CRAFT, buyer);
                }
            }
            shop.broadcastChanges();
            long paid = 0;
            for (int k = 0; k < 3; k++) {
                int bought = buyer.getInventory().countItem(kinds[k]) + (shop.getCarried().is(kinds[k]) ? shop.getCarried().getCount() : 0);
                same(counts[k], bought + stall.goods().getStackInSlot(k).getCount(), kinds[k] + " after click " + i);
                paid += (long) bought * prices[k];
            }
            same(1000 - paid, Wallet.of(buyer).balance(), "balance after click " + i);
        }
        check(Wallet.of(buyer).balance() < 100, "hardly bought anything: " + Wallet.of(buyer).balance());
        same(1000 - Wallet.of(buyer).balance(), visit(h, owner).earned(), "earned");
        h.succeed();
    }

    /** When the owner moves things around, nothing is made or lost. */
    @GameTest(template = EMPTY)
    public static void clickingAroundLosesNothing(GameTestHelper h) {
        ServerPlayer p = player(h);
        stall(h, p);
        var random = new java.util.Random(5);
        AbstractContainerMenu menu = visit(h, p);
        Item[] kinds = {Items.DIAMOND, Items.EMERALD, Items.IRON_PICKAXE};
        for (int i = 0; i < 12; i++) p.getInventory().setItem(i * 3, new ItemStack(kinds[i % 3], kinds[i % 3].getMaxStackSize()));
        for (int i = 0; i < 3000; i++) {
            ClickType type = List.of(ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.SWAP, ClickType.PICKUP_ALL).get(random.nextInt(4));
            menu.clicked(random.nextInt(menu.slots.size()), type == ClickType.SWAP ? random.nextInt(9) : random.nextInt(2), type, p);
            menu.broadcastChanges();
        }
        int[] counts = new int[3];
        for (int k = 0; k < 3; k++) {
            for (var slot : menu.slots) if (slot.getItem().is(kinds[k])) counts[k] += slot.getItem().getCount();
            if (menu.getCarried().is(kinds[k])) counts[k] += menu.getCarried().getCount();
        }
        same(256, counts[0], "diamonds");
        same(256, counts[1], "emeralds");
        same(4, counts[2], "pickaxes");
        h.succeed();
    }
}
