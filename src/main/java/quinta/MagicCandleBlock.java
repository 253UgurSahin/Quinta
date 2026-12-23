package quinta;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;
import java.util.function.Supplier;

/** A heavy candle on a dish. Clicking lights it and adds an hour of Quint, sneaking and clicking puts it out. */
public class MagicCandleBlock extends BaseEntityBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final VoxelShape SHAPE = Shapes.or(box(3, 0, 3, 13, 2, 13), box(5, 2, 5, 11, 12, 11));
    /** Where the flame ends, in sixteenths of a block. */
    private static final double FLAME = 16.5;

    private final Supplier<? extends BlockEntityType<? extends MagicCandleBlockEntity>> type;

    public MagicCandleBlock(Properties properties, Supplier<? extends BlockEntityType<? extends MagicCandleBlockEntity>> type) {
        super(properties);
        this.type = type;
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return false;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return type.get().create(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, this.type.get(), MagicCandleBlockEntity::serverTick);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        double x = pos.getX() + 0.5, y = pos.getY() + FLAME / 16, z = pos.getZ() + 0.5;
        float chance = random.nextFloat();
        if (chance < 0.3f) level.addParticle(ParticleTypes.SMOKE, x, y, z, 0, 0, 0);
        if (chance < 0.12f) {
            level.playLocalSound(x, y, z, SoundEvents.CANDLE_AMBIENT, SoundSource.BLOCKS, 1 + random.nextFloat(),
                    0.3f + 0.7f * random.nextFloat(), false);
        }
    }

    /** Tells who puts it down whether there is Quint for it. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide && placer instanceof Player player) Nearby.tellCollectors(player, pos);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MagicCandleBlockEntity candle) {
            boolean lit = state.getValue(LIT);
            if (player.isSecondaryUseActive()) {
                long back = candle.putOut();
                Wallet.of(player).add(player, back);
                say(player, back > 0 ? "out" : "dark", Values.format(back));
                if (lit) {
                    level.setBlockAndUpdate(pos, state.setValue(LIT, false));
                    level.playSound(null, pos, SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 1, 1);
                }
            } else {
                long added = candle.light(player);
                String minutes = Values.format(Math.max(1, candle.minutes()));
                if (!candle.canBurn()) say(player, "no_quint");
                else if (candle.isFree()) say(player, "free");
                else if (added > 0) say(player, "added", Values.format(added), minutes);
                else say(player, candle.isFull() ? "full" : "minutes", minutes);
                if (candle.canBurn() && !lit) {
                    level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.8f, 1);
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void say(Player player, String message, Object... numbers) {
        player.displayClientMessage(Component.translatable("message.quinta.candle." + message, numbers), true);
    }

    /** Breaking it pays out the Quint that was still in it. */
    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MagicCandleBlockEntity candle) {
            Wallet.of(player).add(player, candle.putOut());
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void appendHoverText(ItemStack stack, BlockGetter level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId().replace("block.", "tooltip.")).withStyle(ChatFormatting.GRAY));
    }
}
