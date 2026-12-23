package quinta.test;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import quinta.*;

import static quinta.test.QuintaTests.*;

/** The Mending Charm. */
@GameTestHolder(Quinta.ID)
@PrefixGameTestTemplate(false)
public class CharmTests {
    private static ItemStack worn(Item item, int damage) {
        ItemStack stack = new ItemStack(item);
        stack.setDamageValue(damage);
        return stack;
    }

    static void seconds(ServerPlayer p, int seconds) {
        for (int tick = 0; tick < seconds * 20; tick++) {
            p.tickCount++;
            p.getInventory().tick();
        }
    }

    @GameTest(template = EMPTY)
    public static void charmRepairsWhatIsCarried(GameTestHelper h) {
        ServerPlayer p = player(h);
        Wallet w = Wallet.of(p);
        ItemStack held = worn(Items.DIAMOND_SWORD, 1550), shield = worn(Items.SHIELD, 100);
        ItemStack pickaxe = worn(Items.IRON_PICKAXE, 100), helmet = worn(Items.IRON_HELMET, 150), stick = new ItemStack(Items.STICK);
        p.setItemInHand(InteractionHand.MAIN_HAND, held);
        p.setItemInHand(InteractionHand.OFF_HAND, shield);
        p.getInventory().setItem(20, pickaxe);
        p.getInventory().setItem(39, helmet);
        p.getInventory().setItem(21, stick);
        p.getInventory().setItem(22, new ItemStack(Quinta.CHARM.get()));
        w.set(p, 0);
        seconds(p, 5);
        same(150, helmet.getDamageValue(), "helmet without Quint");
        w.set(p, 1_000_000);
        seconds(p, 10);
        // The sword is worn even more, but it is in the hand. Next comes the helmet: 15 of 165 left. Iron is worth 288,
        // so the helmet 1440 and a point of it 9.
        same(140, helmet.getDamageValue(), "helmet after ten seconds");
        same(100, pickaxe.getDamageValue(), "pickaxe after ten seconds");
        same(1550, held.getDamageValue(), "sword in the hand, although nothing is more worn");
        same(1_000_000 - 90, w.balance(), "balance after ten seconds");
        // A second one does not help, and one that is asleep does nothing.
        p.getInventory().setItem(23, new ItemStack(Quinta.CHARM.get()));
        seconds(p, 10);
        same(130, helmet.getDamageValue(), "helmet with two charms");
        p.getInventory().setItem(23, ItemStack.EMPTY);
        ItemStack charm = p.getInventory().getItem(22);
        p.getInventory().setItem(p.getInventory().selected, charm);
        p.getInventory().setItem(22, held);
        check(charm.hasFoil(), "does not shine while it is awake");
        charm.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        check(!charm.hasFoil(), "still shines after it was put to sleep");
        seconds(p, 10);
        same(130, helmet.getDamageValue(), "helmet with a sleeping charm");
        same(1550, held.getDamageValue(), "sword with a sleeping charm");
        check(Values.sellValue(charm) == Values.of(charm.getItem()), "a sleeping charm cannot be sold");
        charm.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        // Awake again and in the hand itself, it goes on until everything is as new. The shield in the other hand is left alone.
        seconds(p, 130 + 100 + 1550);
        for (ItemStack stack : new ItemStack[]{helmet, pickaxe, held}) check(!stack.isDamaged(), stack + " is still damaged");
        same(100, shield.getDamageValue(), "shield in the other hand");
        long before = w.balance();
        seconds(p, 10);
        same(before, w.balance(), "balance when there is nothing to do");
        h.succeed();
    }

    /** Otherwise players could buy something, let it wear, repair it and sell it again for more. */
    @GameTest(template = EMPTY)
    public static void repairingNeverEarnsQuint(GameTestHelper h) {
        ServerPlayer p = player(h);
        Wallet w = Wallet.of(p);
        p.getInventory().setItem(9, new ItemStack(Quinta.CHARM.get()));
        int tried = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            int max = item.getMaxDamage();
            if (max <= 0 || Values.of(item) <= 0) continue;
            tried++;
            for (int damage = 1; damage <= max; damage += Math.max(1, max / 40)) {
                ItemStack stack = worn(item, damage);
                p.getInventory().setItem(10, stack);
                w.set(p, 1_000_000_000);
                long before = Values.sellValue(stack);
                seconds(p, 1);
                long paid = 1_000_000_000 - w.balance(), gained = Values.sellValue(stack) - before;
                same(damage - 1, stack.getDamageValue(), "damage of " + item);
                check(paid >= gained && paid > 0, item + " at " + damage + ": paid " + paid + " for " + gained);
            }
        }
        check(tried > 50, "only " + tried + " items tried");
        h.succeed();
    }
}
