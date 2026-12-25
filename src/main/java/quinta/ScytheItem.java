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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.ForgeTier;

import java.util.List;

/** The scythe of the Gravekeeper: slow, but it hits hard and wide, and takes the souls of whoever dies by it. */
public class ScytheItem extends SwordItem {
    private static final Tier BONE = new ForgeTier(3, 1800, 8, 4, 15, BlockTags.NEEDS_DIAMOND_TOOL, () -> Ingredient.of(Quinta.INGOT.get()));

    public ScytheItem(Properties properties) {
        super(BONE, 5, -2.9f, properties);
    }

    @Override
    public AABB getSweepHitBox(ItemStack stack, Player player, Entity target) {
        return target.getBoundingBox().inflate(2.2, 0.5, 2.2);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.quinta.reapers_scythe").withStyle(ChatFormatting.GRAY));
    }
}
