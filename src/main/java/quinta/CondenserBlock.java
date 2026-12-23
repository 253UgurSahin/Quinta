package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A stove with a still on top. The fire burns while Quint is moving. */
public class CondenserBlock extends MachineBlock {
    public CondenserBlock(Properties properties) {
        super(properties, Turned.shapes(
                new double[]{0, 0, 0, 16, 2, 16}, new double[]{1, 2, 1, 15, 8, 15}, new double[]{0, 8, 0, 16, 10, 16},
                new double[]{1, 10, 4, 9, 16, 12},     // the flask
                new double[]{10, 10, 6, 14, 14, 10})); // the bottle that catches the drops
    }

    @Override
    BlockEntityType<CondenserBlockEntity> type() {
        return Quinta.CONDENSER_ENTITY.get();
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        Vec3 corner = Vec3.atLowerCornerOf(pos);
        Vec3 fire = corner.add(Turned.point(state.getValue(FACING), 5 + 6 * random.nextDouble(), 3 + 3 * random.nextDouble(), 16.5));
        Vec3 pipe = corner.add(Turned.point(state.getValue(FACING), 5, 18, 8));
        level.addParticle(ParticleTypes.SMOKE, fire.x, fire.y, fire.z, 0, 0, 0);
        if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.FLAME, fire.x, fire.y, fire.z, 0, 0, 0);
        // For this kind of particle the last three numbers are its colour: the green of Quint.
        if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.ENTITY_EFFECT, pipe.x, pipe.y, pipe.z, 0.56, 0.86, 0.21);
        if (random.nextInt(10) == 0) {
            level.playLocalSound(fire.x, fire.y, fire.z, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1, 1, false);
        }
    }
}
