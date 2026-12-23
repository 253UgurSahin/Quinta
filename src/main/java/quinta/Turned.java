package quinta;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * For blocks with a front. Places are given as someone standing before that front sees them:
 * x to the right, y up and z towards them, in sixteenths of a block.
 */
final class Turned {
    private Turned() {}

    static Vec3 point(Direction front, double x, double y, double z) {
        double right = x / 16 - 0.5, forward = z / 16 - 0.5;
        Direction side = front.getCounterClockWise();
        return new Vec3(0.5 + right * side.getStepX() + forward * front.getStepX(), y / 16,
                0.5 + right * side.getStepZ() + forward * front.getStepZ());
    }

    /** One shape for each side the block can face. Each box is x, y, z of one corner and then of the other. */
    static Map<Direction, VoxelShape> shapes(double[]... boxes) {
        Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
        for (Direction front : Direction.Plane.HORIZONTAL) {
            VoxelShape shape = Shapes.empty();
            for (double[] b : boxes) {
                shape = Shapes.or(shape, Shapes.create(new AABB(point(front, b[0], b[1], b[2]), point(front, b[3], b[4], b[5]))));
            }
            shapes.put(front, shape);
        }
        return shapes;
    }
}
