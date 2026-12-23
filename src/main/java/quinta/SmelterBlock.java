package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The Alchemist's Furnace: a small tower of bricks with a green fire in it. */
public class SmelterBlock extends MachineBlock {
    public SmelterBlock(Properties properties) {
        super(properties, Turned.shapes(new double[]{0, 0, 0, 16, 2, 16}, new double[]{1, 2, 1, 15, 10, 15},
                new double[]{0, 10, 0, 16, 12, 16}, new double[]{3, 12, 3, 13, 16, 13}));
    }

    @Override
    BlockEntityType<SmelterBlockEntity> type() {
        return Quinta.SMELTER_ENTITY.get();
    }

    @Override
    void open(MachineBlockEntity machine, Player player) {
        ((SmelterBlockEntity) machine).giveExperience(player.position());
        super.open(machine, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof SmelterBlockEntity smelter) {
            smelter.giveExperience(Vec3.atCenterOf(pos));
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        Vec3 corner = Vec3.atLowerCornerOf(pos);
        Vec3 fire = corner.add(Turned.point(state.getValue(FACING), 5 + 6 * random.nextDouble(), 3 + 4 * random.nextDouble(), 16.5));
        Vec3 chimney = corner.add(8 / 16.0, 17 / 16.0, 8 / 16.0);
        level.addParticle(ParticleTypes.SMOKE, chimney.x, chimney.y, chimney.z, 0, 0.02, 0);
        // The green of Quint.
        if (random.nextInt(2) == 0) level.addParticle(ParticleTypes.ENTITY_EFFECT, fire.x, fire.y, fire.z, 0.56, 0.86, 0.21);
        if (random.nextInt(10) == 0) {
            level.playLocalSound(fire.x, fire.y, fire.z, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1, 1, false);
        }
    }
}
