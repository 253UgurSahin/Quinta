package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

/** A spell book on an altar cloth, by candlelight. */
public class ExchangeTableBlock extends HorizontalDirectionalBlock {
    private static final Map<Direction, VoxelShape> SHAPES = Turned.shapes(
            new double[]{1, 0, 1, 4, 8, 4}, new double[]{12, 0, 1, 15, 8, 4},
            new double[]{1, 0, 12, 4, 8, 15}, new double[]{12, 0, 12, 15, 8, 15},
            new double[]{0, 8, 0, 16, 10, 16},
            new double[]{1.5, 10, 5, 14.5, 12, 15}, // the book
            new double[]{10, 10, 0, 15, 15, 5},     // the skull
            new double[]{2, 10, 2, 4, 15, 4});      // the tall candle
    private static final double[][] FLAMES = {{3, 18, 3}, {7, 15.5, 2}, {12.5, 19, 3}};

    public ExchangeTableBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** The book lies open towards whoever puts the table down. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return false;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double[] flame = FLAMES[random.nextInt(FLAMES.length)];
        float chance = random.nextFloat();
        if (chance > 0.4f) return;
        Vec3 at = Turned.point(state.getValue(FACING), flame[0], flame[1], flame[2]).add(pos.getX(), pos.getY(), pos.getZ());
        level.addParticle(ParticleTypes.SMOKE, at.x, at.y, at.z, 0, 0, 0);
        if (chance < 0.17f) {
            level.playLocalSound(at.x, at.y, at.z, SoundEvents.CANDLE_AMBIENT, SoundSource.BLOCKS,
                    1 + random.nextFloat(), 0.3f + 0.7f * random.nextFloat(), false);
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (!level.isClientSide) {
            player.openMenu(new SimpleMenuProvider((id, inventory, p) ->
                    new ExchangeMenu(id, inventory, ContainerLevelAccess.create(level, pos)),
                    Component.translatable("block.quinta.exchange_table")));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
