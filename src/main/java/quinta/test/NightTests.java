package quinta.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.storage.loot.LootDataType;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import quinta.*;

import java.util.List;
import java.util.Map;

import static quinta.test.QuintaTests.*;

/** Soul Reapers, those who come at night, the places where the dead sleep, and what helps the Light Collectors. */
@GameTestHolder(Quinta.ID)
@PrefixGameTestTemplate(false)
public class NightTests {
    private static final long DAY = 24_000, NOON = DAY * 5 + 6_000, NIGHT = DAY * 5 + 18_000;

    private static AABB room(GameTestHelper h) {
        return new AABB(h.absolutePos(POS)).inflate(3.4, 2.5, 3.4);
    }

    private static int lies(GameTestHelper h, Item item) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, room(h), e -> e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    private static void sweep(GameTestHelper h) {
        h.getLevel().getEntitiesOfClass(ItemEntity.class, room(h)).forEach(Entity::discard);
        h.getLevel().getEntitiesOfClass(ExperienceOrb.class, room(h)).forEach(Entity::discard);
    }

    private static void floor(GameTestHelper h) {
        for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    private static ItemStack reaper(Item weapon, int level) {
        ItemStack stack = new ItemStack(weapon);
        if (level > 0) stack.enchant(Quinta.SOUL_REAPER.get(), level);
        return stack;
    }

    private static int souls(GameTestHelper h, ServerPlayer p, ItemStack weapon, AbstractArrow shot) {
        Mob mob = h.spawn(EntityType.ZOMBIE, new BlockPos(3, 3, 3));
        mob.setNoAi(true);
        p.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        mob.hurt(shot == null ? p.damageSources().playerAttack(p) : p.damageSources().arrow(shot, p), 1000);
        int souls = lies(h, Quinta.SOUL.get());
        sweep(h);
        return souls;
    }

    private static int souls(GameTestHelper h, ServerPlayer p, ItemStack weapon, int times) {
        int many = 0;
        for (int i = 0; i < times; i++) many += souls(h, p, weapon, null);
        return many;
    }

    // ---- soul reapers ----

    @GameTest(template = EMPTY)
    public static void soulReaperTakesSouls(GameTestHelper h) {
        ServerPlayer p = player(h);
        int first = souls(h, p, reaper(Items.IRON_SWORD, 1), 60), third = souls(h, p, reaper(Items.IRON_AXE, 3), 60);
        same(20, souls(h, p, reaper(Items.IRON_SWORD, 2), 20), "souls with level II");
        check(first >= 12 && first <= 48, "level I takes " + first + " of 60");
        check(third >= 72 && third <= 108, "level III takes " + third + " of 60");
        same(10, souls(h, p, new ItemStack(Quinta.SCYTHE.get()), 10), "souls with the scythe");
        h.succeed();
    }

    /** An arrow remembers the bow that it came from, also when the shooter holds something else by then. */
    @GameTest(template = EMPTY)
    public static void arrowsTakeSouls(GameTestHelper h) {
        ServerPlayer p = player(h);
        for (Item bow : List.of(Items.BOW, Items.CROSSBOW)) {
            for (int level : new int[]{0, 2}) {
                p.setItemInHand(InteractionHand.MAIN_HAND, reaper(bow, level));
                Arrow arrow = new Arrow(h.getLevel(), p);
                arrow.setNoGravity(true);
                arrow.setPos(arrow.position().add(0, 1, 0));
                h.getLevel().addFreshEntity(arrow);
                same(level == 0 ? 0 : 1, souls(h, p, ItemStack.EMPTY, arrow), "souls with level " + level + " on " + bow);
                arrow.discard();
            }
        }
        // The dagger only works from close by.
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Quinta.DAGGER.get()));
        Arrow arrow = new Arrow(h.getLevel(), p);
        h.getLevel().addFreshEntity(arrow);
        same(0, souls(h, p, new ItemStack(Quinta.DAGGER.get()), arrow), "souls of an arrow with a dagger in hand");
        arrow.discard();
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void soulReaperComesFromAnAnvil(GameTestHelper h) {
        ServerPlayer p = player(h);
        p.giveExperienceLevels(100);
        ItemStack book = SoulReaper.book(1);
        for (Item item : List.of(Items.DIAMOND_SWORD, Items.WOODEN_AXE, Items.BOW, Items.CROSSBOW, Items.TRIDENT)) {
            same(1, forged(p, new ItemStack(item), book).getEnchantmentLevel(Quinta.SOUL_REAPER.get()), "level on " + item);
            check(!Quinta.SOUL_REAPER.get().canApplyAtEnchantingTable(new ItemStack(item)), "an enchanting table puts it on " + item);
        }
        for (Item item : List.of(Items.DIAMOND_PICKAXE, Items.SHIELD, Items.IRON_HELMET, Quinta.DAGGER.get(), Quinta.SCYTHE.get())) {
            check(forged(p, new ItemStack(item), book).isEmpty(), "it goes on " + item);
        }
        ItemStack second = forged(p, book, book);
        check(EnchantedBookItem.getEnchantments(second).equals(EnchantedBookItem.getEnchantments(SoulReaper.book(2))), "two books make " + second.getTag());
        check(!Quinta.SOUL_REAPER.get().isTradeable() && !Quinta.SOUL_REAPER.get().isDiscoverable(), "villagers have it");
        h.succeed();
    }

