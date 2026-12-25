package quinta;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Use it on a Light Collector to put it in. */
public class LensItem extends Item {
    final Lens lens;

    public LensItem(Lens lens, Properties properties) {
        super(properties);
        this.lens = lens;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.quinta." + lens.itemName()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.quinta.lens").withStyle(ChatFormatting.DARK_GRAY));
    }
}
