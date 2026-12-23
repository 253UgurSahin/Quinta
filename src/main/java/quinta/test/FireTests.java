package quinta.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import quinta.*;

import java.util.List;

import static quinta.test.QuintaTests.*;

/** What burns Quint: the two candles and the Alchemist's Furnace. */
@GameTestHolder(Quinta.ID)
@PrefixGameTestTemplate(false)
public class FireTests {
    static MagicCandleBlockEntity candle(GameTestHelper h, BlockPos pos, Block block) {
        h.setBlock(pos, block);
        return (MagicCandleBlockEntity) h.getBlockEntity(pos);
    }

    // ---- both candles ----

    @GameTest(template = EMPTY)
    public static void candleTakesAnHourAtATime(GameTestHelper h) {
        MagicCandleBlockEntity candle = candle(h, POS, Quinta.WARD_CANDLE.get());
        ServerPlayer p = player(h);
        Wallet w = Wallet.of(p);
        // Without Quint it does not burn.
        h.useBlock(POS, p);
        h.assertBlockProperty(POS, MagicCandleBlock.LIT, false);
        w.set(p, 100_000);
        h.useBlock(POS, p);
        h.assertBlockProperty(POS, MagicCandleBlock.LIT, true);
        same(3600, candle.stored(), "after one click");
        same(96_400, w.balance(), "balance after one click");
        for (int i = 0; i < 12; i++) h.useBlock(POS, p);
        same(36_000, candle.stored(), "after thirteen clicks");
        same(64_000, w.balance(), "balance after thirteen clicks");
        // Sneaking puts it out and gives everything back.
        p.setShiftKeyDown(true);
        h.useBlock(POS, p);
        h.assertBlockProperty(POS, MagicCandleBlock.LIT, false);
        same(100_000, w.balance(), "balance after putting it out");
        same(0, candle.stored(), "left in the candle");
        h.useBlock(POS, p);
        same(100_000, w.balance(), "balance after putting it out twice");
        // Someone with less gives what they have.
        p.setShiftKeyDown(false);
        w.set(p, 50);
        h.useBlock(POS, p);
        same(50, candle.stored(), "from someone with 50 Quint");
        same(0, w.balance(), "balance of someone who had 50 Quint");
        // Breaking it pays back too.
        check(p.gameMode.destroyBlock(h.absolutePos(POS)), "cannot be broken");
        same(50, w.balance(), "balance after breaking it");
        h.succeed();
    }

    /** One crop costs 16, so 15 Quint are of no use and stay with the player. */
    @GameTest(template = EMPTY)
    public static void candleDoesNotTakeWhatIsNotEnough(GameTestHelper h) {
        MagicCandleBlockEntity candle = candle(h, POS, Quinta.HARVEST_CANDLE.get());
        ServerPlayer p = player(h);
        Wallet.of(p).set(p, 15);
        h.useBlock(POS, p);
        h.assertBlockProperty(POS, MagicCandleBlock.LIT, false);
        same(0, candle.stored(), "in the candle");
        same(15, Wallet.of(p).balance(), "balance");
        Wallet.of(p).set(p, 16);
        h.useBlock(POS, p);
        h.assertBlockProperty(POS, MagicCandleBlock.LIT, true);
        same(16, candle.stored(), "in the candle with just enough");
        h.succeed();
    }

    /** It burns for as long as was paid for, goes out by itself and lights again when a collector brings Quint. */
    @GameTest(template = EMPTY, timeoutTicks = 400)
    public static void candleGoesOutAndLightsAgain(GameTestHelper h) {
        MagicCandleBlockEntity candle = candle(h, POS, Quinta.WARD_CANDLE.get());
        ServerPlayer p = player(h);
        Wallet.of(p).set(p, 3);
        h.useBlock(POS, p);
        h.runAfterDelay(39, () -> h.assertBlockProperty(POS, MagicCandleBlock.LIT, true));
        h.runAfterDelay(90, () -> {
            h.assertBlockProperty(POS, MagicCandleBlock.LIT, false);
            same(0, candle.stored(), "left in the candle");
            h.setBlock(POS.east(), Quinta.COLLECTOR_4.get());
            h.setBlock(POS.east().above(), Blocks.TORCH);
        });
        h.runAfterDelay(180, () -> {
            h.assertBlockProperty(POS, MagicCandleBlock.LIT, true);
            long stored = candle.stored();
            // Enough for ten minutes, and the rest stays with the collector.
            check(stored > 590 && stored <= 600, "a collector put in " + stored);
            check(((CollectorBlockEntity) h.getBlockEntity(POS.east())).stored() > 500, "nothing left in the collector");
            // Whoever puts it out wants it to stay out.
            p.setShiftKeyDown(true);
            h.useBlock(POS, p);
        });
        h.runAfterDelay(260, () -> {
            h.assertBlockProperty(POS, MagicCandleBlock.LIT, false);
            same(0, candle.stored(), "in a candle that was put out");
            h.succeed();
        });
    }

