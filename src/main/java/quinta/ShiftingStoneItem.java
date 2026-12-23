package quinta;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Changes blocks in the world into the next block of the same kind. Sneak to go back, use in the air to resize. */
public class ShiftingStoneItem extends Item {
    private static final String RADIUS = "Radius";
    private static final int MAX_RADIUS = 2;

    public ShiftingStoneItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            int radius = (radius(stack) + 1) % (MAX_RADIUS + 1);
            stack.getOrCreateTag().putInt(RADIUS, radius);
            player.displayClientMessage(Component.translatable("message.quinta.area", size(radius), size(radius)), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos center = context.getClickedPos();
        Block from = level.getBlockState(center).getBlock();
        if (player == null) return InteractionResult.PASS;
        Block to = ShiftGroups.next(from, player.isSecondaryUseActive());
        if (to == null) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;

        // The price is the difference in value, so shifting never earns anything.
        long price = Math.max(0, Values.of(to.asItem()) - Values.of(from.asItem()));
        Wallet wallet = Wallet.of(player);
        int radius = radius(context.getItemInHand());
        int changed = 0;
        boolean tooPoor = false;
        for (BlockPos pos : area(center, context.getClickedFace(), radius)) {
            BlockState old = level.getBlockState(pos);
            if (!old.is(from) || !level.mayInteract(player, pos)
                    || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())) continue;
            BlockState state = to.withPropertiesOf(old);
            if (!state.canSurvive(level, pos)) continue;
            if (!player.getAbilities().instabuild && !wallet.spend(player, price)) {
                tooPoor = true;
                break;
            }
            level.setBlock(pos, state, Block.UPDATE_ALL);
            ((ServerLevel) level).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5,
                    pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.4, 0.4, 0.4, 0);
            changed++;
        }
        if (changed > 0) {
            SoundType sound = level.getBlockState(center).getSoundType(level, center, player);
            level.playSound(null, center, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2,
                    sound.getPitch() * 0.8f);
            Feat.SHIFT_BLOCKS.done(player, new ItemStack(to), changed);
        }
        if (tooPoor) player.displayClientMessage(Component.translatable("message.quinta.too_poor",
                Values.format(price)), true);
        return changed > 0 ? InteractionResult.CONSUME : InteractionResult.FAIL;
    }

    /** A flat square around the clicked block, in the plane of the clicked side. */
    private static Iterable<BlockPos> area(BlockPos center, Direction face, int radius) {
        int x = face.getAxis() == Direction.Axis.X ? 0 : radius;
        int y = face.getAxis() == Direction.Axis.Y ? 0 : radius;
        int z = face.getAxis() == Direction.Axis.Z ? 0 : radius;
        return BlockPos.betweenClosed(center.offset(-x, -y, -z), center.offset(x, y, z));
    }

    private static int radius(ItemStack stack) {
        return stack.hasTag() ? Math.max(0, Math.min(MAX_RADIUS, stack.getTag().getInt(RADIUS))) : 0;
    }

    private static int size(int radius) {
        return radius * 2 + 1;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        int size = size(radius(stack));
        lines.add(Component.translatable("tooltip.quinta.stone.use").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.quinta.stone.sneak").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.quinta.stone.air", size, size).withStyle(ChatFormatting.GRAY));
    }
}
