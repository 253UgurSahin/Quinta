package quinta.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandler;
import quinta.*;

import java.util.List;

import static quinta.test.QuintaTests.*;

/** The chests: room for a lot, things of their own, and a lock. */
@GameTestHolder(Quinta.ID)
@PrefixGameTestTemplate(false)
public class CofferTests {
    private static CofferBlockEntity chest(GameTestHelper h, BlockPos pos, Coffer kind, ServerPlayer owner) {
        Block block = Quinta.COFFERS.get(kind).get();
        h.setBlock(pos, block);
        if (owner != null) block.setPlacedBy(h.getLevel(), h.absolutePos(pos), h.getBlockState(pos), owner, new ItemStack(block));
        return (CofferBlockEntity) h.getBlockEntity(pos);
    }

    private static CofferMenu open(GameTestHelper h, BlockPos pos, ServerPlayer p) {
        h.useBlock(pos, p);
        check(p.containerMenu instanceof CofferMenu, p.getScoreboardName() + " cannot open the chest");
        return (CofferMenu) p.containerMenu;
    }

    private static int onTheGround(GameTestHelper h, net.minecraft.world.item.Item item) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(POS)).inflate(3), e -> e.getItem().is(item))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** Two chests of one kind have nothing to do with each other, unlike pouches and ender chests. */
    @GameTest(template = EMPTY)
    public static void everyChestHasItsOwnThings(GameTestHelper h) {
        ServerPlayer p = player(h);
        int[] slots = {36, 45, 54, 66, 78};
        for (Coffer kind : Coffer.values()) {
            BlockPos first = new BlockPos(0, 2, kind.ordinal()), second = new BlockPos(3, 2, kind.ordinal());
            CofferBlockEntity a = chest(h, first, kind, p), b = chest(h, second, kind, p);
            same(slots[kind.ordinal()], a.getContainerSize(), "slots of " + kind);
            CofferMenu menu = open(h, first, p);
            same(slots[kind.ordinal()] + 36, menu.slots.size(), "slots in the menu of " + kind);
            int last = kind.slots() - 1;
            menu.setCarried(new ItemStack(Items.DIAMOND, 5));
            menu.clicked(last, 0, ClickType.PICKUP, p);
            same(5, a.getItem(last).getCount(), "diamonds in the last slot of " + kind);
            check(b.isEmpty(), "they are in the other chest too: " + kind);
            // Shift-click, back and forth.
            menu.clicked(last, 0, ClickType.QUICK_MOVE, p);
            check(a.isEmpty() && p.getInventory().countItem(Items.DIAMOND) == 5, "not taken out of " + kind);
            for (int slot = kind.slots(); slot < menu.slots.size(); slot++) menu.clicked(slot, 0, ClickType.QUICK_MOVE, p);
            same(5, a.countItem(Items.DIAMOND), "diamonds put away in " + kind);
            same(0, p.getInventory().countItem(Items.DIAMOND), "diamonds left with the player");
            CofferBlockEntity copy = new CofferBlockEntity(a.getBlockPos(), a.getBlockState());
            copy.load(a.saveWithoutMetadata());
            check(copy.saveWithoutMetadata().equals(a.saveWithoutMetadata()) && copy.countItem(Items.DIAMOND) == 5, "not saved: " + kind);
            p.closeContainer();
        }
        h.succeed();
    }

    /** Stacks of the same thing become one, nothing gets lost, and things that differ stay apart. Guests can do it too. */
    @GameTest(template = EMPTY)
    public static void sortButtonPutsThingsTogether(GameTestHelper h) {
        ServerPlayer owner = player(h), guest = player(h);
        for (Coffer kind : Coffer.values()) {
            BlockPos pos = new BlockPos(0, 2, kind.ordinal());
            CofferBlockEntity chest = chest(h, pos, kind, owner);
            ItemStack named = new ItemStack(Items.STONE, 5);
            named.setHoverName(Component.literal("Pebble"));
            ItemStack worn = new ItemStack(Items.IRON_SWORD);
            worn.setDamageValue(7);
            ItemStack[] mess = {new ItemStack(Items.APPLE, 40), new ItemStack(Items.STONE, 20), ItemStack.EMPTY, new ItemStack(Items.APPLE, 40),
                    new ItemStack(Items.ENDER_PEARL, 10), named, new ItemStack(Items.IRON_SWORD), worn, new ItemStack(Items.STONE, 30), new ItemStack(Items.ENDER_PEARL, 10)};
            for (int i = 0; i < mess.length; i++) chest.setItem(kind.slots() - 1 - i * 3, mess[i]);
            CofferMenu menu = open(h, pos, guest);
            menu.setCarried(new ItemStack(Items.APPLE, 3));
            check(menu.clickMenuButton(guest, CofferMenu.SORT), "cannot be sorted: " + kind);
            List<String> found = java.util.stream.IntStream.range(0, kind.slots()).mapToObj(chest::getItem).filter(stack -> !stack.isEmpty())
                    .map(stack -> stack.getCount() + " " + stack.getItem() + (stack.hasCustomHoverName() ? " named" : "") + (stack.isDamaged() ? " worn" : "")).toList();
            check(found.size() == 8 && !chest.getItem(7).isEmpty(), "not at the front of " + kind + ": " + found);
            for (String stack : List.of("50 stone", "5 stone named", "64 apple", "16 apple", "16 ender_pearl", "4 ender_pearl", "1 iron_sword", "1 iron_sword worn")) {
                same(1, found.stream().filter(stack::equals).count(), stack + " in " + kind + " with " + found);
            }
            check(found.indexOf("16 apple") == found.indexOf("64 apple") + 1, "apples apart: " + found);
            same(3, menu.getCarried().getCount(), "apples in the hand");
            menu.setCarried(ItemStack.EMPTY);
            guest.closeContainer();
        }
        h.succeed();
    }

    /** Whoever breaks it finds everything on the ground, once. */
    @GameTest(template = EMPTY)
    public static void brokenChestDropsEverything(GameTestHelper h) {
        ServerPlayer p = player(h);
        CofferBlockEntity chest = chest(h, POS, Coffer.EMERALD, p);
        chest.setItem(0, new ItemStack(Items.APPLE, 30));
        chest.setItem(77, new ItemStack(Items.APPLE, 12));
        check(p.gameMode.destroyBlock(h.absolutePos(POS)), "cannot be broken");
        same(42, onTheGround(h, Items.APPLE), "apples on the ground");
        same(1, onTheGround(h, Quinta.COFFERS.get(Coffer.EMERALD).get().asItem()), "chests on the ground");
        h.succeed();
    }

    /** A locked chest is closed for others: for their hands, their tools, their hoppers and their explosions. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void lockKeepsOthersOut(GameTestHelper h) {
        ServerPlayer owner = player(h), thief = player(h);
        CofferBlockEntity chest = chest(h, POS, Coffer.IRON, owner);
        chest.setItem(0, new ItemStack(Items.GOLD_INGOT, 10));
        IItemHandler pipe = chest.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.DOWN).resolve().orElseThrow();
        CofferMenu theirs = open(h, POS, thief), mine = open(h, POS, owner);
        check(!theirs.isMine() && mine.isMine(), "whose chest is it");
        check(!theirs.clickMenuButton(thief, CofferMenu.TURN_KEY) && !chest.isLocked(), "a stranger locked it");
        same(10, pipe.extractItem(0, 64, true).getCount(), "gold for a hopper while it is open");
        check(theirs.stillValid(thief), "closed for a guest while it is not locked");

        check(mine.clickMenuButton(owner, CofferMenu.TURN_KEY) && chest.isLocked(), "the owner cannot lock it");
        check(h.getBlockEntity(POS) == chest && chest.getItem(0).getCount() == 10, "locking changed what is inside");
        mine.broadcastChanges();
        check(mine.isLocked(), "the menu does not show the lock");
        check(!theirs.stillValid(thief) && mine.stillValid(owner), "who can stay when it gets locked");
        thief.closeContainer();
        h.useBlock(POS, thief);
        check(thief.containerMenu == thief.inventoryMenu, "a stranger opened it");
        check(!thief.gameMode.destroyBlock(h.absolutePos(POS)), "a stranger broke it");
        same(0, (long) (h.getBlockState(POS).getDestroyProgress(thief, h.getLevel(), h.absolutePos(POS)) * 1000), "progress of a stranger");
        check(h.getBlockState(POS).getDestroyProgress(owner, h.getLevel(), h.absolutePos(POS)) > 0, "progress of the owner");
        check(pipe.extractItem(0, 64, false).isEmpty(), "a hopper took something out");
        check(pipe.insertItem(1, new ItemStack(Items.APPLE), false).isEmpty(), "a hopper cannot put anything in");
        BlockPos at = h.absolutePos(POS);
        h.getLevel().explode(null, at.getX() + 1.5, at.getY() + 0.5, at.getZ() + 0.5, 4, Level.ExplosionInteraction.TNT);
        check(h.getBlockEntity(POS) == chest && chest.getItem(0).getCount() == 10, "blown up");

        owner.closeContainer();
        check(open(h, POS, owner).clickMenuButton(owner, CofferMenu.TURN_KEY) && !chest.isLocked(), "cannot be unlocked");
        open(h, POS, thief);
        thief.closeContainer();
        check(thief.gameMode.destroyBlock(h.absolutePos(POS)), "cannot be broken after it was unlocked");
        h.succeed();
    }

    /** One that nobody put down, from a command for example, belongs to whoever locks it first. */
    @GameTest(template = EMPTY)
    public static void firstOneToLockItOwnsIt(GameTestHelper h) {
        ServerPlayer first = player(h), second = player(h);
        CofferBlockEntity chest = chest(h, POS, Coffer.COPPER, null);
        check(open(h, POS, first).clickMenuButton(first, CofferMenu.TURN_KEY) && chest.isLocked(), "cannot be locked");
        first.closeContainer();
        h.useBlock(POS, second);
        check(second.containerMenu == second.inventoryMenu, "somebody else opened it");
        CompoundTag tag = chest.getUpdateTag();
        check(tag.getUUID("Owner").equals(first.getUUID()) && !tag.contains("Items"), "what everybody gets to see: " + tag);
        h.succeed();
    }

    /** The Condenser fills it, a comparator can measure it, and a name from an anvil stays. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void chestWorksWithTheRest(GameTestHelper h) {
        ServerPlayer p = player(h);
        CofferBlockEntity chest = chest(h, POS.east(), Coffer.GOLDEN, p), locked = chest(h, POS.west(), Coffer.COPPER, p);
        open(h, POS.west(), p).clickMenuButton(p, CofferMenu.TURN_KEY);
        ironMaker(h, POS);
        for (int slot = 0; slot < chest.getContainerSize(); slot++) chest.setItem(slot, new ItemStack(Items.STONE, 64));
        same(15, h.getBlockState(POS.east()).getAnalogOutputSignal(h.getLevel(), h.absolutePos(POS.east())), "signal of a full chest");
        same(0, h.getBlockState(POS.west()).getAnalogOutputSignal(h.getLevel(), h.absolutePos(POS.west())), "signal of an empty chest");
        ItemStack named = new ItemStack(Quinta.COFFERS.get(Coffer.COPPER).get());
        named.setHoverName(Component.literal("Loot"));
        BlockPos other = new BlockPos(0, 2, 0);
        h.setBlock(other, Quinta.COFFERS.get(Coffer.COPPER).get());
        h.getBlockState(other).getBlock().setPlacedBy(h.getLevel(), h.absolutePos(other), h.getBlockState(other), p, named);
        check(((CofferBlockEntity) h.getBlockEntity(other)).getDisplayName().getString().equals("Loot"), "the name is gone");
        h.succeedWhen(() -> same(4, ((Container) locked).countItem(Items.IRON_INGOT), "iron in the locked chest"));
    }

    /** A real hopper under it, in both cases. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void hopperEmptiesOnlyAnOpenChest(GameTestHelper h) {
        ServerPlayer p = player(h);
        CofferBlockEntity open = chest(h, new BlockPos(1, 3, 1), Coffer.COPPER, p), locked = chest(h, new BlockPos(3, 3, 3), Coffer.COPPER, p);
        open(h, new BlockPos(3, 3, 3), p).clickMenuButton(p, CofferMenu.TURN_KEY);
        for (CofferBlockEntity chest : List.of(open, locked)) chest.setItem(3, new ItemStack(Items.APPLE, 3));
        h.setBlock(new BlockPos(1, 2, 1), Blocks.HOPPER);
        h.setBlock(new BlockPos(3, 2, 3), Blocks.HOPPER);
        h.runAfterDelay(80, () -> {
            check(open.isEmpty(), "the hopper left something in the open chest");
            same(3, locked.countItem(Items.APPLE), "apples in the locked chest");
            h.succeed();
        });
    }
}
