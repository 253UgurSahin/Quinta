package quinta.test;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.SkeletonHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import quinta.*;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static quinta.test.QuintaTests.*;

/** Black magic: souls, the rituals at a Magic Circle and what comes out of them. */
@GameTestHolder(Quinta.ID)
@PrefixGameTestTemplate(false)
public class RitualTests {
    private static final BlockPos[] CORNERS = {new BlockPos(0, 2, 0), new BlockPos(4, 2, 0), new BlockPos(0, 2, 4), new BlockPos(4, 2, 4),
            new BlockPos(2, 2, 0), new BlockPos(2, 2, 4), new BlockPos(0, 2, 2), new BlockPos(4, 2, 2)};

    /** A circle on a stone floor with this many burning candles around it. */
    private static MagicCircleBlockEntity circle(GameTestHelper h, int candles) {
        for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        h.setBlock(POS, Quinta.CIRCLE.get());
        for (int i = 0; i < candles; i++) h.setBlock(CORNERS[i], Quinta.CANDLES.get().defaultBlockState().setValue(BlockStateProperties.LIT, true));
        return (MagicCircleBlockEntity) h.getBlockEntity(POS);
    }

    /** Somebody who has everything a ritual takes, and no more than that. */
    private static ServerPlayer magician(GameTestHelper h, Ritual ritual) {
        ServerPlayer p = player(h);
        h.getLevel().addNewPlayer(p);
        ritual.offerings().forEach(item -> p.getInventory().add(new ItemStack(item)));
        p.getInventory().add(new ItemStack(Quinta.SOUL.get(), ritual.souls));
        Wallet.of(p).set(p, ritual.quint);
        return p;
    }

    /** The server is so fast here that a test can begin before this part of the world does. Then a ritual stands still at first. */
    private static GameTestSequence start(GameTestHelper h) {
        return h.startSequence().thenWaitUntil(() -> check(h.getLevel().shouldTickBlocksAt(h.absolutePos(POS)), "the world stands still here"));
    }

    private static void leave(GameTestHelper h, ServerPlayer p) {
        h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
    }

    private static RitualMenu open(GameTestHelper h, ServerPlayer p) {
        p.closeContainer();
        h.useBlock(POS, p);
        check(p.containerMenu instanceof RitualMenu, "a right-click does not open the grimoire");
        return (RitualMenu) p.containerMenu;
    }

    private static void begin(GameTestHelper h, ServerPlayer p, Ritual ritual) {
        RitualMenu menu = open(h, p);
        check(menu.canBegin(ritual, Wallet.of(p).balance()), ritual + " cannot begin: " + menu.problem(ritual) + ", candles " + menu.candles());
        check(menu.clickMenuButton(p, ritual.ordinal()), ritual + " does not begin");
        check(p.containerMenu == p.inventoryMenu, "the menu stays open");
    }

    private static AABB room(GameTestHelper h) {
        return new AABB(h.absolutePos(POS)).inflate(3.4, 2.5, 3.4);
    }

    private static int lies(GameTestHelper h, Item item) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, room(h), e -> e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    private static <T extends Entity> T only(GameTestHelper h, Class<T> kind) {
        List<T> found = h.getLevel().getEntitiesOfClass(kind, room(h), Entity::isAlive);
        same(1, found.size(), kind.getSimpleName() + "s here");
        return found.get(0);
    }

    /** It takes what it says, and only the Quint at the end. */
    @GameTest(template = EMPTY, timeoutTicks = 2000)
    public static void ritualMakesADarkCore(GameTestHelper h) {
        MagicCircleBlockEntity circle = circle(h, Ritual.DARK_CORE.candles - 1);
        Ritual ritual = Ritual.DARK_CORE;
        ServerPlayer p = magician(h, ritual);
        p.getInventory().add(new ItemStack(Quinta.SOUL.get(), 2));
        Wallet.of(p).add(p, 7);
        RitualMenu menu = open(h, p);
        same(ritual.candles - 1, menu.candles(), "candles");
        check(!menu.canBegin(ritual, Wallet.of(p).balance()) && !menu.clickMenuButton(p, ritual.ordinal()), "it begins with too few candles");
        same(ritual.souls + 2, p.getInventory().countItem(Quinta.SOUL.get()), "souls after a false start");
        h.setBlock(CORNERS[ritual.candles - 1], Quinta.CANDLES.get().defaultBlockState().setValue(BlockStateProperties.LIT, true));
        begin(h, p, ritual);
        same(2, p.getInventory().countItem(Quinta.SOUL.get()), "souls that are left");
        for (Item item : ritual.offerings()) same(0, p.getInventory().countItem(item), item + " that is left");
        check(p.getHealth() == 20 - 2 * ritual.hearts, "health after giving blood: " + p.getHealth());
        same(ritual.quint + 7, Wallet.of(p).balance(), "Quint at the start");
        check(h.getBlockState(POS).getValue(MagicCircleBlock.LIT), "the circle does not glow");
        check(circle.ritual() == ritual && circle.offerings().size() == 5, "nothing floats above the circle");
        h.useBlock(POS, p);
        check(p.containerMenu == p.inventoryMenu, "the grimoire opens during a ritual");
        start(h).thenIdle(MagicCircleBlockEntity.LENGTH - 10).thenExecute(() -> {
            check(circle.ritual() == ritual, "it was too short");
            same(0, lies(h, Quinta.DARK_CORE.get()), "Dark Cores before the end");
        }).thenWaitUntil(() -> check(circle.ritual() == null, "it goes on")).thenExecute(() -> {
            same(1, lies(h, Quinta.DARK_CORE.get()), "Dark Cores");
            same(7, Wallet.of(p).balance(), "Quint at the end");
            for (Item item : ritual.offerings()) same(0, lies(h, item), item + " on the floor");
            same(0, lies(h, Quinta.SOUL.get()), "souls on the floor");
            check(!h.getBlockState(POS).getValue(MagicCircleBlock.LIT), "the circle still glows");
            leave(h, p);
        }).thenSucceed();
    }

