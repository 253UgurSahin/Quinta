package quinta;

import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraft.world.item.enchantment.EnchantmentInstance;

/** Makes any weapon take souls, like the Ritual Dagger does by itself. It comes from a ritual, never from an enchanting table. */
public class SoulReaper extends Enchantment {
    /** What the dagger and the scythe do without any enchantment. */
    private static final int BORN = 2;
    /** On an arrow or a trident in the air: how strong the weapon was that it came from. */
    private static final String SHOT = "QuintaReaper";
    private static final EnchantmentCategory WEAPONS = EnchantmentCategory.create("QUINTA_WEAPONS", SoulReaper::isWeapon);

    public SoulReaper() {
        super(Rarity.VERY_RARE, WEAPONS, new EquipmentSlot[]{EquipmentSlot.MAINHAND});
    }

    private static boolean isWeapon(Item item) {
        return !takesSouls(item) && (item instanceof SwordItem || item instanceof AxeItem || item instanceof BowItem || item instanceof CrossbowItem
                || item instanceof TridentItem);
    }

    /** Made for it. */
    private static boolean takesSouls(Item item) {
        return item instanceof RitualDaggerItem || item instanceof ScytheItem;
    }

    @Override
    public int getMaxLevel() {
        return 3;
    }

    @Override
    public int getMinCost(int level) {
        return 15 + level * 9;
    }

    @Override
    public int getMaxCost(int level) {
        return getMinCost(level) + 50;
    }

    /** An anvil may put it on, but nothing in the game hands it out by chance. */
    @Override
    public boolean canEnchant(ItemStack stack) {
        return isWeapon(stack.getItem());
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isAllowedOnBooks() {
        return false;
    }

    @Override
    public boolean isTreasureOnly() {
        return true;
    }

    @Override
    public boolean isTradeable() {
        return false;
    }

    @Override
    public boolean isDiscoverable() {
        return false;
    }

    public static ItemStack book(int level) {
        return EnchantedBookItem.createForEnchantment(new EnchantmentInstance(Quinta.SOUL_REAPER.get(), level));
    }

    private static int level(ItemStack weapon) {
        return takesSouls(weapon.getItem()) ? BORN : weapon.getEnchantmentLevel(Quinta.SOUL_REAPER.get());
    }

    /** Whoever shoots may hold something else when the arrow hits, so the arrow remembers the bow. */
    static void shoot(AbstractArrow arrow) {
        if (!(arrow.getOwner() instanceof Player player)) return;
        int level = 0;
        for (ItemStack held : player.getHandSlots()) if (!takesSouls(held.getItem())) level = Math.max(level, level(held));
        if (level > 0) arrow.getPersistentData().putInt(SHOT, level);
    }

    /** From 0 for a weapon that takes no souls, to 3. */
    private static int level(DamageSource source) {
        Entity direct = source.getDirectEntity();
        if (direct instanceof Player killer) return level(killer.getMainHandItem());
        return direct instanceof AbstractArrow && source.getEntity() instanceof Player ? direct.getPersistentData().getInt(SHOT) : 0;
    }

    /** How many souls there are in somebody: the big ones have more of them, and the smallest have none. */
    static int soulsIn(LivingEntity victim) {
        return victim instanceof Enemy && victim.getMaxHealth() >= 10 && !Minions.isMinion(victim) ? Math.max(1, (int) (victim.getMaxHealth() / 20)) : 0;
    }

    /** How many souls somebody who died like this leaves behind. The first level misses half of them, and the third often finds one more. */
    static int souls(LivingEntity victim, DamageSource source, int looting, RandomSource random) {
        int level = level(source), souls = soulsIn(victim);
        if (level == 0 || souls == 0 || level == 1 && random.nextBoolean()) return 0;
        return souls + (level > 2 ? random.nextInt(2) : 0) + (looting > 0 ? random.nextInt(looting + 1) : 0);
    }
}
