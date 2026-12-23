package quinta;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Repairs what its owner carries, bit by bit, for what the damage has taken off the price. */
public class MendingCharmItem extends Item {
    static final String ASLEEP = "QuintaAsleep";

    public MendingCharmItem(Properties properties) {
        super(properties);
    }

    private static boolean isAsleep(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains(ASLEEP);
    }

    private static boolean isAwake(ItemStack stack) {
        return stack.getItem() instanceof MendingCharmItem && !isAsleep(stack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            boolean wakes = isAsleep(stack);
            if (wakes) stack.removeTagKey(ASLEEP);
            else stack.getOrCreateTag().putBoolean(ASLEEP, true);
            player.displayClientMessage(Component.translatable(wakes ? "message.quinta.charm.awake" : "message.quinta.charm.asleep"), true);
            level.playSound(null, player, wakes ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 1, 1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** It shines while it is awake. */
    @Override
    public boolean isFoil(ItemStack stack) {
        return !isAsleep(stack);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!(entity instanceof ServerPlayer player) || player.tickCount % 20 != 0 || isAsleep(stack)) return;
        // Carrying two of them does not help.
        if (first(player.getInventory()) == stack) mend(player);
    }

    private static ItemStack first(Inventory inventory) {
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (isAwake(inventory.getItem(i))) return inventory.getItem(i);
        }
        return ItemStack.EMPTY;
    }

    /** Repairs a little of what is most worn. */
    static void mend(ServerPlayer player) {
        ItemStack worn = findWorn(player.getInventory());
        if (worn.isEmpty()) return;
        Wallet wallet = Wallet.of(player);
        long price = Settings.mendingPrice(worn.getItem(), worn.getMaxDamage());
        long points = Math.min(Settings.mendingPoints(), worn.getDamageValue());
        if (price > 0) points = Math.min(points, wallet.balance() / price);
        if (points <= 0 || !wallet.spend(player, price * points)) return;
        worn.setDamageValue(worn.getDamageValue() - (int) points);
        if (!worn.isDamaged()) Feat.MEND.done(player, worn, 1);
    }

    /** Everything counts that is carried or worn, except what is in the hands: that would keep moving up and down. */
    private static ItemStack findWorn(Inventory inventory) {
        ItemStack found = ItemStack.EMPTY;
        double left = 1;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (i == inventory.selected || i == Inventory.SLOT_OFFHAND || !stack.isDamaged() || !stack.getItem().isRepairable(stack)
                    || Values.of(stack.getItem()) <= 0) continue;
            double now = 1 - (double) stack.getDamageValue() / stack.getMaxDamage();
            if (now < left) {
                found = stack;
                left = now;
            }
        }
        return found;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.quinta.mending_charm").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(isAsleep(stack) ? "tooltip.quinta.mending_charm.asleep" : "tooltip.quinta.mending_charm.awake")
                .withStyle(ChatFormatting.GRAY));
    }
}