    private static void everythingIsBack(GameTestHelper h, Ritual ritual, long quint, ServerPlayer p) {
        for (Item item : ritual.offerings()) same(1, lies(h, item), item + " on the floor");
        same(ritual.souls, lies(h, Quinta.SOUL.get()), "souls on the floor");
        same(quint, Wallet.of(p).balance(), "Quint after a failure");
        same(0, lies(h, Quinta.DARK_CORE.get()), "Dark Cores after a failure");
    }

    @GameTest(template = EMPTY, timeoutTicks = 2000)
    public static void ritualFailsWhenACandleGoesOut(GameTestHelper h) {
        MagicCircleBlockEntity circle = circle(h, Ritual.DARK_CORE.candles);
        ServerPlayer p = magician(h, Ritual.DARK_CORE);
        begin(h, p, Ritual.DARK_CORE);
        start(h).thenIdle(30).thenExecute(() -> {
            check(circle.ritual() != null, "it stopped by itself");
            h.setBlock(CORNERS[1], h.getBlockState(CORNERS[1]).setValue(BlockStateProperties.LIT, false));
        }).thenIdle(10).thenExecute(() -> {
            check(circle.ritual() == null, "it goes on without a candle");
            check(!h.getBlockState(POS).getValue(MagicCircleBlock.LIT), "the circle still glows");
            everythingIsBack(h, Ritual.DARK_CORE, Ritual.DARK_CORE.quint, p);
            check(p.getHealth() <= 20 - 2 * Ritual.DARK_CORE.hearts + 0.5, "the blood came back too: " + p.getHealth());
            leave(h, p);
        }).thenSucceed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 2000)
    public static void ritualFailsWithoutThePlayer(GameTestHelper h) {
        MagicCircleBlockEntity circle = circle(h, Ritual.DARK_CORE.candles);
        ServerPlayer p = magician(h, Ritual.DARK_CORE);
        begin(h, p, Ritual.DARK_CORE);
        start(h).thenIdle(20).thenExecute(() -> {
            check(circle.ritual() != null, "it stopped by itself");
            p.setPos(p.getX(), p.getY() + 12, p.getZ());
        }).thenIdle(5).thenExecute(() -> {
            check(circle.ritual() == null, "it goes on without the player");
            everythingIsBack(h, Ritual.DARK_CORE, Ritual.DARK_CORE.quint, p);
            leave(h, p);
        }).thenSucceed();
    }

    /** Whoever spends the Quint in the meantime gets the rest back. */
    @GameTest(template = EMPTY, timeoutTicks = 2000)
    public static void ritualFailsWithoutQuint(GameTestHelper h) {
        MagicCircleBlockEntity circle = circle(h, Ritual.DARK_CORE.candles);
        ServerPlayer p = magician(h, Ritual.DARK_CORE);
        begin(h, p, Ritual.DARK_CORE);
        Wallet.of(p).set(p, Ritual.DARK_CORE.quint - 1);
        start(h).thenIdle(MagicCircleBlockEntity.LENGTH + 5).thenExecute(() -> {
            check(circle.ritual() == null, "it goes on");
            everythingIsBack(h, Ritual.DARK_CORE, Ritual.DARK_CORE.quint - 1, p);
            leave(h, p);
        }).thenSucceed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 2000)
    public static void breakingTheCircleGivesEverythingBack(GameTestHelper h) {
        circle(h, Ritual.DARK_CORE.candles);
        ServerPlayer p = magician(h, Ritual.DARK_CORE);
        begin(h, p, Ritual.DARK_CORE);
        start(h).thenIdle(10).thenExecute(() -> h.getLevel().destroyBlock(h.absolutePos(POS), true)).thenExecute(() -> {
            everythingIsBack(h, Ritual.DARK_CORE, Ritual.DARK_CORE.quint, p);
            same(1, lies(h, Quinta.CIRCLE.get().asItem()), "circles on the floor");
            leave(h, p);
        }).thenSucceed();
    }

