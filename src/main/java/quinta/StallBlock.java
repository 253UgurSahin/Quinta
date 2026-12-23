package quinta;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;
import java.util.Map;

/** A Market Stall: a counter with an awning over it, two blocks high. It belongs to whoever puts it down. */
public class StallBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    private static final Map<Direction, VoxelShape> COUNTER = Turned.shapes(new double[]{1, 0, 2, 15, 9, 15},
            new double[]{0, 9, 1, 16, 11, 16}, new double[]{0, 0, 0, 2, 16, 2}, new double[]{14, 0, 0, 16, 16, 2});
    private static final Map<Direction, VoxelShape> AWNING = Turned.shapes(new double[]{0, 0, 0, 2, 13, 2},
            new double[]{14, 0, 0, 16, 13, 2}, new double[]{0, 10, 0, 16, 14, 8}, new double[]{0, 7, 8, 16, 11, 16});

    public StallBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF);
    }

    private static BlockPos counter(BlockState state, BlockPos pos) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
    }

    private static StallBlockEntity stall(BlockState state, BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(counter(state, pos)) instanceof StallBlockEntity stall ? stall : null;
    }

    /** The owner, and an operator in creative mode. */
    static boolean mayBreak(BlockState state, BlockGetter level, BlockPos pos, Player player) {
        StallBlockEntity stall = stall(state, level, pos);
        return stall == null || !stall.hasOwner() || stall.isOwner(player) || player.isCreative() && player.hasPermissions(2);
    }

    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return mayBreak(state, level, pos, player) ? super.getDestroyProgress(state, player, level, pos) : 0;
    }

    // ---- two blocks that belong together ----

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos above = context.getClickedPos().above();
        if (above.getY() >= context.getLevel().getMaxBuildHeight() || !context.getLevel().getBlockState(above).canBeReplaced(context)) {
            return null;
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        level.setBlockAndUpdate(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER));
        StallBlockEntity stall = stall(state, level, pos);
        if (stall != null && placer instanceof Player player) stall.setOwner(player);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        boolean lower = state.getValue(HALF) == DoubleBlockHalf.LOWER;
        if (side != (lower ? Direction.UP : Direction.DOWN)) return state;
        return other.is(this) && other.getValue(HALF) != state.getValue(HALF) ? state : Blocks.AIR.defaultBlockState();
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide) {
            StallBlockEntity stall = stall(state, level, pos);
            if (stall != null && (stall.isOwner(player) || !stall.hasOwner())) Wallet.of(player).add(player, stall.takeEarnings());
            // Taking the counter away first keeps it from dropping, which nothing does in creative mode.
            if (player.isCreative() && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
                level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof StallBlockEntity stall) {
            for (int slot = 0; slot < StallBlockEntity.SLOTS; slot++) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stall.goods().getStackInSlot(slot));
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    // ---- what it does ----

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new StallBlockEntity(pos, state) : null;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        StallBlockEntity stall = stall(state, level, pos);
        if (stall != null && player instanceof ServerPlayer server) stall.open(server);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(HALF) == DoubleBlockHalf.LOWER ? COUNTER : AWNING).get(state.getValue(FACING));
    }

    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return false;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(HALF) != DoubleBlockHalf.LOWER || random.nextInt(4) != 0) return;
        Vec3 flame = Turned.point(state.getValue(FACING), 14, 19, 4).add(pos.getX(), pos.getY(), pos.getZ());
        level.addParticle(ParticleTypes.SMOKE, flame.x, flame.y, flame.z, 0, 0, 0);
    }

    @Override
    public void appendHoverText(ItemStack stack, BlockGetter level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.quinta.market_stall").withStyle(ChatFormatting.GRAY));
    }
}
