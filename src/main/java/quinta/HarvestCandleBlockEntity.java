package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** While it burns, it does every now and then what a player would do with bone meal, and it burns what that is worth. */
public class HarvestCandleBlockEntity extends MagicCandleBlockEntity {
    /** How far up and down it looks for crops. */
    private static final int HEIGHT = 2;

    private int seconds;

    public HarvestCandleBlockEntity(BlockPos pos, BlockState state) {
        super(Quinta.HARVEST_CANDLE_ENTITY.get(), pos, state);
    }

    @Override
    long price(int seconds) {
        return Values.saturatedMultiply(Settings.harvestPrice(), Math.max(1, seconds / Settings.harvestSeconds()));
    }

    @Override
    boolean canBurn() {
        return stored() >= Settings.harvestPrice();
    }

    @Override
    void shine(ServerLevel level) {
        if (++seconds < Settings.harvestSeconds()) return;
        seconds = 0;
        List<BlockPos> crops = findCrops(level);
        if (crops.isEmpty()) return;
        BlockPos crop = crops.get(level.random.nextInt(crops.size()));
        BlockState before = level.getBlockState(crop);
        if (!BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL), level, crop)) return;
        burn(Settings.harvestPrice());
        Vec3 at = Vec3.atCenterOf(crop);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y - 0.1, at.z, 6, 0.3, 0.25, 0.3, 0);
        Feat.GROW_CROP.seen(this, before.getBlock().asItem(), 1);
    }

    /** The crops around it that are not ready to harvest yet. */
    private List<BlockPos> findCrops(ServerLevel level) {
        int range = Settings.harvestRange();
        List<BlockPos> crops = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(worldPosition.offset(-range, -HEIGHT, -range), worldPosition.offset(range, HEIGHT, range))) {
            if (!level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if ((state.is(Quinta.HELPED_BY_HARVEST_CANDLE) || state.getBlock() instanceof CropBlock)
                    && state.getBlock() instanceof BonemealableBlock plant
                    && plant.isValidBonemealTarget(level, pos, state, false)) crops.add(pos.immutable());
        }
        return crops;
    }
}