    /** The world is closed and opened again in the middle of a ritual. */
    @GameTest(template = EMPTY, timeoutTicks = 2000)
    public static void closingTheWorldGivesEverythingBack(GameTestHelper h) {
        MagicCircleBlockEntity circle = circle(h, Ritual.DARK_CORE.candles);
        ServerPlayer p = magician(h, Ritual.DARK_CORE);
        begin(h, p, Ritual.DARK_CORE);
        start(h).thenIdle(10).thenExecute(() -> {
            CompoundTag saved = circle.saveWithFullMetadata();
            h.getLevel().removeBlockEntity(h.absolutePos(POS));
            h.getLevel().setBlockEntity(BlockEntity.loadStatic(h.absolutePos(POS), h.getBlockState(POS), saved));
        }).thenIdle(5).thenExecute(() -> {
            everythingIsBack(h, Ritual.DARK_CORE, Ritual.DARK_CORE.quint, p);
            check(!h.getBlockState(POS).getValue(MagicCircleBlock.LIT), "the circle still glows");
            check(((MagicCircleBlockEntity) h.getBlockEntity(POS)).ritual() == null, "it goes on");
            leave(h, p);
        }).thenIdle(10).thenExecute(() -> same(Ritual.DARK_CORE.souls, lies(h, Quinta.SOUL.get()), "souls a little later")).thenSucceed();
    }

    /** Too weak, too poor, or in creative mode. */
    @GameTest(template = EMPTY, timeoutTicks = 2000)
    public static void ritualAsksWhatItSays(GameTestHelper h) {
        MagicCircleBlockEntity circle = circle(h, 8);
        ServerPlayer p = magician(h, Ritual.DARK_CORE);
        RitualMenu menu = open(h, p);
        same(8, menu.candles(), "candles");
        for (Ritual ritual : Ritual.values()) check(menu.canBegin(ritual, Ritual.DARK_CORE.quint) == (ritual == Ritual.DARK_CORE), ritual + " with the things for a Dark Core");
        p.setHealth(2 * Ritual.DARK_CORE.hearts);
        check(!menu.clickMenuButton(p, 0), "it kills the player");
        p.setHealth(2 * Ritual.DARK_CORE.hearts + 1);
        Wallet.of(p).set(p, Ritual.DARK_CORE.quint - 1);
        check(!menu.clickMenuButton(p, 0), "it is too cheap");
        check(!menu.clickMenuButton(p, -1) && !menu.clickMenuButton(p, Ritual.values().length), "there is one ritual too many");
        Wallet.of(p).set(p, 0);
        p.getInventory().clearContent();
        p.setGameMode(GameType.CREATIVE);
        check(menu.clickMenuButton(p, 0), "it is not free in creative mode");
        start(h).thenIdle(20).thenExecute(() -> {
            h.setBlock(POS, Blocks.AIR);
            for (Item item : Ritual.DARK_CORE.offerings()) same(0, lies(h, item), item + " out of nothing");
            same(0, lies(h, Quinta.SOUL.get()), "souls out of nothing");
            leave(h, p);
        }).thenSucceed();
    }

    @GameTest(template = EMPTY)
    public static void everyRitualIsDifferent(GameTestHelper h) {
        var firsts = new HashSet<Item>();
        for (Ritual ritual : Ritual.values()) {
            same(5, new HashSet<>(ritual.offerings()).size(), "different offerings of " + ritual);
            check(firsts.add(ritual.offerings().get(0)), ritual + " starts with the same offering as another one");
            check(ritual.hearts < 10 && ritual.candles <= 8, ritual + " asks too much");
        }
        same(0, Values.of(Quinta.SOUL.get()), "price of a soul");
        same(0, Values.of(Quinta.DARK_CORE.get()), "price of a Dark Core");
        h.succeed();
    }

    // ---- what comes out ----

