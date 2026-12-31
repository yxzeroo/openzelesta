package zelesta.topka.other.utils.player;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class PlacementFinder implements IMinecraft {
    private static final double MIN_FACE_OFFSET = 0.15;
    private static final double MAX_FACE_OFFSET = 0.85;
    private static final double FACE_SAMPLE_STEP = 0.1;
    private static final Direction[] DIRECTIONS = new Direction[]{
        Direction.UP, Direction.DOWN, Direction.EAST, Direction.WEST, Direction.NORTH, Direction.SOUTH
    };

    private PlacementFinder() {
    }

    public static BlockHitResult find(BlockPos pos, String text, float f, float f2, Predicate<BlockPos> predicate) {
        Vec3d eyePos = mc.player.getEyePos();
        if (text.equalsIgnoreCase("AirPlace")) {
            return airPlaceHit(pos, eyePos, f);
        } else {
            boolean flag = text.equalsIgnoreCase("GRIM");
            boolean flag2 = flag || text.equalsIgnoreCase("Strict");

            for (Direction side : DIRECTIONS) {
                BlockPos blockPos = pos.offset(side.getOpposite());
                if (!mc.world.getBlockState(blockPos).isReplaceable() || predicate.test(blockPos)) {
                    if (flag2) {
                        List<Direction> list = visibleSides(blockPos, eyePos);
                        if (list.isEmpty()) {
                            return null;
                        }

                        if (!list.contains(side)) {
                            continue;
                        }
                    }

                    Vec3d vec3d = pickHitPoint(side, blockPos, eyePos, f, f2, flag);
                    if (vec3d != null) {
                        return new BlockHitResult(vec3d, side, blockPos, false);
                    }
                }
            }

            return null;
        }
    }

    private static BlockHitResult airPlaceHit(BlockPos pos, Vec3d start, float f) {
        BlockHitResult blockHitResult = VoxelShapes.fullCube().raycast(start, pos.toCenterPos(), pos);
        return blockHitResult != null && !(start.squaredDistanceTo(blockHitResult.getPos()) > f * f) ? blockHitResult : null;
    }

    private static List<Direction> visibleSides(BlockPos pos, Vec3d vec) {
        Vec3d centerPos = pos.toCenterPos();
        List<Direction> directions = new ArrayList<>();
        if (vec.x - (centerPos.x + 0.5) > 0.0 && isReplaceable(pos.east())) {
            directions.add(Direction.EAST);
        }

        if (vec.x - (centerPos.x - 0.5) < 0.0 && isReplaceable(pos.west())) {
            directions.add(Direction.WEST);
        }

        if (vec.z - (centerPos.z + 0.5) > 0.0 && isReplaceable(pos.south())) {
            directions.add(Direction.SOUTH);
        }

        if (vec.z - (centerPos.z - 0.5) < 0.0 && isReplaceable(pos.north())) {
            directions.add(Direction.NORTH);
        }

        if (vec.y - (centerPos.y + 0.5) > 0.0 && isReplaceable(pos.up())) {
            directions.add(Direction.UP);
        }

        if (vec.y - (centerPos.y - 0.5) < 0.0 && isReplaceable(pos.down())) {
            directions.add(Direction.DOWN);
        }

        return directions;
    }

    private static boolean isReplaceable(BlockPos pos) {
        return mc.world.getBlockState(pos).isReplaceable();
    }

    private static Vec3d pickHitPoint(Direction direction, BlockPos pos, Vec3d start, float f, float f2, boolean flag) {
        double d = switch (direction) {
            case DOWN, WEST, NORTH -> 0.0;
            default -> 1.0;
        };
        List<Vec3d> vecs = new ArrayList<>();

        for (double d2 = 0.15; d2 < 0.85; d2 += 0.1) {
            for (double d3 = 0.15; d3 < 0.85; d3 += 0.1) {
                Vec3d end = switch (direction.getAxis()) {
                    case X -> new Vec3d(pos.getX() + d, pos.getY() + d2, pos.getZ() + d3);
                    case Y -> new Vec3d(pos.getX() + d2, pos.getY() + d, pos.getZ() + d3);
                    case Z -> new Vec3d(pos.getX() + d2, pos.getY() + d3, pos.getZ() + d);
                };
                if (!isObstructed(end, pos, start, f, f2)) {
                    vecs.add(end);
                }
            }
        }

        if (vecs.isEmpty()) {
            return null;
        } else if (flag) {
            return vecs.get(ThreadLocalRandom.current().nextInt(vecs.size()));
        } else {
            Vec3d vec = vecs.get(0);

            for (Vec3d vec4 : vecs) {
                if (start.squaredDistanceTo(vec4) < start.squaredDistanceTo(vec)) {
                    vec = vec4;
                }
            }

            return vec;
        }
    }

    private static boolean isObstructed(Vec3d end, BlockPos o, Vec3d start, float f, float f2) {
        BlockHitResult blockHitResult = mc.world.raycast(new RaycastContext(start, end, ShapeType.COLLIDER, FluidHandling.NONE, mc.player));
        double squaredDistanceTo = start.squaredDistanceTo(end);
        return blockHitResult.getType() == Type.BLOCK && !blockHitResult.getBlockPos().equals(o) && squaredDistanceTo > f2 * f2 ? true : squaredDistanceTo > f * f;
    }
}
