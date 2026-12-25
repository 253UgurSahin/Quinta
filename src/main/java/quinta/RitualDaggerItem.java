package quinta;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeTier;

import java.util.List;

/** Hits quickly but not hard. A monster that dies by it leaves its soul behind. */
public class RitualDaggerItem extends SwordItem {
    private static final Tier QUINTIUM = new ForgeTier(2, 500, 6, 2, 18, BlockTags.NEEDS_IRON_TOOL, () -> Ingredient.of(Quinta.INGOT.get()));

    public RitualDaggerItem(Properties properties) {
        super(QUINTIUM, 2, -2, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.quinta.ritual_dagger").withStyle(ChatFormatting.GRAY));
    }
}
