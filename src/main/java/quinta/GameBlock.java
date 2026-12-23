package quinta;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;
import java.util.Map;

/** A game of chance. It takes up two blocks that belong together, and one of them has the game in it. */
abstract class GameBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** For the block that has the game in it. */
    public static final BooleanProperty MAIN = BooleanProperty.create("main");

    private final Map<Direction, VoxelShape> shape, otherShape;

    GameBlock(Properties properties, Map<Direction, VoxelShape> shape, Map<Direction, VoxelShape> otherShape) {
        super(properties);
        this.shape = shape;
        this.otherShape = otherShape;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(MAIN, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MAIN);
    }

    // ---- two blocks that belong together ----

    /** From the block with the game to the other one, for a game with its front on this side. */
    abstract Direction way(Direction front);

    /** From one of the two to the other. */
    private Direction toOther(BlockState state) {
        Direction way = way(state.getValue(FACING));
        return state.getValue(MAIN) ? way : way.getOpposite();
    }

    private GameBlockEntity game(BlockState state, BlockGetter level, BlockPos pos) {
        BlockPos main = state.getValue(MAIN) ? pos : pos.relative(toOther(state));
        return level.getBlockEntity(main) instanceof GameBlockEntity game ? game : null;
    }

    /** The game goes where the player points, and the other half next to it: on one side, or else on the other. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        if (hasRoom(context, state)) return state;
        state = state.setValue(MAIN, false);
        return toOther(state).getAxis().isHorizontal() && hasRoom(context, state) ? state : null;
    }

    private boolean hasRoom(BlockPlaceContext context, BlockState state) {
        Level level = context.getLevel();
        BlockPos other = context.getClickedPos().relative(toOther(state));
        return !level.isOutsideBuildHeight(other) && level.getWorldBorder().isWithinBounds(other)
                && level.getBlockState(other).canBeReplaced(context)
                && level.isUnobstructed(state.cycle(MAIN), other, CollisionContext.empty());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        level.setBlockAndUpdate(pos.relative(toOther(state)), state.cycle(MAIN));
    }

    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        return side != toOther(state) || other == state.cycle(MAIN) ? state : Blocks.AIR.defaultBlockState();
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // Taking the block with the game away first keeps it from dropping, which nothing does in creative mode.
        if (!level.isClientSide && player.isCreative() && !state.getValue(MAIN)) {
            level.setBlock(pos.relative(toOther(state)), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    // ---- what it does ----

    abstract GameBlockEntity newGame(BlockPos pos, BlockState state);

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(MAIN) ? newGame(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return state.getValue(MAIN) ? (l, pos, s, game) -> ((GameBlockEntity) game).tick() : null;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        GameBlockEntity game = game(state, level, pos);
        if (game != null && player instanceof ServerPlayer server) game.open(server);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(MAIN) ? shape : otherShape).get(state.getValue(FACING));
    }

    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, BlockGetter level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip." + getDescriptionId().substring("block.".length())).withStyle(ChatFormatting.GRAY));
    }

    /** A table with a wheel on the left and a cloth on the right, for whoever stands before it. */
    static final class Table extends GameBlock {
        Table(Properties properties) {
            super(properties, Turned.shapes(new double[]{0, 0, 0, 16, 12, 16}, new double[]{1, 12, 1, 15, 13, 15}),
                    Turned.shapes(new double[]{0, 0, 0, 16, 12, 16}));
        }

        @Override
        Direction way(Direction front) {
            return front.getCounterClockWise();
        }

        @Override
        GameBlockEntity newGame(BlockPos pos, BlockState state) {
            return new RouletteBlockEntity(pos, state);
        }
    }

    /** A cabinet with a skeleton on top of it. */
    static final class Machine extends GameBlock {
        Machine(Properties properties) {
            super(properties, Turned.shapes(new double[]{1, 0, 2, 15, 16, 14}), Turned.shapes(new double[]{1, 0, 2, 15, 3, 14},
                    new double[]{3, 3, 3, 13, 12, 12}));
        }

        @Override
        Direction way(Direction front) {
            return Direction.UP;
        }

        @Override
        GameBlockEntity newGame(BlockPos pos, BlockState state) {
            return new SkeletonBlockEntity(pos, state);
        }
    }
}
