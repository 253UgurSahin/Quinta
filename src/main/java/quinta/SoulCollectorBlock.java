package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;

/** An iron cage with a cold fire. It pulls in some of the souls of monsters that die around it, whoever or whatever kills them. */
public class SoulCollectorBlock extends StoreBlock {
    /** While there is enough Quint in it. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public SoulCollectorBlock(Properties properties) {
        super(properties, Shapes.or(box(2, 0, 2, 14, 4, 14), box(3, 4, 3, 13, 15, 13)));
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SoulCollectorBlockEntity(pos, state);
    }

    /** Hands over the souls. */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SoulCollectorBlockEntity collector) {
            ItemStack souls = collector.take();
            if (souls.isEmpty()) {
                player.displayClientMessage(Component.translatable(collector.canCatch() ? "message.quinta.soul_collector.waits" : "message.quinta.soul_collector.no_quint",
                        SoulCollectorBlockEntity.RANGE), true);
            } else {
                level.playSound(null, pos, SoundEvents.SOUL_ESCAPE, SoundSource.BLOCKS, 1.5f, 1);
                if (!player.getInventory().add(souls)) player.drop(souls, false);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof SoulCollectorBlockEntity collector) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), collector.take());
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    /** Breaking it pays out the Quint. */
    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SoulCollectorBlockEntity collector) Wallet.of(player).add(player, collector.empty());
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof SoulCollectorBlockEntity collector ? collector.souls() * 15 / SoulCollectorBlockEntity.ROOM : 0;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT) || random.nextInt(3) > 0) return;
        level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.35 + random.nextDouble() * 0.3, pos.getY() + 0.5, pos.getZ() + 0.35 + random.nextDouble() * 0.3, 0, 0.01, 0);
    }
}