    /** Does the whole ritual, and then looks at what came out of it. */
    private static void whenDone(GameTestHelper h, ServerPlayer p, Ritual ritual, Runnable look) {
        MagicCircleBlockEntity circle = (MagicCircleBlockEntity) h.getBlockEntity(POS);
        begin(h, p, ritual);
        start(h).thenWaitUntil(() -> check(circle.ritual() == null, ritual + " goes on, after " + circle.time())).thenExecute(look)
                .thenExecute(() -> leave(h, p)).thenSucceed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 2000)
    public static void servantRises(GameTestHelper h) {
        circle(h, 6);
        ServerPlayer p = magician(h, Ritual.SERVANT), other = player(h);
        int sword = p.getInventory().findSlotMatchingItem(new ItemStack(Items.IRON_SWORD));
        p.getInventory().getItem(sword).setHoverName(Component.literal("Old Friend"));
        whenDone(h, p, Ritual.SERVANT, () -> {
            ServantEntity servant = only(h, ServantEntity.class);
            check(servant.isTame() && servant.isOwnedBy(p), "it serves nobody");
            check(servant.getMainHandItem().getHoverName().getString().equals("Old Friend"), "it does not hold the sword that was offered");
            check(servant.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET), "it has no helmet");
            check(servant.getHealth() == 40, "health " + servant.getHealth());
            check(isReached(h, p, "skeleton_crew") && !isReached(h, p, "the_dark_arts"), "the wrong goal");
            // Bones make it well.
            servant.setHealth(5);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BONE, 2));
            servant.mobInteract(p, InteractionHand.MAIN_HAND);
            check(servant.getHealth() == 15 && p.getMainHandItem().getCount() == 1, "a bone does not help: " + servant.getHealth());
            // Another sword: the old one comes back.
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
            servant.mobInteract(p, InteractionHand.MAIN_HAND);
            check(servant.getMainHandItem().is(Items.DIAMOND_SWORD), "it does not take the new sword");
            same(1, p.getInventory().countItem(Items.IRON_SWORD), "old swords");
            same(0, p.getInventory().countItem(Items.DIAMOND_SWORD), "new swords");
            // It sits for its owner, and does nothing for others.
            p.getInventory().clearContent();
            servant.mobInteract(other, InteractionHand.MAIN_HAND);
            check(!servant.isOrderedToSit(), "it obeys somebody else");
            servant.mobInteract(p, InteractionHand.MAIN_HAND);
            check(servant.isOrderedToSit(), "it does not sit");
            servant.mobInteract(p, InteractionHand.MAIN_HAND);
            check(!servant.isOrderedToSit(), "it does not get up");
            // And everything back.
            p.setShiftKeyDown(true);
            servant.mobInteract(p, InteractionHand.MAIN_HAND);
            p.setShiftKeyDown(false);
            check(servant.getMainHandItem().isEmpty() && servant.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "it keeps its things");
            same(1, p.getInventory().countItem(Items.DIAMOND_SWORD), "sword that came back");
            same(1, p.getInventory().countItem(Items.IRON_HELMET), "helmet that came back");
            // It leaves nothing but what it wears.
            servant.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
            servant.hurt(servant.damageSources().generic(), 1000);
            List<ItemEntity> left = h.getLevel().getEntitiesOfClass(ItemEntity.class, room(h));
            // Gravel from the ground around the test may have fallen in.
            left.removeIf(item -> item.getItem().getItem() instanceof BlockItem);
            check(left.size() == 1 && left.get(0).getItem().is(Items.STONE_SWORD) && !left.get(0).getItem().isDamaged(), "it leaves " + left);
        });
    }

    private static boolean isReached(GameTestHelper h, ServerPlayer p, String goal) {
        return p.getAdvancements().getOrStartProgress(h.getLevel().getServer().getAdvancements().getAdvancement(Quinta.id("goals/" + goal))).isDone();
    }

    /** It fights whoever hurts its owner, but leaves its owner, their other animals and creepers alone. */
    @GameTest(template = EMPTY, timeoutTicks = 2000)
    public static void servantFights(GameTestHelper h) {
        circle(h, 0);
        ServerPlayer p = player(h);
        h.getLevel().addNewPlayer(p);
        ServantEntity servant = h.spawn(Quinta.SERVANT.get(), new BlockPos(1, 2, 1));
        servant.tame(p);
        servant.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        Zombie zombie = h.spawn(EntityType.ZOMBIE, new BlockPos(3, 2, 3));
        zombie.setNoAi(true);
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        Wolf wolf = h.spawn(EntityType.WOLF, new BlockPos(3, 2, 1));
        wolf.tame(p);
        wolf.setOrderedToSit(true);
        Mob creeper = h.spawn(EntityType.CREEPER, new BlockPos(1, 2, 3));
        creeper.setNoAi(true);
        check(!servant.wantsToAttack(wolf, p) && !servant.wantsToAttack(creeper, p) && servant.wantsToAttack(zombie, p), "it attacks the wrong ones");
        check(!servant.canAttack(p) && !servant.canAttack(creeper), "it attacks its owner or a creeper");
        // A new player cannot be hurt for some seconds, but the servant only has to know who did it.
        start(h).thenWaitUntil(() -> check(p.tickCount > 0, "the player stands still")).thenExecute(() -> p.setLastHurtByMob(zombie))
                .thenWaitUntil(() -> check(!zombie.isAlive(), "the zombie lives")).thenExecute(() -> {
            check(creeper.getHealth() == creeper.getMaxHealth() && wolf.getHealth() == wolf.getMaxHealth(), "it hit somebody else");
            creeper.discard();
            leave(h, p);
        }).thenSucceed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 2000)
    public static void paleHorseComes(GameTestHelper h) {
        circle(h, 4);
        ServerPlayer p = magician(h, Ritual.PALE_HORSE);
        whenDone(h, p, Ritual.PALE_HORSE, () -> {
            SkeletonHorse horse = only(h, SkeletonHorse.class);
            check(horse.isTamed() && p.getUUID().equals(horse.getOwnerUUID()), "it is wild");
            check(horse.isSaddled(), "it has no saddle");
            horse.discard();
        });
    }

    /** The last animal comes back with its name and its collar, and once is enough. */
    @GameTest(template = EMPTY, timeoutTicks = 2000)
    public static void petsComeBackFromDeath(GameTestHelper h) {
        circle(h, 5);
        ServerPlayer p = magician(h, Ritual.RETURN), other = player(h);
        check(open(h, p).problem(Ritual.RETURN) == Ritual.Problem.NO_PET, "somebody died already");
        Horse horse = h.spawn(EntityType.HORSE, new BlockPos(1, 2, 1));
        horse.tameWithName(p);
        horse.equipSaddle(null);
        horse.getAttribute(Attributes.MAX_HEALTH).setBaseValue(16);
        // Other mods may let an animal carry things in a place that Quinta does not know.
        CompoundTag bag = horse.getPersistentData();
        ListTag shelf = new ListTag();
        shelf.add(new ItemStack(Items.EMERALD).save(new CompoundTag()));
        bag.put("Shelf", shelf);
        bag.put("Pocket", new ItemStack(Items.DIAMOND, 7).save(new CompoundTag()));
        bag.putInt("Trust", 5);
        horse.kill();
        Wolf wolf = h.spawn(EntityType.WOLF, new BlockPos(3, 2, 3));
        wolf.tame(p);
        wolf.setCustomName(Component.literal("Rex"));
        wolf.setCollarColor(DyeColor.LIME);
        wolf.addEffect(new MobEffectInstance(MobEffects.POISON, 1000));
        wolf.setOrderedToSit(true);
        wolf.hurt(wolf.damageSources().generic(), 1000);
        check(!wolf.isAlive(), "the wolf lives");
        Mob wild = h.spawn(EntityType.WOLF, new BlockPos(3, 2, 1));
        wild.kill();
        check(open(h, p).problem(Ritual.RETURN) == Ritual.Problem.NONE, "nobody can come back");
        check(open(h, other).problem(Ritual.RETURN) == Ritual.Problem.NO_PET, "the animals of others come back too");
        other.closeContainer();
        whenDone(h, p, Ritual.RETURN, () -> {
            Wolf back = only(h, Wolf.class);
            check(back != wolf && !back.getUUID().equals(wolf.getUUID()), "it never went away");
            check(back.isOwnedBy(p) && back.isTame(), "it forgot its owner");
            check(back.getName().getString().equals("Rex") && back.getCollarColor() == DyeColor.LIME, "it is not the same: " + back.getName().getString());
            check(back.getHealth() == back.getMaxHealth() && back.getActiveEffects().isEmpty(), "it is ill: " + back.getHealth());
            check(!back.isInSittingPose(), "it sits");
            back.discard();
            // Then the horse, without the saddle that it left behind.
            check(open(h, p).problem(Ritual.RETURN) == Ritual.Problem.NONE, "the horse is forgotten");
            circleRaises(h, p);
            Horse second = only(h, Horse.class);
            check(!second.isSaddled() && second.isTamed(), "the saddle came back too");
            same(16, (long) second.getHealth(), "health of the horse");
            CompoundTag carried = second.getPersistentData();
            check(carried.getInt("Trust") == 5 && !carried.contains("Pocket") && carried.getList("Shelf", Tag.TAG_COMPOUND).isEmpty(), "its things are there twice: " + carried);
            second.discard();
            check(open(h, p).problem(Ritual.RETURN) == Ritual.Problem.NO_PET, "they come back again and again");
            p.closeContainer();
        });
    }

    /** The end of the ritual, without the waiting. */
    private static void circleRaises(GameTestHelper h, ServerPlayer p) {
        p.setGameMode(GameType.CREATIVE);
        MagicCircleBlockEntity circle = (MagicCircleBlockEntity) h.getBlockEntity(POS);
        begin(h, p, Ritual.RETURN);
        var ticker = h.getBlockState(POS).getTicker(h.getLevel(), Quinta.CIRCLE_ENTITY.get());
        for (int i = 0; i < MagicCircleBlockEntity.LENGTH; i++) ticker.tick(h.getLevel(), h.absolutePos(POS), h.getBlockState(POS), circle);
        check(circle.ritual() == null, "it goes on");
    }

    /** Dying with a pact costs nothing, but only once. */
    @GameTest(template = EMPTY, timeoutTicks = 2000)
    public static void pactKeepsEverything(GameTestHelper h) {
        circle(h, 6);
        ServerPlayer p = magician(h, Ritual.PACT);
        whenDone(h, p, Ritual.PACT, () -> {
            check(open(h, p).problem(Ritual.PACT) == Ritual.Problem.PACT_ALREADY, "a second pact");
            p.closeContainer();
            p.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 5));
            p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            p.giveExperienceLevels(12);
            p.experienceProgress = 0.5f;
            Wallet.of(p).load(Wallet.of(p).save());
            p.die(p.damageSources().generic());
            same(0, h.getLevel().getEntitiesOfClass(ItemEntity.class, room(h)).size(), "things on the floor");
            check(p.getInventory().isEmpty(), "two of everything");
            ServerPlayer again = player(h);
            again.restoreFrom(p, false);
            same(5, again.getInventory().getItem(3).getCount(), "diamonds after dying");
            check(again.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE) && again.getOffhandItem().is(Items.SHIELD), "the armor is gone");
            check(again.experienceLevel == 12 && again.experienceProgress == 0.5f, "level " + again.experienceLevel);
            again.die(again.damageSources().generic());
            same(5, lies(h, Items.DIAMOND), "diamonds on the floor the second time");
            ServerPlayer third = player(h);
            third.restoreFrom(again, false);
            check(third.getInventory().isEmpty() && third.experienceLevel == 0, "the pact works twice");
            h.getLevel().getEntitiesOfClass(ItemEntity.class, room(h)).forEach(Entity::discard);
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 2000)
    public static void vampireDrinksBlood(GameTestHelper h) {
        circle(h, 4);
        ServerPlayer p = magician(h, Ritual.VAMPIRE);
        whenDone(h, p, Ritual.VAMPIRE, () -> {
            check(p.hasEffect(Quinta.VAMPIRE.get()), "nothing happened");
            Zombie zombie = h.spawn(EntityType.ZOMBIE, new BlockPos(3, 2, 3));
            zombie.setNoAi(true);
            zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0);
            p.setHealth(4);
            zombie.hurt(p.damageSources().playerAttack(p), 8);
            check(p.getHealth() == 6, "health after a hit: " + p.getHealth());
            zombie.invulnerableTime = 0;
            zombie.hurt(p.damageSources().arrow(new Arrow(h.getLevel(), p), p), 8);
            check(p.getHealth() == 6, "health after an arrow: " + p.getHealth());
            zombie.discard();
        });
    }

    /** Only the sun burns a vampire, and a hat keeps it off for a while. */
    @GameTest(template = EMPTY, timeoutTicks = 2000, batch = "vampire")
    public static void sunBurnsVampires(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        level.setDayTime(6000);
        level.setWeatherParameters(12000, 0, false, false);
        ServerPlayer p = player(h);
        BlockPos high = new BlockPos(p.getBlockX(), 250, p.getBlockZ());
        p.moveTo(high.getX() + 0.5, high.getY(), high.getZ() + 0.5);
        var vampire = Quinta.VAMPIRE.get();
        h.startSequence().thenWaitUntil(() -> check(level.isDay() && !level.isRaining() && level.canSeeSky(high.above()), "there is no sun yet")).thenExecute(() -> {
            vampire.applyEffectTick(p, 0);
            check(p.getRemainingFireTicks() > 0, "the sun does nothing");
            check(p.hasEffect(MobEffects.NIGHT_VISION), "it is blind at night");
            p.clearFire();
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            for (int i = 0; i < 40; i++) vampire.applyEffectTick(p, 0);
            check(p.getRemainingFireTicks() <= 0, "it burns with a hat on");
            int damage = p.getItemBySlot(EquipmentSlot.HEAD).getDamageValue();
            check(damage > 0 && damage < 40, "damage of the hat after 40 seconds: " + damage);
            p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            level.setBlockAndUpdate(high.above(3), Blocks.STONE.defaultBlockState());
        }).thenWaitUntil(() -> check(!level.canSeeSky(high.above()), "there is no shade yet")).thenExecute(() -> {
            vampire.applyEffectTick(p, 0);
            boolean burns = p.getRemainingFireTicks() > 0;
            level.setBlockAndUpdate(high.above(3), Blocks.AIR.defaultBlockState());
            check(!burns, "it burns under a roof");
            level.setDayTime(18000);
        }).thenWaitUntil(() -> check(!level.isDay() && level.canSeeSky(high.above()), "it is not night yet")).thenExecute(() -> {
            vampire.applyEffectTick(p, 0);
            check(p.getRemainingFireTicks() <= 0, "it burns at night");
        }).thenSucceed();
    }

    /** The owner of a world can switch rituals off, also while somebody is doing one. */
    @GameTest(template = EMPTY, timeoutTicks = 2000, batch = "no_rituals")
    public static void ritualsCanBeSwitchedOff(GameTestHelper h) {
        MagicCircleBlockEntity circle = circle(h, 5);
        ServerPlayer p = magician(h, Ritual.VAMPIRE);
        var server = h.getLevel().getServer();
        String on = "rituals_off = []", off = "rituals_off = [\"vampire\"]";
        TestServer.change(server, on, off);
        RitualMenu menu = open(h, p);
        Ritual.Problem problem = menu.problem(Ritual.VAMPIRE), other = menu.problem(Ritual.EVIL_EYE);
        boolean began = menu.clickMenuButton(p, Ritual.VAMPIRE.ordinal());
        TestServer.change(server, off, on);
        check(problem == Ritual.Problem.OFF && !began, "it can still be done: " + problem);
        check(other == Ritual.Problem.NONE, "another one is off too: " + other);
        begin(h, p, Ritual.VAMPIRE);
        TestServer.change(server, on, off);
        start(h).thenWaitUntil(() -> check(circle.ritual() == null, "it goes on")).thenExecute(() -> {
            TestServer.change(server, off, on);
            check(!p.hasEffect(Quinta.VAMPIRE.get()), "it worked");
            same(Ritual.VAMPIRE.souls, lies(h, Quinta.SOUL.get()) + p.getInventory().countItem(Quinta.SOUL.get()), "souls that come back");
            same(Ritual.VAMPIRE.quint, Wallet.of(p).balance(), "Quint that is still there");
            leave(h, p);
        }).thenSucceed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 2000)
    public static void evilEyeShowsMonsters(GameTestHelper h) {
        circle(h, 3);
        ServerPlayer p = magician(h, Ritual.EVIL_EYE);
        Zombie zombie = h.spawn(EntityType.ZOMBIE, new BlockPos(3, 2, 3));
        zombie.setNoAi(true);
        zombie.setInvulnerable(true);
        Mob cow = h.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        cow.setNoAi(true);
        begin(h, p, Ritual.EVIL_EYE);
        start(h).thenWaitUntil(() -> check(p.hasEffect(Quinta.EVIL_EYE.get()), "it goes on")).thenExecute(() -> {
            // The effect works once a second, for whoever has it.
            Quinta.EVIL_EYE.get().applyEffectTick(p, 0);
            check(zombie.hasEffect(MobEffects.GLOWING), "the zombie hides");
            check(!cow.hasEffect(MobEffects.GLOWING), "the cow glows");
            zombie.discard();
            cow.discard();
            leave(h, p);
        }).thenSucceed();
    }

    // ---- the sky: these change the time of the world, so they run by themselves ----

    @GameTest(template = EMPTY, timeoutTicks = 2000, batch = "sun")
    public static void sunRaces(GameTestHelper h) {
        circle(h, 4);
        ServerLevel level = h.getLevel();
        long before = level.getDayTime();
        level.setDayTime(24_000 * 3 + 1_000);
        ServerPlayer p = magician(h, Ritual.RACING_SUN);
        MagicCircleBlockEntity circle = (MagicCircleBlockEntity) h.getBlockEntity(POS);
        begin(h, p, Ritual.RACING_SUN);
        start(h).thenWaitUntil(() -> check(circle.ritual() == null, "it goes on")).thenIdle(3).thenExecute(() -> {
            long time = level.getDayTime() - 24_000 * 3;
            check(time > 1_300 && time < 3_000, "the sun does not race: " + time);
        }).thenIdle(110).thenExecute(() -> {
            long time = level.getDayTime() - 24_000 * 3;
            check(time >= 13_000 && time < 13_300, "it is not nightfall: " + time);
            circleRaces(h, p);
        }).thenIdle(110).thenExecute(() -> {
            long time = level.getDayTime() - 24_000 * 4;
            check(time >= 0 && time < 300, "it is not sunrise: " + time);
            level.setDayTime(before);
            leave(h, p);
        }).thenSucceed();
    }

    private static void circleRaces(GameTestHelper h, ServerPlayer p) {
        p.setGameMode(GameType.CREATIVE);
        MagicCircleBlockEntity circle = (MagicCircleBlockEntity) h.getBlockEntity(POS);
        begin(h, p, Ritual.RACING_SUN);
        var ticker = h.getBlockState(POS).getTicker(h.getLevel(), Quinta.CIRCLE_ENTITY.get());
        for (int i = 0; i < MagicCircleBlockEntity.LENGTH; i++) ticker.tick(h.getLevel(), h.absolutePos(POS), h.getBlockState(POS), circle);
    }

    @GameTest(template = EMPTY, timeoutTicks = 2000, batch = "storm")
    public static void stormComesAndGoes(GameTestHelper h) {
        circle(h, 4);
        ServerLevel level = h.getLevel();
        level.setWeatherParameters(6000, 0, false, false);
        ServerPlayer p = magician(h, Ritual.STORM);
        MagicCircleBlockEntity circle = (MagicCircleBlockEntity) h.getBlockEntity(POS);
        begin(h, p, Ritual.STORM);
        start(h).thenWaitUntil(() -> check(circle.ritual() == null, "it goes on")).thenExecute(() -> {
            check(level.getLevelData().isRaining() && level.getLevelData().isThundering(), "there is no storm");
            level.setWeatherParameters(6000, 0, false, false);
            leave(h, p);
        }).thenSucceed();
    }

    /** One red night with twice as many souls, in which nobody can sleep. */
    @GameTest(template = EMPTY, timeoutTicks = 2000, batch = "moon")
    public static void redMoonLastsOneNight(GameTestHelper h) {
        circle(h, 8);
        ServerLevel level = h.getLevel();
        long before = level.getDayTime(), today = 24_000 * 5;
        level.setDayTime(today + 6_000);
        ServerPlayer p = magician(h, Ritual.BLOOD_MOON);
        MagicCircleBlockEntity circle = (MagicCircleBlockEntity) h.getBlockEntity(POS);
        begin(h, p, Ritual.BLOOD_MOON);
        start(h).thenWaitUntil(() -> check(circle.ritual() == null, "it goes on")).thenExecute(() -> {
            check(!Skies.isRed(level), "it is red by day");
            check(open(h, p).problem(Ritual.BLOOD_MOON) == Ritual.Problem.MOON_ALREADY, "it can be called twice");
            p.closeContainer();
            same(1, souls(h, p, EntityType.ZOMBIE, new ItemStack(Quinta.DAGGER.get())), "souls by day");
            check(ForgeEventFactory.onPlayerSleepInBed(p, Optional.of(p.blockPosition())) == null, "nobody can sleep before it");
            level.setDayTime(today + 14_000);
            check(Skies.isRed(level), "it is not red");
            same(2, souls(h, p, EntityType.ZOMBIE, new ItemStack(Quinta.DAGGER.get())), "souls in the red night");
            check(ForgeEventFactory.onPlayerSleepInBed(p, Optional.of(p.blockPosition())) != null, "somebody can sleep");
            level.setDayTime(today + 23_100);
            check(!Skies.isRed(level), "it is red in the morning");
            level.setDayTime(today + 24_000 + 14_000);
            check(!Skies.isRed(level), "the next night is red too");
            check(open(h, p).problem(Ritual.BLOOD_MOON) == Ritual.Problem.NONE, "it can never be called again");
            p.closeContainer();
            level.setDayTime(before);
            leave(h, p);
        }).thenSucceed();
    }

    // ---- souls ----

    /** Lets a player with this in hand kill somebody, and counts the souls. */
    private static int souls(GameTestHelper h, ServerPlayer p, EntityType<? extends Mob> kind, ItemStack weapon) {
        Mob mob = h.spawn(kind, new BlockPos(3, 3, 3));
        mob.setNoAi(true);
        p.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        mob.hurt(p.damageSources().playerAttack(p), 1000);
        check(!mob.isAlive(), kind + " lives");
        int souls = lies(h, Quinta.SOUL.get());
        h.getLevel().getEntitiesOfClass(ItemEntity.class, room(h)).forEach(Entity::discard);
        h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, room(h)).forEach(Entity::discard);
        return souls;
    }

    @GameTest(template = EMPTY)
    public static void daggerTakesSouls(GameTestHelper h) {
        ServerPlayer p = player(h);
        ItemStack dagger = new ItemStack(Quinta.DAGGER.get());
        same(1, souls(h, p, EntityType.ZOMBIE, dagger), "souls of a zombie");
        same(2, souls(h, p, EntityType.ENDERMAN, dagger), "souls of an enderman");
        same(0, souls(h, p, EntityType.SILVERFISH, dagger), "souls of a silverfish");
        same(0, souls(h, p, EntityType.COW, dagger), "souls of a cow");
        same(0, souls(h, p, EntityType.ZOMBIE, new ItemStack(Items.DIAMOND_SWORD)), "souls with a sword");
        same(0, souls(h, p, EntityType.ZOMBIE, ItemStack.EMPTY), "souls with bare hands");
        // Not from a distance, and not without a player.
        p.setItemInHand(InteractionHand.MAIN_HAND, dagger);
        Mob far = h.spawn(EntityType.ZOMBIE, new BlockPos(3, 3, 3));
        far.hurt(p.damageSources().arrow(new Arrow(h.getLevel(), p), p), 1000);
        Mob alone = h.spawn(EntityType.ZOMBIE, new BlockPos(3, 3, 3));
        alone.kill();
        same(0, lies(h, Quinta.SOUL.get()), "souls from a distance");
        // Looting helps.
        dagger.enchant(net.minecraft.world.item.enchantment.Enchantments.MOB_LOOTING, 3);
        int many = 0;
        for (int i = 0; i < 40; i++) many += souls(h, p, EntityType.ZOMBIE, dagger);
        check(many > 60 && many <= 160, "souls of 40 zombies with Looting III: " + many);
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = "loot")
    public static void noLootMeansNoSouls(GameTestHelper h) {
        ServerPlayer p = player(h);
        var rule = h.getLevel().getGameRules().getRule(GameRules.RULE_DOMOBLOOT);
        rule.set(false, h.getLevel().getServer());
        int souls = souls(h, p, EntityType.ZOMBIE, new ItemStack(Quinta.DAGGER.get()));
        rule.set(true, h.getLevel().getServer());
        same(0, souls, "souls without loot");
        h.succeed();
    }
}
