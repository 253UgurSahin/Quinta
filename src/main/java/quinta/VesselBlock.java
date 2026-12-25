package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;

/** A big glass jar for the Quint that nobody needs yet. At night, or further away, it feeds what the collectors cannot. */
public class VesselBlock extends StoreBlock {
    /** How full it looks. */
    public static final IntegerProperty FILLED = IntegerProperty.create("filled", 0, 4);

    public VesselBlock(Properties properties) {
        super(properties, Shapes.or(box(1, 0, 1, 15, 3, 15), box(2.5, 3, 2.5, 13.5, 13, 13.5), box(4, 13, 4, 12, 16, 12)));
        registerDefaultState(defaultBlockState().setValue(FILLED, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FILLED);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VesselBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Quinta.VESSEL_ENTITY.get(), VesselBlockEntity::serverTick);
    }

    /** Tells how much there is in it. Sneaking takes it all out. */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof VesselBlockEntity vessel) {
            long stored = vessel.stored();
            if (player.isSecondaryUseActive() && stored > 0) {
                Wallet.of(player).add(player, vessel.empty());
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1, 0.8f);
                player.displayClientMessage(Component.translatable("message.quinta.collected", Values.format(stored), Values.format(Wallet.of(player).balance())), true);
            } else {
                player.displayClientMessage(Component.translatable("message.quinta.vessel", Values.format(stored), Values.format(Settings.vesselRoom())), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Breaking it pays out what was in it. */
    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof VesselBlockEntity vessel) Wallet.of(player).add(player, vessel.empty());
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof VesselBlockEntity vessel ? (int) Math.min(15, vessel.stored() * 15 / Settings.vesselRoom()) : 0;
    }
}