    /** Neither water nor a piston takes a candle away with the Quint that is in it. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void candlesStayWhereTheyAre(GameTestHelper h) {
        BlockPos wet = new BlockPos(1, 2, 1), pushed = new BlockPos(3, 2, 3);
        MagicCandleBlockEntity first = candle(h, wet, Quinta.WARD_CANDLE.get()), second = candle(h, pushed, Quinta.HARVEST_CANDLE.get());
        ServerPlayer p = player(h);
        Wallet.of(p).set(p, 100_000);
        h.useBlock(wet, p);
        h.useBlock(pushed, p);
        h.setBlock(new BlockPos(3, 3, 1), Quinta.BOTTLE.get());
        h.setBlock(new BlockPos(1, 3, 1), Blocks.WATER);
        h.setBlock(pushed.north(), Blocks.PISTON.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.SOUTH));
        h.setBlock(pushed.north().east(), Blocks.REDSTONE_BLOCK);
        h.runAfterDelay(40, () -> {
            check(h.getBlockEntity(wet) == first && first.stored() > 0, "washed away");
            check(h.getBlockEntity(pushed) == second && second.stored() > 0, "pushed away");
            h.assertBlockPresent(Quinta.BOTTLE.get(), new BlockPos(3, 3, 1));
            for (Direction side : Direction.Plane.HORIZONTAL) h.setBlock(wet.above().relative(side), Blocks.AIR);
            h.setBlock(wet.above(), Blocks.AIR);
            // It would go on burning, and keep monsters away from the tests that come later.
            h.setBlock(wet, Blocks.AIR);
            h.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public static void candlesAreSaved(GameTestHelper h) {
        ServerPlayer p = player(h);
        Wallet.of(p).set(p, 1_000_000);
        for (Block block : List.of(Quinta.WARD_CANDLE.get(), Quinta.HARVEST_CANDLE.get())) {
            MagicCandleBlockEntity candle = candle(h, POS, block);
            h.useBlock(POS, p);
            MagicCandleBlockEntity copy = (MagicCandleBlockEntity) ((MagicCandleBlock) block).newBlockEntity(candle.getBlockPos(), candle.getBlockState());
            copy.load(candle.saveWithoutMetadata());
            same(candle.stored(), copy.stored(), "saved in a " + block);
            check(candle.stored() > 0 && copy.saveWithoutMetadata().equals(candle.saveWithoutMetadata()), "not the same after loading");
        }
        h.succeed();
    }

    // ---- the Ward Candle ----

    /** How many monsters appear in the dark room around POS. They are taken away again. */
    private static int monstersAppear(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(POS);
        int[] count = {0};
        AABB room = new AABB(at).inflate(1.5, 1, 1.5);
        for (int i = 0; i < 1500; i++) {
            NaturalSpawner.spawnCategoryForPosition(MobCategory.MONSTER, level, level.getChunk(at), at, (type, pos, chunk) -> true,
                    (mob, chunk) -> {
                        if (room.contains(mob.position())) count[0]++;
                        mob.discard();
                    });
        }
        return count[0];
    }

