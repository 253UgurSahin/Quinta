package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

/** Something nice for on a table, such as candles. Click to light them or to put them out. */
public class OrnamentBlock extends HorizontalDirectionalBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private final Map<Direction, VoxelShape> shapes;
    private final double[][] flames;

    /** The flames are the places where smoke comes from. */
    public OrnamentBlock(Properties properties, double[][] boxes, double[]... flames) {
        super(properties);
        this.shapes = Turned.shapes(boxes);
        this.flames = flames;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(LIT, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state.getValue(FACING));
    }

    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return false;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (!player.getAbilities().mayBuild) return InteractionResult.PASS;
        if (!level.isClientSide) {
            boolean lit = !state.getValue(LIT);
            level.setBlockAndUpdate(pos, state.setValue(LIT, lit));
            level.playSound(null, pos, lit ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 0.8f, 1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        float chance = random.nextFloat();
        if (!state.getValue(LIT) || chance > 0.4f) return;
        double[] flame = flames[random.nextInt(flames.length)];
        Vec3 at = Turned.point(state.getValue(FACING), flame[0], flame[1], flame[2]).add(pos.getX(), pos.getY(), pos.getZ());
        level.addParticle(ParticleTypes.SMOKE, at.x, at.y, at.z, 0, 0, 0);
        if (chance < 0.12f) {
            level.playLocalSound(at.x, at.y, at.z, SoundEvents.CANDLE_AMBIENT, SoundSource.BLOCKS,
                    1 + random.nextFloat(), 0.3f + 0.7f * random.nextFloat(), false);
        }
    }

    /** A bottle that never stops smoking. */
    public static class Bottle extends OrnamentBlock {
        public Bottle(Properties properties, double[][] boxes, double[]... mouth) {
            super(properties, boxes, mouth);
        }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                     BlockHitResult hit) {
            return InteractionResult.PASS;
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextInt(3) != 0) return;
            double[] mouth = super.flames[0];
            Vec3 at = Turned.point(state.getValue(FACING), mouth[0], mouth[1], mouth[2]).add(pos.getX(), pos.getY(), pos.getZ());
            level.addParticle(ParticleTypes.ENTITY_EFFECT, at.x, at.y, at.z, 0.34, 0.5, 0.2);
        }
    }
}
