package quinta;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

import java.util.Optional;

/** A building that only stands on dry ground that is more or less flat, so nobody has to dive or climb to get in. */
final class HauntedPlace extends Structure {
    static final Codec<HauntedPlace> CODEC = RecordCodecBuilder.create(place -> place.group(
            settingsCodec(place),
            StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(it -> it.pool),
            Codec.INT.fieldOf("start_height").forGetter(it -> it.height),
            Codec.INT.fieldOf("steepest").forGetter(it -> it.steepest)).apply(place, HauntedPlace::new));

    private static final int WIDEST = 80;

    private final Holder<StructureTemplatePool> pool;
    private final int height, steepest;

    private HauntedPlace(StructureSettings settings, Holder<StructureTemplatePool> pool, int height, int steepest) {
        super(settings);
        this.pool = pool;
        this.height = height;
        this.steepest = steepest;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext world) {
        ChunkPos chunk = world.chunkPos();
        BlockPos start = new BlockPos(chunk.getMinBlockX(), height, chunk.getMinBlockZ());
        return JigsawPlacement.addPieces(world, pool, Optional.empty(), 1, start, false, Optional.of(Heightmap.Types.WORLD_SURFACE_WG), WIDEST)
                .flatMap(found -> {
                    StructurePiecesBuilder pieces = found.getPiecesBuilder();
                    return isGood(world, pieces.getBoundingBox()) ? Optional.of(new GenerationStub(found.position(), Either.right(pieces))) : Optional.empty();
                });
    }

    /** Looks at the ground in nine places: the corners, the sides and the middle. */
    private boolean isGood(GenerationContext world, BoundingBox box) {
        int lowest = Integer.MAX_VALUE, highest = Integer.MIN_VALUE;
        for (int i = 0; i < 9; i++) {
            int x = box.minX() + (box.getXSpan() - 1) * (i % 3) / 2, z = box.minZ() + (box.getZSpan() - 1) * (i / 3) / 2;
            int top = ground(world, x, z, Heightmap.Types.WORLD_SURFACE_WG);
            if (top != ground(world, x, z, Heightmap.Types.OCEAN_FLOOR_WG)) return false;
            lowest = Math.min(lowest, top);
            highest = Math.max(highest, top);
        }
        return highest - lowest <= steepest;
    }

    private static int ground(GenerationContext world, int x, int z, Heightmap.Types kind) {
        return world.chunkGenerator().getBaseHeight(x, z, kind, world.heightAccessor(), world.randomState());
    }

    @Override
    public StructureType<?> type() {
        return Quinta.HAUNTED_PLACE.get();
    }
}
