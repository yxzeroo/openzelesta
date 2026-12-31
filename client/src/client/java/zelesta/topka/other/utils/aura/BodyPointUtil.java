package zelesta.topka.other.utils.aura;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class BodyPointUtil implements IMinecraft {
    private static final double EPSILON = 1.0E-7;
    private static final int HORIZONTAL_SAMPLES = 5;
    private static final int VERTICAL_SAMPLES = 7;

    private BodyPointUtil() {
    }

    public static boolean rotationIntersectsTarget(
        LivingEntity entity, float yaw, float pitch, double d, double d2, double d3, boolean flag
    ) {
        return rotationIntersectsTarget(mc.player.getEyePos(), entity, yaw, pitch, d, d2, d3, flag);
    }

    public static boolean rotationIntersectsTarget(
        Vec3d pos, LivingEntity entity, float yaw, float pitch, double d, double d2, double d3, boolean flag
    ) {
        double value = d + d3;
        Vec3d to = pos.add(Vec3d.fromPolar(pitch, yaw).multiply(value));
        Box expand = entity.getBoundingBox().expand(entity.getTargetingMargin());
        if (expand.squaredMagnitude(pos) <= 1.0E-7) {
            return d2 - d3 <= 1.0E-7;
        } else {
            Optional<Vec3d> optional = expand.raycast(pos, to);
            if (optional.isEmpty()) {
                return false;
            } else {
                Vec3d end = optional.get();
                double distanceTo = end.distanceTo(pos);
                return !(distanceTo > value + 1.0E-7) && !(distanceTo < d2 - d3 - 1.0E-7) ? flag || isBlockPathClear(pos, end) : false;
            }
        }
    }

    public static boolean hits(LivingEntity entity, float yaw, float pitch, double d, boolean flag) {
        return rotationIntersectsTarget(entity, yaw, pitch, d, 0.0, 0.0, flag);
    }

    public static boolean hits(Vec3d pos, LivingEntity entity, float yaw, float pitch, double d, boolean flag) {
        return rotationIntersectsTarget(pos, entity, yaw, pitch, d, 0.0, 0.0, flag);
    }

    public static Rotation nearestHitRotation(LivingEntity entity, Vec3d pos, float yaw2, float pitch2, double d, boolean flag, double d2) {
        Box boundingBox = entity.getBoundingBox();
        Box box = boundingBox.expand(
            -Math.min(d2, boundingBox.getLengthX() * 0.25), -Math.min(d2, boundingBox.getLengthY() * 0.25), -Math.min(d2, boundingBox.getLengthZ() * 0.25)
        );
        if (box.contains(pos)) {
            return new Rotation(yaw2, pitch2);
        } else {
            float yaw = nearestYawToBox(pos, box, yaw2);
            float pitch = clampPitchToBox(pos, box, yaw, pitch2);
            Optional<Vec3d> optional = box.raycast(pos, pos.add(Vec3d.fromPolar(pitch, yaw).multiply(d + 1.0)));
            if (optional.isPresent() && isReachable(pos, optional.get(), d, flag)) {
                return new Rotation(yaw2 + MathHelper.wrapDegrees(yaw - yaw2), pitch);
            } else {
                Vec3d vec3d = centralReachablePoint(box, pos, d, flag);
                if (vec3d == null) {
                    return null;
                } else {
                    Rotation rotation = Rotation.between(pos, vec3d);
                    return new Rotation(yaw2 + MathHelper.wrapDegrees(rotation.yaw - yaw2), rotation.pitch);
                }
            }
        }
    }

    private static Vec3d centralReachablePoint(Box box, Vec3d start, double d, boolean flag) {
        List<Vec3d> vecs = new ArrayList<>(175);
        Vec3d zero = Vec3d.ZERO;

        for (int i = 0; i < 5; i++) {
            for (int j = 0; j < 7; j++) {
                for (int k = 0; k < 5; k++) {
                    Vec3d end = new Vec3d(
                        MathHelper.lerp(i / 4.0, box.minX, box.maxX),
                        MathHelper.lerp(j / 6.0, box.minY, box.maxY),
                        MathHelper.lerp(k / 4.0, box.minZ, box.maxZ)
                    );
                    if (isReachable(start, end, d, flag)) {
                        vecs.add(end);
                        zero = zero.add(end);
                    }
                }
            }
        }

        if (vecs.isEmpty()) {
            return null;
        } else {
            Vec3d vec = zero.multiply(1.0 / vecs.size());
            return vecs.stream().min(Comparator.comparingDouble(vec::squaredDistanceTo)).orElse(null);
        }
    }

    private static float nearestYawToBox(Vec3d vec, Box box, float f) {
        if (vec.x >= box.minX && vec.x <= box.maxX && vec.z >= box.minZ && vec.z <= box.maxZ) {
            return f;
        } else {
            float[] floats = new float[]{
                yawTo(vec, box.minX, box.minZ),
                yawTo(vec, box.minX, box.maxZ),
                yawTo(vec, box.maxX, box.minZ),
                yawTo(vec, box.maxX, box.maxZ)
            };
            Arrays.sort(floats);
            int i = 0;
            float f2 = floats[0] + 360.0F - floats[3];

            for (int j = 1; j < floats.length; j++) {
                float f3 = floats[j] - floats[j - 1];
                if (f3 > f2) {
                    f2 = f3;
                    i = j;
                }
            }

            float f4 = floats[i];
            float f5 = floats[(i + floats.length - 1) % floats.length];
            float positiveAngle2 = positiveAngle(f5 - f4);
            float positiveAngle3 = positiveAngle(f - f4);
            if (positiveAngle3 <= positiveAngle2) {
                return f;
            } else {
                return positiveAngle3 - positiveAngle2 <= 360.0F - positiveAngle3 ? f5 : f4;
            }
        }
    }

    private static float clampPitchToBox(Vec3d vec, Box box, float yaw, float value) {
        Vec3d vec2 = Vec3d.fromPolar(0.0F, yaw);
        double[] doubles = slabRange(vec.x, vec2.x, box.minX, box.maxX);
        double[] doubles2 = slabRange(vec.z, vec2.z, box.minZ, box.maxZ);
        if (doubles != null && doubles2 != null) {
            double d = Math.max(0.0, Math.max(doubles[0], doubles2[0]));
            double d2 = Math.min(doubles[1], doubles2[1]);
            if (d2 < d) {
                return value;
            } else {
                float maxValue = Float.MAX_VALUE;
                float max = -Float.MAX_VALUE;

                for (double d3 : new double[]{Math.max(d, 1.0E-7), Math.max(d2, 1.0E-7)}) {
                    for (double d4 : new double[]{box.minY - vec.y, box.maxY - vec.y}) {
                        float f = (float)(-Math.toDegrees(Math.atan2(d4, d3)));
                        maxValue = Math.min(maxValue, f);
                        max = Math.max(max, f);
                    }
                }

                return MathHelper.clamp(value, maxValue, max);
            }
        } else {
            return value;
        }
    }

    private static double[] slabRange(double d, double d2, double d3, double d4) {
        if (!(Math.abs(d2) < 1.0E-7)) {
            double d5 = (d3 - d) / d2;
            double d6 = (d4 - d) / d2;
            return new double[]{Math.min(d5, d6), Math.max(d5, d6)};
        } else {
            return d >= d3 && d <= d4 ? new double[]{0.0, Double.MAX_VALUE} : null;
        }
    }

    private static float yawTo(Vec3d vec, double d, double d2) {
        return MathHelper.wrapDegrees((float)Math.toDegrees(Math.atan2(d2 - vec.z, d - vec.x)) - 90.0F);
    }

    private static float positiveAngle(float f) {
        float f2 = f % 360.0F;
        return f2 < 0.0F ? f2 + 360.0F : f2;
    }

    public static Vec3d findAimPoint(LivingEntity entity, Vec3d vec, double d, boolean flag, Vec3d vec2) {
        Vec3d eyePos = mc.player.getEyePos();
        Box expand = entity.getBoundingBox().offset(vec.subtract(entity.getEntityPos())).expand(entity.getTargetingMargin());
        double d2 = d * d;
        if (expand.squaredMagnitude(eyePos) <= 1.0E-7) {
            Vec3d center = expand.getCenter();
            return center.squaredDistanceTo(eyePos) <= 1.0E-7
                ? eyePos.add(Vec3d.fromPolar(mc.player.getPitch(), mc.player.getYaw()).multiply(0.01))
                : center;
        } else {
            double d3 = vec.y + entity.getStandingEyeHeight();
            double d4 = MathHelper.clamp(d3 - 0.15, expand.minY + 0.1, expand.maxY - 0.1);
            Vec3d end = new Vec3d(
                MathHelper.clamp((expand.minX + expand.maxX) * 0.5 + vec2.x * 0.25, expand.minX, expand.maxX),
                MathHelper.clamp(d4 + vec2.y * 0.25, expand.minY, expand.maxY),
                MathHelper.clamp((expand.minZ + expand.maxZ) * 0.5 + vec2.z * 0.25, expand.minZ, expand.maxZ)
            );
            if (isVisibleWithin(eyePos, end, d2, flag)) {
                return end;
            } else {
                List<Vec3d> vecs = candidatePoints(expand, eyePos, d3);
                vecs.sort(Comparator.comparingDouble(end::squaredDistanceTo));

                for (Vec3d vec4 : vecs) {
                    if (isVisibleWithin(eyePos, vec4, d2, flag)) {
                        return vec4;
                    }
                }

                return centralReachablePoint(expand, eyePos, d, flag);
            }
        }
    }

    public static Vec3d findAimPointOr(LivingEntity entity, double d, boolean flag, Vec3d vec) {
        Vec3d aimPoint = findAimPoint(entity, entity.getEntityPos(), d, flag, Vec3d.ZERO);
        return aimPoint != null ? aimPoint : vec;
    }

    public static Vec3d bestColumnPoint(Box box, double d, boolean flag, float f, float f2) {
        Vec3d eyePos = mc.player.getEyePos();
        double d2 = box.getLengthY() / 10.0;
        if (d2 <= 1.0E-6) {
            return null;
        } else {
            Vec3d center = box.getCenter();
            Vec3d vec = null;
            double maxValue = Double.MAX_VALUE;

            for (double minY = box.minY; minY <= box.maxY; minY += d2) {
                Vec3d end = new Vec3d(center.x, minY, center.z);
                if (isReachable(eyePos, end, d, flag)) {
                    double d3 = rotationDistance(eyePos, end, f, f2);
                    if (d3 < maxValue) {
                        maxValue = d3;
                        vec = end;
                    }
                }
            }

            return vec;
        }
    }

    public static boolean isReachable(Vec3d start, Vec3d end, double d, boolean flag) {
        return start.distanceTo(end) <= d && (flag || CombatUtil.visibleFrom(start, end));
    }

    private static double rotationDistance(Vec3d vec, Vec3d vec2, float f, float f2) {
        Vec3d vec3 = vec2.subtract(vec);
        double d = Math.hypot(vec3.x, vec3.z);
        if (d < 1.0E-5) {
            return Double.MAX_VALUE;
        } else {
            float f3 = (float)Math.toDegrees(Math.atan2(vec3.z, vec3.x)) - 90.0F;
            float f4 = MathHelper.clamp((float)(-Math.toDegrees(Math.atan2(vec3.y, d))), -90.0F, 90.0F);
            return Math.hypot(MathHelper.wrapDegrees(f3 - f), f4 - f2);
        }
    }

    public static boolean isBlockPathClear(Vec3d start, Vec3d end) {
        BlockHitResult blockHitResult = mc.world.raycast(new RaycastContext(start, end, ShapeType.OUTLINE, FluidHandling.NONE, mc.player));
        return blockHitResult.getType() == Type.MISS || blockHitResult.getPos().squaredDistanceTo(start) + 1.0E-7 >= end.squaredDistanceTo(start);
    }

    private static boolean isVisibleWithin(Vec3d start, Vec3d end, double d, boolean flag) {
        return end.squaredDistanceTo(start) <= d + 1.0E-7 && (flag || isBlockPathClear(start, end));
    }

    private static List<Vec3d> candidatePoints(Box box, Vec3d vec, double value) {
        double x = (box.minX + box.maxX) * 0.5;
        double y = (box.minY + box.maxY) * 0.5;
        double z = (box.minZ + box.maxZ) * 0.5;
        List<Vec3d> vecs = new ArrayList<>(7);
        vecs.add(box.getCenter());
        vecs.add(new Vec3d(x, MathHelper.clamp(value, box.minY, box.maxY), z));
        vecs.add(new Vec3d(vec.x, box.minY + (box.maxY - box.minY) * 0.75, vec.z));
        vecs.add(new Vec3d(box.minX, y, box.minZ));
        vecs.add(new Vec3d(box.maxX, y, box.maxZ));
        vecs.add(new Vec3d(box.minX, y, box.maxZ));
        vecs.add(new Vec3d(box.maxX, y, box.minZ));
        return vecs;
    }
}
