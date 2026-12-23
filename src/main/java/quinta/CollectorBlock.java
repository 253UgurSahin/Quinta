package quinta;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;

import java.util.List;

/** An altar with an open basin of black water in which light is caught. */
public class CollectorBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Shapes.or(box(0, 0, 0, 16, 2, 16), box(1, 2, 1, 15, 11, 15),
            Shapes.join(box(0, 11, 0, 16, 16, 16), box(2, 14.5, 2, 14, 16, 14), BooleanOp.ONLY_FIRST));

    /** From 0 for the first to 4 for the best. */
    private final int level;

    public CollectorBlock(Properties properties, int level) {
        super(properties);
        this.level = level;
    }

    /** Quint per second in full light. */
    public long maxRate() {
        return Settings.collectorRate(level);
    }

    /** Room for about twenty minutes of full light, whatever the level. */
    public long capacity() {
        return maxRate() * 1250;
    }

    /** Whether a block on top of it closes off the basin, such as a slab or another collector. */
    boolean isClosed(Level level, BlockPos pos) {
        BlockState lid = level.getBlockState(pos.above());
        return lid.canOcclude() && isFaceFull(lid.getOcclusionShape(level, pos.above()), Direction.DOWN);
    }

    /** The light that now falls into the basin, from 0 to 15. Of a block that closes it off, only its own light counts. */
    int light(Level level, BlockPos pos) {
        BlockPos above = pos.above();
        return isClosed(level, pos) ? level.getBlockState(above).getLightEmission(level, above) : level.getMaxLocalRawBrightness(above);
    }

    /** Quint per second with the light that now falls into the basin. */
    public long rate(Level level, BlockPos pos) {
        return rate(light(level, pos));
    }

    /** Quint per second at a light level of 0 to 15. */
    public long rate(int light) {
        return light * maxRate() / 15;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return false;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CollectorBlockEntity(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, Quinta.COLLECTOR_ENTITY.get(), CollectorBlockEntity::serverTick);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide && placer instanceof Player player && level.getBlockEntity(pos) instanceof CollectorBlockEntity collector) {
            collector.setOwner(player);
            int blocks = Nearby.find(level, pos, TakesQuint.class).size();
            player.displayClientMessage(Component.translatable(blocks > 0 ? "message.quinta.feeds" : "message.quinta.feeds_nothing",
                    Settings.collectorRange(), blocks), true);
        }
    }

    /** Shows what it does. Sneaking takes the Quint at once. */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CollectorBlockEntity collector) {
            if (!player.isSecondaryUseActive()) {
                NetworkHooks.openScreen((ServerPlayer) player, collector, pos);
                return InteractionResult.CONSUME;
            }
            long amount = collector.empty();
            if (amount > 0) {
                Wallet.of(player).add(player, amount);
                level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.4f, 1f);
                player.displayClientMessage(Component.translatable("message.quinta.collected",
                        Values.format(amount), Values.format(Wallet.of(player).balance())), true);
            } else {
                long rate = rate(level, pos);
                player.displayClientMessage(rate > 0 ? Component.translatable("message.quinta.collecting", Values.format(rate))
                        : Component.translatable("message.quinta.no_light"), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Breaking the collector pays out what was still in it. */
    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CollectorBlockEntity collector) {
            Wallet.of(player).add(player, collector.empty());
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof CollectorBlockEntity collector
                ? (int) Math.min(15, collector.stored() * 15 / Math.max(1, capacity())) : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, BlockGetter level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.quinta.collector", Values.format(maxRate())).withStyle(ChatFormatting.GRAY));
    }
}