    private static ItemStack forged(ServerPlayer p, ItemStack left, ItemStack right) {
        AnvilMenu anvil = new AnvilMenu(1, p.getInventory());
        anvil.getSlot(0).set(left.copy());
        anvil.getSlot(1).set(right.copy());
        anvil.createResult();
        return anvil.getSlot(2).getItem();
    }

    // ---- the coffins ----

    private static BlockState coffin(GameTestHelper h, BlockPos main, CoffinBlock.Sleeper sleeper) {
        BlockState state = Quinta.COFFIN.get().defaultBlockState().setValue(CoffinBlock.FACING, Direction.SOUTH).setValue(CoffinBlock.SLEEPER, sleeper);
        ServerLevel level = h.getLevel();
        level.setBlock(h.absolutePos(main), state, Block.UPDATE_CLIENTS);
        level.setBlock(h.absolutePos(main).relative(h.getLevel().getBlockState(h.absolutePos(main)).getValue(CoffinBlock.FACING).getOpposite()),
                state.setValue(CoffinBlock.MAIN, false), Block.UPDATE_CLIENTS);
        return state;
    }

    private static List<BossEntity> bosses(GameTestHelper h) {
        return h.getLevel().getEntitiesOfClass(BossEntity.class, room(h), Entity::isAlive);
    }

