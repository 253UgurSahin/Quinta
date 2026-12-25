package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Locale;
import java.util.function.Supplier;

/**
 * A stone coffin of two blocks, in the buildings of the dead. Whoever opens it wakes who sleeps in it. Once that one is
 * beaten the coffin stays empty, until a Blood Moon fills it again.
 */
public class CoffinBlock extends HorizontalDirectionalBlock {
    /** For the half with the head. The other half is behind it, away from the front. */
    public static final BooleanProperty MAIN = GameBlock.MAIN;
    public static final BooleanProperty OPEN = BooleanProperty.create("open");
    public static final EnumProperty<Sleeper> SLEEPER = EnumProperty.create("sleeper", Sleeper.class);
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 14, 16);

    /** Who is in it. */
    public enum Sleeper implements StringRepresentable {
        GRAVEKEEPER(() -> Quinta.GRAVEKEEPER.get()), COUNTESS(() -> Quinta.COUNTESS.get());

        private final Supplier<EntityType<? extends BossEntity>> type;

        Sleeper(Supplier<EntityType<? extends BossEntity>> type) {
            this.type = type;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public CoffinBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(MAIN, true).setValue(OPEN, false).setValue(SLEEPER, Sleeper.GRAVEKEEPER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MAIN, OPEN, SLEEPER);
    }

    private static BlockPos other(BlockState state, BlockPos pos) {
        Direction front = state.getValue(FACING);
        return pos.relative(state.getValue(MAIN) ? front.getOpposite() : front);
    }

    // ---- waking and sleeping ----

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(OPEN)) {
            if (!level.isClientSide && hand == InteractionHand.MAIN_HAND) player.displayClientMessage(Component.translatable("message.quinta.coffin.empty"), true);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level instanceof ServerLevel server) {
            if (level.getDifficulty() == Difficulty.PEACEFUL) player.displayClientMessage(Component.translatable("message.quinta.coffin.peaceful"), true);
            else wake(server, state, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static BossEntity wake(ServerLevel level, BlockState state, BlockPos pos) {
        BlockPos main = state.getValue(MAIN) ? pos : other(state, pos);
        setOpen(level, main, true);
        BossEntity boss = state.getValue(SLEEPER).type.get().create(level);
        Direction front = state.getValue(FACING);
        boss.moveTo(main.getX() + 0.5, main.getY() + 1, main.getZ() + 0.5, front.toYRot(), 0);
        boss.setHome(main);
        level.addFreshEntity(boss);
        level.playSound(null, main, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 2, 0.5f);
        level.playSound(null, main, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.6f, 1.3f);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, main.getX() + 0.5, main.getY() + 1, main.getZ() + 0.5, 40, 0.6, 0.4, 0.6, 0.03);
        return boss;
    }

    static void close(ServerLevel level, BlockPos pos) {
        setOpen(level, pos, false);
        level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 2, 0.5f);
    }

    private static void setOpen(ServerLevel level, BlockPos pos, boolean open) {
        BlockState state = level.getBlockState(pos);
        BlockPos other = other(state, pos);
        level.setBlock(pos, state.setValue(OPEN, open), UPDATE_CLIENTS);
        if (level.getBlockState(other).is(state.getBlock())) level.setBlock(other, level.getBlockState(other).setValue(OPEN, open), UPDATE_CLIENTS);
    }

    @Override
    public boolean isRandomlyTicking(BlockState state) {
        return state.getValue(OPEN) && state.getValue(MAIN);
    }

    /** Under a Blood Moon the dead come home. */
    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (Skies.isRed(level) && level.getEntitiesOfClass(BossEntity.class, SHAPE.bounds().move(pos).inflate(48)).isEmpty()) close(level, pos);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(OPEN) || random.nextInt(4) > 0) return;
        level.addParticle(state.getValue(SLEEPER) == Sleeper.COUNTESS ? CountessEntity.BLOOD : ParticleTypes.SOUL,
                pos.getX() + random.nextDouble(), pos.getY() + 0.9, pos.getZ() + random.nextDouble(), 0, 0.03, 0);
    }

    // ---- two blocks that belong together ----

    /** Nobody gets around the fight by breaking a coffin with somebody in it. */
    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return state.getValue(OPEN) ? super.getDestroyProgress(state, player, level, pos) : 0;
    }

    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return neighborPos.equals(other(state, pos)) && !neighbor.is(this) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return state.getValue(MAIN) ? RenderShape.MODEL : RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return false;
    }
}