    /** The real thing: the game tries to put monsters in a dark room, with and without a candle burning outside of it. */
    @GameTest(template = EMPTY, batch = "ward", timeoutTicks = 3000)
    public static void wardCandleKeepsMonstersAway(GameTestHelper h) {
        BlockPos roof = new BlockPos(2, 5, 2);
        ServerLevel level = h.getLevel();
        ServerPlayer p = player(h);
        Wallet.of(p).set(p, 100);
        // Monsters appear out of sight of the player and of the place where the world begins. That goes up and not aside,
        // or the game would load another part of the world, and meanwhile light has to wait.
        BlockPos spawn = level.getSharedSpawnPos();
        level.setDefaultSpawnPos(spawn.above(100), 0);
        p.moveTo(p.getX(), p.getY() + 40, p.getZ());
        level.addNewPlayer(p);
        // The tests stand deep in the ground of a new world. If that is the Deep Dark, no monsters appear at all.
        BlockPos at = h.absolutePos(POS);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack(),
                "fillbiome %d %d %d %d %d %d plains".formatted(at.getX() - 12, at.getY() - 4, at.getZ() - 12,
                        at.getX() + 12, at.getY() + 12, at.getZ() + 12));
        check(level.getBiome(at).is(Biomes.PLAINS), "monsters may not like " + level.getBiome(at));
        // Light comes and goes a little later than the blocks. So see a lamp light up first, or the darkness could be an old one.
        h.setBlock(POS, Blocks.SEA_LANTERN);
        h.startSequence().thenWaitUntil(() -> same(15, level.getBrightness(LightLayer.BLOCK, h.absolutePos(POS)), "light of the lamp")).thenExecute(() -> {
            for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 4, 4, 4)) {
                boolean inside = pos.getX() % 4 != 0 && pos.getZ() % 4 != 0 && (pos.getY() == 2 || pos.getY() == 3);
                h.setBlock(pos, inside ? Blocks.AIR : Blocks.STONE);
            }
            candle(h, roof, Quinta.WARD_CANDLE.get());
        }).thenWaitUntil(() -> same(0, level.getMaxLocalRawBrightness(h.absolutePos(POS)), "light in the room")).thenExecute(() -> {
            check(!isCancelled(h, EntityType.ZOMBIE, MobSpawnType.NATURAL), "another Ward Candle burns near this test");
            int before = monstersAppear(h);
            check(before > 20, "only " + before + " monsters without a candle, so this test says nothing");
            h.useBlock(roof, p);
        }).thenIdle(30).thenExecute(() -> {
            same(0, monstersAppear(h), "monsters near a burning candle");
            // Phantoms and patrols do not ask for a place first. What the player asked for still comes.
            check(isCancelled(h, EntityType.PHANTOM, MobSpawnType.NATURAL), "a phantom came through");
            check(isCancelled(h, EntityType.PILLAGER, MobSpawnType.PATROL), "a patrol came through");
            for (MobSpawnType type : List.of(MobSpawnType.SPAWNER, MobSpawnType.EVENT, MobSpawnType.SPAWN_EGG, MobSpawnType.COMMAND,
                    MobSpawnType.MOB_SUMMONED, MobSpawnType.REINFORCEMENT, MobSpawnType.CONVERSION)) {
                check(!isCancelled(h, EntityType.ZOMBIE, type), "no zombie from " + type);
            }
            for (EntityType<? extends Mob> animal : List.of(EntityType.COW, EntityType.BAT, EntityType.IRON_GOLEM, EntityType.VILLAGER)) {
                check(!isCancelled(h, animal, MobSpawnType.NATURAL), "kept away: " + animal);
            }
            p.setShiftKeyDown(true);
            h.useBlock(roof, p);
            check(monstersAppear(h) > 20, "still no monsters after it was put out");
            // Taking it away counts at once too, and one that burns up as soon as it is out.
            p.setShiftKeyDown(false);
            h.useBlock(roof, p);
        }).thenIdle(30).thenExecute(() -> {
            same(0, monstersAppear(h), "monsters near the candle that was lit again");
            check(p.gameMode.destroyBlock(h.absolutePos(roof)), "cannot be broken");
            check(monstersAppear(h) > 20, "still no monsters after it was broken");
            level.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            level.setDefaultSpawnPos(spawn, 0);
        }).thenSucceed();
    }

    private static boolean isCancelled(GameTestHelper h, EntityType<? extends Mob> type, MobSpawnType why) {
        ServerLevel level = h.getLevel();
        Mob mob = type.create(level);
        BlockPos at = h.absolutePos(POS);
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        ForgeEventFactory.onFinalizeSpawn(mob, level, level.getCurrentDifficultyAt(at), why, null, null);
        return mob.isSpawnCancelled();
    }

    /** The range is a cube of 24 blocks to every side. */
    @GameTest(template = EMPTY, batch = "ward_range", timeoutTicks = 100)
    public static void wardCandleReachesAsFarAsItSays(GameTestHelper h) {
        candle(h, POS, Quinta.WARD_CANDLE.get());
        ServerPlayer p = player(h);
        Wallet.of(p).set(p, 100);
        h.useBlock(POS, p);
        same(24, Settings.wardRange(), "range");
        h.runAfterDelay(25, () -> {
            ServerLevel level = h.getLevel();
            BlockPos at = h.absolutePos(POS);
            int[][] places = {{24, 0, 0}, {-24, 24, 24}, {0, -24, 0}, {25, 0, 0}, {0, 25, 0}, {0, 0, -25}};
            for (int[] place : places) {
                Mob zombie = EntityType.ZOMBIE.create(level);
                zombie.moveTo(at.getX() + place[0] + 0.5, at.getY() + place[1], at.getZ() + place[2] + 0.5);
                boolean near = Math.max(Math.abs(place[0]), Math.max(Math.abs(place[1]), Math.abs(place[2]))) <= 24;
                ForgeEventFactory.onFinalizeSpawn(zombie, level, level.getCurrentDifficultyAt(at), MobSpawnType.NATURAL, null, null);
                check(zombie.isSpawnCancelled() == near, "wrong at " + place[0] + ", " + place[1] + ", " + place[2]);
            }
            h.setBlock(POS, Blocks.AIR);
            h.succeed();
        });
    }

    // ---- the Harvest Candle ----

    @GameTest(template = EMPTY, timeoutTicks = 700)
    public static void harvestCandleHelpsCrops(GameTestHelper h) {
        MagicCandleBlockEntity candle = candle(h, POS, Quinta.HARVEST_CANDLE.get());
        BlockPos wheat = new BlockPos(0, 2, 0);
        h.setBlock(wheat.below(), Blocks.FARMLAND);
        h.setBlock(wheat, Blocks.WHEAT);
        ServerPlayer p = player(h);
        Wallet.of(p).set(p, 160);
        h.useBlock(POS, p);
        same(160, candle.stored(), "in the candle");
        h.succeedWhen(() -> {
            h.assertBlockProperty(wheat, CropBlock.AGE, 7);
            long used = 160 - candle.stored();
            // Bone meal grows wheat two to five steps at a time.
            check(used % 16 == 0 && used >= 32 && used <= 64, "burnt " + used);
        });
    }

    /** It helps what people farm. Grass, saplings and what is ready to harvest stay as they are, and cost nothing. */
    @GameTest(template = EMPTY, timeoutTicks = 400)
    public static void harvestCandleLeavesTheRestAlone(GameTestHelper h) {
        MagicCandleBlockEntity candle = candle(h, POS, Quinta.HARVEST_CANDLE.get());
        BlockPos ripe = new BlockPos(0, 2, 0), sapling = new BlockPos(4, 2, 0), grass = new BlockPos(4, 1, 4);
        h.setBlock(ripe.below(), Blocks.FARMLAND);
        h.setBlock(ripe, ((CropBlock) Blocks.CARROTS).getStateForAge(7));
        h.setBlock(sapling.below(), Blocks.DIRT);
        h.setBlock(sapling, Blocks.OAK_SAPLING);
        h.setBlock(grass, Blocks.GRASS_BLOCK);
        ServerPlayer p = player(h);
        Wallet.of(p).set(p, 160);
        h.useBlock(POS, p);
        h.runAfterDelay(320, () -> {
            same(160, candle.stored(), "in the candle");
            h.assertBlockPresent(Blocks.OAK_SAPLING, sapling);
            h.assertBlockProperty(sapling, SaplingBlock.STAGE, 0);
            // Water from a cave next to the test may flow in, but nothing should grow.
            check(!(h.getBlockState(grass.above()).getBlock() instanceof BushBlock), "grass grew: " + h.getBlockState(grass.above()));
            h.succeed();
        });
    }

    /** Berries and cocoa are not in the game's own list of crops. */
    @GameTest(template = EMPTY, timeoutTicks = 400)
    public static void harvestCandleHelpsBerriesAndCocoa(GameTestHelper h) {
        candle(h, POS, Quinta.HARVEST_CANDLE.get());
        BlockPos berries = new BlockPos(0, 2, 0), cocoa = new BlockPos(4, 2, 1);
        h.setBlock(berries.below(), Blocks.GRASS_BLOCK);
        h.setBlock(berries, Blocks.SWEET_BERRY_BUSH);
        h.setBlock(cocoa.south(), Blocks.JUNGLE_LOG);
        h.setBlock(cocoa, Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.FACING, Direction.SOUTH));
        ServerPlayer p = player(h);
        Wallet.of(p).set(p, 160);
        h.useBlock(POS, p);
        h.runAfterDelay(330, () -> {
            check(h.getBlockState(berries).getValue(SweetBerryBushBlock.AGE) + h.getBlockState(cocoa).getValue(CocoaBlock.AGE) >= 3,
                    "berries and cocoa did not grow in three turns");
            h.succeed();
        });
    }

    // ---- the Alchemist's Furnace ----

    static SmelterBlockEntity furnace(GameTestHelper h, BlockPos pos) {
        h.setBlock(pos, Quinta.SMELTER.get());
        return (SmelterBlockEntity) h.getBlockEntity(pos);
    }

    /** All experience that lies around POS. Now and then the game makes one orb out of two, which then counts twice. */
    private static int experience(GameTestHelper h) {
        int total = 0;
        for (ExperienceOrb orb : h.getLevel().getEntitiesOfClass(ExperienceOrb.class, new AABB(h.absolutePos(POS)).inflate(3))) {
            CompoundTag tag = new CompoundTag();
            orb.addAdditionalSaveData(tag);
            total += tag.getShort("Value") * tag.getInt("Count");
        }
        return total;
    }

    /** Twice as fast as an ordinary furnace, for the price of the coal that would take. */
    @GameTest(template = EMPTY, timeoutTicks = 500)
    public static void furnaceSmeltsWithQuint(GameTestHelper h) {
        SmelterBlockEntity furnace = furnace(h, POS);
        ServerPlayer p = player(h);
        Wallet w = Wallet.of(p);
        same(Values.of(Items.COAL), SmelterBlockEntity.price(8), "price of eight items");
        w.set(p, 5000);
        h.useBlock(POS, p);
        SmelterMenu menu = (SmelterMenu) p.containerMenu;
        p.getInventory().setItem(9, new ItemStack(Items.RAW_IRON, 4));
        p.getInventory().setItem(10, new ItemStack(Items.COBBLESTONE, 2));
        p.getInventory().setItem(11, new ItemStack(Items.IRON_INGOT, 2));
        for (int i = 0; i < 3; i++) menu.clicked(SmelterBlockEntity.SLOTS + i, 0, ClickType.QUICK_MOVE, p);
        check(p.getInventory().getItem(9).isEmpty() && p.getInventory().getItem(10).isEmpty(), "did not take what can be smelted");
        same(2, p.getInventory().getItem(11).getCount(), "iron ingots that cannot be smelted");
        check(menu.clickMenuButton(p, SmelterMenu.POUR), "no button to pour");
        same(1024, furnace.stored(), "poured in");
        same(3976, w.balance(), "balance after pouring");
        h.runAfterDelay(95, () -> check(ready(furnace).isEmpty(), "done too early"));
        h.runAfterDelay(110, () -> {
            check(ready(furnace).is(Items.IRON_INGOT), "made " + ready(furnace));
            h.assertBlockProperty(POS, SmelterBlock.LIT, true);
            same(1024 - 16, furnace.stored(), "left after one item");
        });
        h.runAfterDelay(430, () -> {
            same(4, ready(furnace).getCount(), "iron made");
            same(1024 - 4 * 16, furnace.stored(), "left after the iron");
            // Clicking on what is ready gives the experience that an ordinary furnace would: 4 x 0.7.
            menu.clicked(SmelterBlockEntity.INPUTS, 0, ClickType.PICKUP, p);
            same(4, menu.getCarried().getCount(), "picked up");
            same(2, experience(h), "experience");
            check(menu.clickMenuButton(p, SmelterMenu.EMPTY), "no button to empty");
            same(0, furnace.stored(), "left after emptying");
            same(5000 - 4 * 16, w.balance(), "balance after emptying");
            h.succeed();
        });
    }

    private static ItemStack ready(SmelterBlockEntity furnace) {
        return furnace.items().getStackInSlot(SmelterBlockEntity.INPUTS);
    }

    /** Hoppers and pipes can fill it with what it can smelt and take out what is ready. Collectors feed it, chests take the rest. */
    @GameTest(template = EMPTY, timeoutTicks = 300)
    public static void furnaceWorksByItself(GameTestHelper h) {
        SmelterBlockEntity furnace = furnace(h, POS);
        IItemHandler pipe = furnace.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).resolve().orElseThrow();
        same(1, ItemHandlerHelper.insertItem(pipe, new ItemStack(Items.DIAMOND), false).getCount(), "diamonds refused");
        check(ItemHandlerHelper.insertItem(pipe, new ItemStack(Items.SAND, 70), false).isEmpty(), "refused sand");
        check(pipe.extractItem(0, 1, true).isEmpty(), "a pipe can take out what still has to be smelted");
        h.setBlock(POS.east(), Quinta.COLLECTOR_5.get());
        h.setBlock(POS.east().above(), Blocks.TORCH);
        h.setBlock(POS.west(), Blocks.BARREL);
        h.runAfterDelay(260, () -> {
            same(2, ((Container) h.getBlockEntity(POS.west())).countItem(Items.GLASS), "glass in the barrel");
            check(furnace.stored() > 900 && furnace.stored() <= 1024, "a collector put in " + furnace.stored());
            h.succeed();
        });
    }

    /** Without Quint nothing happens and nothing is lost. When the output is full it waits, and takes the next kind if that fits. */
    @GameTest(template = EMPTY, timeoutTicks = 500)
    public static void furnaceWaitsWithoutLosingAnything(GameTestHelper h) {
        BlockPos poor = new BlockPos(0, 2, 0), full = new BlockPos(4, 2, 4);
        SmelterBlockEntity first = furnace(h, poor), second = furnace(h, full);
        first.items().setStackInSlot(0, new ItemStack(Items.SAND, 2));
        second.items().setStackInSlot(0, new ItemStack(Items.SAND, 2));
        for (int slot = SmelterBlockEntity.INPUTS; slot < SmelterBlockEntity.SLOTS; slot++) {
            second.items().setStackInSlot(slot, new ItemStack(Items.STONE, 64));
        }
        second.accept(1000);
        h.runAfterDelay(150, () -> {
            h.assertBlockProperty(poor, SmelterBlock.LIT, false);
            same(2, first.items().getStackInSlot(0).getCount(), "sand without Quint");
            same(2, second.items().getStackInSlot(0).getCount(), "sand without room");
            same(1000, second.stored(), "Quint without room");
            // Stone does fit when there is one less.
            second.items().setStackInSlot(8, new ItemStack(Items.STONE, 63));
            second.items().setStackInSlot(3, new ItemStack(Items.COBBLESTONE, 2));
            first.accept(16);
        });
        h.runAfterDelay(290, () -> {
            same(1, first.items().getStackInSlot(0).getCount(), "sand after Quint for one");
            check(ready(first).is(Items.GLASS) && ready(first).getCount() == 1 && first.stored() == 0, "not one glass for 16 Quint");
            same(64, second.items().getStackInSlot(8).getCount(), "stone");
            same(1, second.items().getStackInSlot(3).getCount(), "cobblestone left");
            same(984, second.stored(), "Quint after one stone");
            h.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void furnaceIsSavedAndPaysBack(GameTestHelper h) {
        SmelterBlockEntity furnace = furnace(h, POS);
        furnace.items().setStackInSlot(1, new ItemStack(Items.BEEF, 5));
        furnace.accept(500);
        h.runAfterDelay(150, () -> {
            CompoundTag saved = furnace.saveWithoutMetadata();
            SmelterBlockEntity copy = new SmelterBlockEntity(furnace.getBlockPos(), furnace.getBlockState());
            copy.load(saved);
            check(copy.saveWithoutMetadata().equals(saved), "not the same after loading");
            same(4, copy.items().getStackInSlot(1).getCount(), "beef");
            check(ready(copy).is(Items.COOKED_BEEF), "no steak");
            check(saved.getDouble("Progress") > 0, "forgets how far it was");
            ServerPlayer p = player(h);
            check(p.gameMode.destroyBlock(h.absolutePos(POS)), "cannot be broken");
            same(484, Wallet.of(p).balance(), "balance after breaking it");
            h.assertItemEntityCountIs(Items.BEEF, POS, 2, 4);
            h.assertItemEntityCountIs(Items.COOKED_BEEF, POS, 2, 1);
            h.succeed();
        });
    }
}