    private static void beaten(GameTestHelper h, CoffinBlock.Sleeper sleeper, Item treasure) {
        floor(h);
        coffin(h, POS, sleeper);
        ServerPlayer p = player(h);
        BlockPos place = h.absolutePos(POS), other = place.north();
        ServerLevel level = h.getLevel();
        same(0, (long) (level.getBlockState(place).getDestroyProgress(p, level, place) * 1000), "how fast it breaks");
        // Either half opens it, and only once.
        h.useBlock(POS.north(), p);
        h.useBlock(POS, p);
        same(1, bosses(h).size(), "who wakes up");
        check(level.getBlockState(place).getValue(CoffinBlock.OPEN) && level.getBlockState(other).getValue(CoffinBlock.OPEN), "half of it is closed");
        check(level.getBlockState(place).getDestroyProgress(p, level, place) > 0, "it cannot be broken when it is empty");
        BossEntity boss = bosses(h).get(0);
        boss.setNoAi(true);
        boss.setHealth(1);
        // Those it called shoot over its shoulder.
        Mob minion = EntityType.SKELETON.create(level);
        minion.getPersistentData().putBoolean("QuintaMinion", true);
        check(!boss.hurt(boss.damageSources().arrow(new Arrow(level, minion), minion), 5), "it is hit by a friend");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        boss.hurt(p.damageSources().playerAttack(p), 1000);
        check(!boss.isAlive(), "it lives");
        same(1, lies(h, treasure), treasure + " on the ground");
        check(lies(h, Quinta.SOUL.get()) >= 8, "souls: " + lies(h, Quinta.SOUL.get()));
        sweep(h);
        h.useBlock(POS, p);
        same(0, bosses(h).size(), "who wakes up in an empty coffin");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void gravekeeperSleepsInACoffin(GameTestHelper h) {
        beaten(h, CoffinBlock.Sleeper.GRAVEKEEPER, Quinta.SCYTHE.get());
    }

    @GameTest(template = EMPTY)
    public static void countessSleepsInACoffin(GameTestHelper h) {
        beaten(h, CoffinBlock.Sleeper.COUNTESS, Quinta.CHALICE.get());
    }

    /** All of their tricks, a few times over, against somebody who does not fight back. */
    private static void fights(GameTestHelper h, CoffinBlock.Sleeper sleeper) {
        floor(h);
        coffin(h, POS, sleeper);
        ServerPlayer p = player(h);
        ServerLevel level = h.getLevel();
        level.addNewPlayer(p);
        h.useBlock(POS, p);
        BossEntity boss = bosses(h).get(0);
        Zombie victim = h.spawn(EntityType.ZOMBIE, new BlockPos(3, 2, 3));
        victim.setNoAi(true);
        victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        victim.setHealth(1000);
        victim.setTarget(boss);
        h.onEachTick(() -> {
            if (boss.getTarget() != victim) boss.setTarget(victim);
            p.setHealth(p.getMaxHealth());
            p.removeAllEffects();
        });
        h.runAfterDelay(300, () -> {
            check(boss.isAlive(), "it is gone");
            check(victim.getHealth() < 1000, "it does not fight");
            // Nobody left to fight: it goes back, and takes along who it called.
            level.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            victim.discard();
        });
        h.succeedWhen(() -> {
            check(h.getTick() > 300, "too early");
            check(boss.isRemoved(), "it stays awake");
            check(!level.getBlockState(h.absolutePos(POS)).getValue(CoffinBlock.OPEN), "the coffin stays open");
            same(0, level.getEntitiesOfClass(Mob.class, room(h), Entity::isAlive).size(), "who is left behind");
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 1200, batch = "gravekeeper")
    public static void gravekeeperFights(GameTestHelper h) {
        fights(h, CoffinBlock.Sleeper.GRAVEKEEPER);
    }

    @GameTest(template = EMPTY, timeoutTicks = 1200, batch = "countess")
    public static void countessFights(GameTestHelper h) {
        fights(h, CoffinBlock.Sleeper.COUNTESS);
    }

    @GameTest(template = EMPTY)
    public static void chaliceTurnsSoulsIntoHealth(GameTestHelper h) {
        ServerPlayer p = player(h);
        ItemStack chalice = new ItemStack(Quinta.CHALICE.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, chalice);
        p.setHealth(5);
        check(!chalice.use(h.getLevel(), p, InteractionHand.MAIN_HAND).getResult().consumesAction(), "it works without a soul");
        p.getInventory().add(new ItemStack(Quinta.SOUL.get(), 2));
        check(chalice.use(h.getLevel(), p, InteractionHand.MAIN_HAND).getResult().consumesAction(), "it does not work");
        chalice.finishUsingItem(h.getLevel(), p);
        same(13, (long) p.getHealth(), "health");
        same(1, p.getInventory().countItem(Quinta.SOUL.get()), "souls that are left");
        check(p.getCooldowns().isOnCooldown(chalice.getItem()), "it never empties");
        h.succeed();
    }

    /** The buildings are there, with a coffin and treasure in them, and the game can put them somewhere. */
    @GameTest(template = EMPTY)
    public static void theDeadHaveTheirPlaces(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (var place : Map.of("forgotten_crypt", CoffinBlock.Sleeper.GRAVEKEEPER, "blood_chapel", CoffinBlock.Sleeper.COUNTESS).entrySet()) {
            ResourceLocation id = Quinta.id(place.getKey());
            check(structures.containsKey(id), id + " is not known");
            check(structures.get(id).biomes().size() > 10, id + " has no home");
            var template = level.getStructureManager().get(id).orElseThrow();
            var settings = new StructurePlaceSettings();
            var coffins = template.filterBlocks(BlockPos.ZERO, settings, Quinta.COFFIN.get());
            same(2, coffins.size(), "blocks of coffin in " + id);
            check(coffins.stream().allMatch(block -> block.state().getValue(CoffinBlock.SLEEPER) == place.getValue()), "the wrong one sleeps in " + id);
            var chests = template.filterBlocks(BlockPos.ZERO, settings, Blocks.CHEST);
            same(2, chests.size(), "chests in " + id);
            for (var chest : chests) loot(h, new ResourceLocation(chest.nbt().getString("LootTable")));
        }
        for (String name : List.of("gravekeeper", "blood_countess", "nosferatu")) loot(h, Quinta.id("entities/" + name));
        h.succeed();
    }

    private static void loot(GameTestHelper h, ResourceLocation id) {
        check(h.getLevel().getServer().getLootData().getElement(LootDataType.TABLE, id) != null, "there is no " + id);
        check(h.getLevel().getServer().getLootData().getLootTable(id) != LootTable.EMPTY, id + " is empty");
    }

    // ---- the trader ----

    @GameTest(template = EMPTY)
    public static void nightTraderSellsForQuint(GameTestHelper h) {
        floor(h);
        ServerPlayer p = player(h);
        NightTraderEntity trader = h.spawn(Quinta.TRADER.get(), new BlockPos(3, 2, 3));
        trader.setNoAi(true);
        trader.pack(h.getLevel());
        // What was in the bag stays in the bag.
        CompoundTag tag = new CompoundTag();
        trader.addAdditionalSaveData(tag);
        int full = 0;
        for (int i = 0; i < trader.goods().getSlots(); i++) {
            ItemStack stack = trader.goods().getStackInSlot(i);
            if (stack.isEmpty()) continue;
            full++;
            check(trader.price(i) > 0, stack + " is free");
            check(trader.price(i) >= Values.of(stack.getItem()) * 2, stack + " is a bargain for " + trader.price(i));
        }
        check(full >= 8, "only " + full + " things in the bag");
        NightTraderEntity again = Quinta.TRADER.get().create(h.getLevel());
        again.readAdditionalSaveData(tag);
        int souls = -1;
        for (int i = 0; i < trader.goods().getSlots(); i++) {
            check(ItemStack.matches(trader.goods().getStackInSlot(i), again.goods().getStackInSlot(i)) && trader.price(i) == again.price(i), "slot " + i + " is forgotten");
            if (trader.goods().getStackInSlot(i).is(Quinta.SOUL.get())) souls = i;
        }
        long price = trader.price(souls);
        int stock = trader.goods().getStackInSlot(souls).getCount();
        Wallet.of(p).set(p, price * 2 + 1);
        check(p.interactOn(trader, InteractionHand.MAIN_HAND).consumesAction() && p.containerMenu instanceof StallMenu, "no menu opens");
        StallMenu menu = (StallMenu) p.containerMenu;
        menu.clicked(souls, 0, ClickType.PICKUP, p);
        same(price + 1, Wallet.of(p).balance(), "balance after one");
        for (int i = 0; i < 3; i++) menu.clicked(souls, 0, ClickType.QUICK_MOVE, p);
        same(1, Wallet.of(p).balance(), "balance after all of it");
        same(2, p.getInventory().countItem(Quinta.SOUL.get()) + (menu.getCarried().is(Quinta.SOUL.get()) ? menu.getCarried().getCount() : 0), "souls");
        same(stock - 2, trader.goods().getStackInSlot(souls).getCount(), "souls in the bag");
        check(!menu.clickMenuButton(p, 0), "a customer has buttons");
        // One blow and it is over.
        p.attack(trader);
        check(trader.isRemoved(), "the trader stays");
        check(!menu.stillValid(p), "the menu stays open");
        same(0, h.getLevel().getEntitiesOfClass(ItemEntity.class, room(h)).size(), "things on the ground");
        h.succeed();
    }

    // ---- the Blood Moon ----

    @GameTest(template = EMPTY, timeoutTicks = 400, batch = "red_night")
    public static void redMoonMakesMonstersStronger(GameTestHelper h) {
        floor(h);
        ServerLevel level = h.getLevel();
        long before = level.getDayTime();
        level.setDayTime(NIGHT - 24_000);
        ServerPlayer p = player(h);
        level.addNewPlayer(p);
        double usual = sent(h);
        Skies.of(level).callRedMoon(level);
        check(Skies.isRed(level), "it is not red");
        double more = sent(h);
        check(usual == 20 && more == 26, "health of a zombie: " + usual + " and under a red moon " + more);
        coffin(h, POS, CoffinBlock.Sleeper.COUNTESS);
        BlockPos place = h.absolutePos(POS);
        BlockState open = level.getBlockState(place).setValue(CoffinBlock.OPEN, true);
        level.setBlock(place, open, Block.UPDATE_CLIENTS);
        open.randomTick(level, place, level.random);
        check(!level.getBlockState(place).getValue(CoffinBlock.OPEN), "the dead do not come home");
        // Kill something, live until the morning, and get paid.
        long start = Wallet.of(p).balance();
        h.runAfterDelay(5, () -> {
            for (int i = 0; i < 3; i++) souls(h, p, new ItemStack(Items.IRON_SWORD), null);
            level.setDayTime(NIGHT - 24_000 + 5_500);
        });
        h.runAfterDelay(12, () -> {
            check(!Skies.isRed(level), "it is red in the morning");
            same(300, Wallet.of(p).balance() - start, "Quint for three monsters");
            level.setDayTime(before);
            level.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            level.getEntitiesOfClass(Mob.class, new AABB(place).inflate(80)).forEach(Entity::discard);
            h.succeed();
        });
    }

    /** The health of a zombie that the game itself sends. */
    private static double sent(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Zombie zombie = EntityType.ZOMBIE.create(level);
        zombie.moveTo(h.absolutePos(new BlockPos(1, 2, 1)), 0, 0);
        ForgeEventFactory.onFinalizeSpawn(zombie, level, level.getCurrentDifficultyAt(zombie.blockPosition()), MobSpawnType.NATURAL, null, null);
        zombie.getAttribute(Attributes.MAX_HEALTH).removeModifiers();
        level.addFreshEntity(zombie);
        double health = zombie.getMaxHealth();
        zombie.discard();
        return health;
    }

    // ---- lenses, vessels and souls ----

    /** Quint per second high above the test, where the sky is open. */
    private static long rate(GameTestHelper h, Lens lens) {
        BlockState state = Quinta.COLLECTOR_5.get().defaultBlockState().setValue(CollectorBlock.LENS, lens);
        h.getLevel().setBlockAndUpdate(high(h), state);
        return ((CollectorBlock) state.getBlock()).rate(h.getLevel(), high(h));
    }

    private static BlockPos high(GameTestHelper h) {
        return h.absolutePos(POS).atY(250);
    }

    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "lenses")
    public static void lensesChangeTheLight(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        long before = level.getDayTime();
        level.setWeatherParameters(12_000, 0, false, false);
        level.setDayTime(NOON);
        h.startSequence().thenWaitUntil(() -> check(level.getSkyDarken() == 0 && level.canSeeSky(high(h).above()), "there is no sun yet")).thenExecute(() -> {
            same(1000, rate(h, Lens.NONE), "by day");
            same(2000, rate(h, Lens.SUN), "with a sun lens by day");
            same(500, rate(h, Lens.MOON), "with a moon lens by day");
            level.setDayTime(NIGHT);
        }).thenWaitUntil(() -> check(level.getSkyDarken() > 8, "it is not night yet")).thenExecute(() -> {
            long usual = rate(h, Lens.NONE);
            check(usual < 300, "at night " + usual);
            same(usual, rate(h, Lens.SUN), "with a sun lens at night");
            same(2000, rate(h, Lens.MOON), "with a moon lens at night");
            level.setBlockAndUpdate(high(h).above(), Blocks.STONE.defaultBlockState());
            same(0, rate(h, Lens.MOON), "with a moon lens under a stone");
            level.setDayTime(before);
            level.setBlockAndUpdate(high(h).above(), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(high(h), Blocks.AIR.defaultBlockState());
        }).thenSucceed();
    }

    @GameTest(template = EMPTY)
    public static void lensesGoInAndOut(GameTestHelper h) {
        h.setBlock(POS, Quinta.COLLECTOR.get());
        ServerPlayer p = player(h);
        Item sun = Quinta.LENSES.get(Lens.SUN).get(), far = Quinta.LENSES.get(Lens.FAR).get();
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(sun, 2));
        h.useBlock(POS, p);
        check(h.getBlockState(POS).getValue(CollectorBlock.LENS) == Lens.SUN, "no lens in it");
        same(1, p.getInventory().countItem(sun), "sun lenses left");
        h.useBlock(POS, p);
        check(h.getBlockState(POS).getValue(CollectorBlock.LENS) == Lens.NONE, "it stays in");
        same(2, p.getInventory().countItem(sun), "sun lenses back");
        h.useBlock(POS, p);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(far));
        h.useBlock(POS, p);
        check(h.getBlockState(POS).getValue(CollectorBlock.LENS) == Lens.FAR, "they do not change places");
        same(1, p.getInventory().countItem(sun), "sun lenses after the change");
        same(0, p.getInventory().countItem(far), "far lenses after the change");
        h.getLevel().destroyBlock(h.absolutePos(POS), true);
        same(1, lies(h, far), "lenses that fall out");
        h.succeed();
    }

    /** In these tests a collector reaches two blocks, so four with the lens. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void farLensReachesFurther(GameTestHelper h) {
        BlockPos near = new BlockPos(0, 2, 0), away = new BlockPos(4, 2, 0);
        h.setBlock(near, Quinta.COLLECTOR_3.get());
        h.setBlock(near.above(), Blocks.TORCH);
        h.setBlock(away, Quinta.VESSEL.get());
        VesselBlockEntity vessel = (VesselBlockEntity) h.getBlockEntity(away);
        h.runAfterDelay(50, () -> {
            same(0, vessel.stored(), "Quint without a lens");
            h.setBlock(near, h.getBlockState(near).setValue(CollectorBlock.LENS, Lens.FAR));
        });
        h.runAfterDelay(100, () -> {
            check(vessel.stored() > 0, "it does not reach that far");
            h.succeed();
        });
    }

    /** First come those who need it, then the vessel. And from there it goes on to who the collector cannot reach. */
    @GameTest(template = EMPTY, timeoutTicks = 300)
    public static void vesselKeepsWhatIsLeft(GameTestHelper h) {
        BlockPos source = new BlockPos(0, 2, 0), middle = new BlockPos(2, 2, 0), end = new BlockPos(4, 2, 0);
        h.setBlock(middle, Quinta.VESSEL.get());
        h.setBlock(new BlockPos(2, 2, 2), Quinta.VESSEL.get());
        h.setBlock(end, Quinta.CONDENSER.get());
        VesselBlockEntity vessel = (VesselBlockEntity) h.getBlockEntity(middle), other = (VesselBlockEntity) h.getBlockEntity(new BlockPos(2, 2, 2));
        same(5000, vessel.accept(5000), "Quint that fits");
        CondenserBlockEntity condenser = ironMaker(h, end);
        ServerPlayer p = player(h);
        h.runAfterDelay(60, () -> {
            check(vessel.stored() < 5000, "it gives nothing away");
            same(0, other.stored(), "Quint in the other vessel");
            check(ready(condenser) > 0, "the condenser gets nothing");
            h.setBlock(end, Blocks.AIR);
            vessel.accept(1_000_000_000);
            same(1_000_000, vessel.stored(), "Quint in a full vessel");
            same(4, h.getBlockState(middle).getValue(VesselBlock.FILLED), "how full it looks");
            same(15, h.getBlockState(middle).getAnalogOutputSignal(h.getLevel(), h.absolutePos(middle)), "signal");
            p.setShiftKeyDown(true);
            h.useBlock(middle, p);
            same(1_000_000, Wallet.of(p).balance(), "Quint that comes out");
            same(0, vessel.stored(), "Quint that stays");
            same(0, h.getBlockState(middle).getValue(VesselBlock.FILLED), "how full it looks when it is empty");
            h.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public static void soulCollectorCatchesSouls(GameTestHelper h) {
        h.setBlock(POS, Quinta.SOUL_COLLECTOR.get());
        SoulCollectorBlockEntity collector = (SoulCollectorBlockEntity) h.getBlockEntity(POS);
        ServerPlayer p = player(h);
        for (int i = 0; i < 20; i++) die(h, EntityType.ZOMBIE);
        same(0, collector.souls(), "souls without Quint");
        same(5000, collector.accept(1_000_000), "Quint that fits");
        check(h.getBlockState(POS).getValue(SoulCollectorBlock.LIT), "it does not burn");
        for (int i = 0; i < 40; i++) die(h, EntityType.COW);
        same(0, collector.souls(), "souls of cows");
        for (int i = 0; i < 200; i++) {
            collector.accept(250);
            die(h, EntityType.ZOMBIE);
        }
        int caught = collector.souls();
        check(caught >= 25 && caught <= 64, "caught " + caught + " of 200");
        // Those who die by a dagger leave their soul on the ground, and nothing for the cage.
        same(1, souls(h, p, new ItemStack(Quinta.DAGGER.get()), null), "souls on the ground");
        same(caught, collector.souls(), "souls after the dagger");
        // Hoppers take out, and cannot put in.
        var side = collector.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.DOWN).orElseThrow(IllegalStateException::new);
        same(5, side.extractItem(0, 5, false).getCount(), "souls for a hopper");
        same(3, side.insertItem(0, new ItemStack(Quinta.SOUL.get(), 3), false).getCount(), "souls that a hopper keeps");
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.useBlock(POS, p);
        same(caught - 5, p.getInventory().countItem(Quinta.SOUL.get()), "souls taken out");
        same(0, collector.souls(), "souls left");
        h.succeed();
    }

    private static void die(GameTestHelper h, EntityType<? extends Mob> kind) {
        LivingEntity mob = h.spawn(kind, new BlockPos(3, 3, 3));
        mob.hurt(mob.damageSources().fall(), 1000);
        mob.discard();
        sweep(h);
    }

    /** Nothing new without its words. */
    @GameTest(template = EMPTY)
    public static void everybodyHasAName(GameTestHelper h) throws java.io.IOException {
        var words = words();
        for (var type : ForgeRegistries.ENTITY_TYPES) {
            if (ForgeRegistries.ENTITY_TYPES.getKey(type).getNamespace().equals(Quinta.ID)) {
                check(words.has(type.getDescriptionId()), "no name for " + type.getDescriptionId());
            }
        }
        check(words.has(Quinta.SOUL_REAPER.get().getDescriptionId()), "no name for the enchantment");
        check(words.has(Quinta.COFFIN.get().getDescriptionId()), "no name for the coffin");
        h.succeed();
    }
}
