package zelesta.topka.other.utils.aura;

import java.util.ArrayList;
import java.util.List;
import lombok.experimental.UtilityClass;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Blocks;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Vector2f;
import org.joml.Vector4f;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.math.MathUtil;

@Environment(EnvType.CLIENT)
@UtilityClass
public class CombatUtil implements IMinecraft {
    public static Vec3d getNearestPoint(LivingEntity entity) {
        Vec3d eyePos = mc.player.getEyePos();
        return new Vec3d(
            MathHelper.clamp(eyePos.x, entity.getBoundingBox().minX, entity.getBoundingBox().maxX),
            MathHelper.clamp(eyePos.y, entity.getBoundingBox().minY, entity.getBoundingBox().maxY),
            MathHelper.clamp(eyePos.z, entity.getBoundingBox().minZ, entity.getBoundingBox().maxZ)
        );
    }

    public static double[] calculateDirection(double d) {
        float[] movementFromKeys = getMovementFromKeys();
        return calculateDirection(movementFromKeys[0], movementFromKeys[1], d);
    }

    public static boolean nullCheck() {
        return mc.player == null || mc.world == null;
    }

    public static boolean isPlayerInWeb() {
        Box boundingBox = mc.player.getBoundingBox();
        BlockPos blockPos = mc.player.getBlockPos();
        return nearbyPositions(blockPos).stream().anyMatch(pos -> touchesCobweb(boundingBox, pos));
    }

    private static boolean touchesCobweb(Box box, BlockPos pos) {
        if (!mc.world.getBlockState(pos).isOf(Blocks.COBWEB)) {
            return false;
        } else {
            Box box2 = new Box(pos);
            return box.intersects(box2);
        }
    }

    private static List<BlockPos> nearbyPositions(BlockPos pos) {
        List<BlockPos> pos2 = new ArrayList<>();

        for (int i = pos.getX() - 2; i <= pos.getX() + 2; i++) {
            for (int j = pos.getY() - 1; j <= pos.getY() + 4; j++) {
                for (int k = pos.getZ() - 2; k <= pos.getZ() + 2; k++) {
                    pos2.add(new BlockPos(i, j, k));
                }
            }
        }

        return pos2;
    }

    public static double[] calculateDirection(float f, float f2, double d) {
        float yaw = mc.player.getYaw();
        if (f != 0.0F) {
            if (f2 > 0.0F) {
                yaw += f > 0.0F ? -45.0F : 45.0F;
            } else if (f2 < 0.0F) {
                yaw += f > 0.0F ? 45.0F : -45.0F;
            }

            f2 = 0.0F;
            f = f > 0.0F ? 1.0F : -1.0F;
        }

        double d2 = Math.sin(Math.toRadians(yaw + 90.0F));
        double d3 = Math.cos(Math.toRadians(yaw + 90.0F));
        double d4 = f * d * d3 + f2 * d * d2;
        double d5 = f * d * d2 - f2 * d * d3;
        return new double[]{d4, d5};
    }

    public static float[] getMovementFromKeys() {
        float f = 0.0F;
        float f2 = 0.0F;
        Window window = mc.getWindow();
        if (InputUtil.isKeyPressed(window, mc.options.forwardKey.getDefaultKey().getCode())) {
            f++;
        }

        if (InputUtil.isKeyPressed(window, mc.options.backKey.getDefaultKey().getCode())) {
            f--;
        }

        if (InputUtil.isKeyPressed(window, mc.options.leftKey.getDefaultKey().getCode())) {
            f2++;
        }

        if (InputUtil.isKeyPressed(window, mc.options.rightKey.getDefaultKey().getCode())) {
            f2--;
        }

        return new float[]{f, f2};
    }

    public static float calculateCorrectYawOffset(float f) {
        double x = mc.player.getX() - mc.player.lastX;
        double y = mc.player.getZ() - mc.player.lastZ;
        float f2 = (float)(x * x + y * y);
        float lastBodyYaw = mc.player.lastBodyYaw;
        float f3 = lastBodyYaw;
        if (f2 > 0.0025000002F) {
            f3 = (float)MathHelper.atan2(y, x) * 180.0F / (float) Math.PI - 90.0F;
        }

        if (mc.player != null && mc.player.handSwingProgress > 0.0F) {
            f3 = f;
        }

        float value = MathHelper.wrapDegrees(f - (lastBodyYaw + MathHelper.wrapDegrees(f3 - lastBodyYaw) * 0.3F));
        value = MathHelper.clamp(value, -15.0F, 15.0F);
        lastBodyYaw = f - value;
        if (value * value > 2500.0F) {
            lastBodyYaw += value * 0.2F;
        }

        return lastBodyYaw;
    }

    public static boolean collideWith(LivingEntity entity, float x) {
        Box boundingBox = mc.player.getBoundingBox();
        Box box = entity.getBoundingBox().expand(x, 0.0, x);
        return boundingBox.maxX > box.minX
            && boundingBox.maxY > box.minY
            && boundingBox.maxZ > box.minZ
            && boundingBox.minX < box.maxX
            && boundingBox.minY < box.maxY
            && boundingBox.minZ < box.maxZ;
    }

    public static float getAngleDiff(float f, float f2) {
        float f3 = f - f2;

        while (f3 <= -180.0F) {
            f3 += 360.0F;
        }

        while (f3 > 180.0F) {
            f3 -= 360.0F;
        }

        return Math.abs(f3);
    }

    public static BlockHitResult raycast(Vec3d start, Vec3d end, ShapeType shapeType, Entity entity) {
        return mc.world.raycast(new RaycastContext(start, end, shapeType, FluidHandling.NONE, entity));
    }

    public static Rotation getOffset(Rotation rotation, float f) {
        float f2 = 3.0F;
        float f3 = 1.0F - (float)Math.cos(f * Math.PI);
        float f4 = Math.signum(rotation.getYaw());
        float f5 = Math.signum(rotation.getPitch());
        float yaw = 0.0F;
        float pitch = 0.0F;
        boolean flag = Math.abs(rotation.getYaw()) < 1.5F && Math.abs(rotation.getYaw()) > 10.0F;
        if (flag) {
            yaw = f5 * f2 * (1.0F - f);
            pitch = 0.0F;
        } else if (f5 > 0.0F && f4 >= 0.0F) {
            yaw = -f2 * (1.0F - f);
            pitch = -f2 * f3;
        } else if (f5 > 0.0F && f4 < 0.0F) {
            yaw = f2 * (1.0F - f);
            pitch = -f2 * f3;
        } else if (f5 < 0.0F && f4 >= 0.0F) {
            yaw = -f2 * (1.0F - f);
            pitch = f2 * f3;
        } else if (f5 < 0.0F && f4 < 0.0F) {
            yaw = f2 * (1.0F - f);
            pitch = f2 * f3;
        }

        return new Rotation(yaw, pitch);
    }

    public static double getStrictDistance(Entity entity) {
        return getClosestVec(entity).length();
    }

    public static double getStrictDistance(Box box) {
        Vec3d eyePos = mc.player.getEyePos();
        return getClosestVec(eyePos, box).subtract(eyePos).length();
    }

    public static Rotation cameraAngle() {
        return new Rotation(mc.player.getYaw(), mc.player.getPitch());
    }

    public static float interpolate(double d, double d2, double d3) {
        return (float)(d + (d2 - d) * d3);
    }

    public static boolean validDistance(Entity entity, float f, boolean flag) {
        return getStrictDistance(entity) < f;
    }

    public static Vec3d getClosestVec(Entity entity) {
        Vec3d eyePos = mc.player.getEyePos();
        return getClosestVec(eyePos, entity).subtract(eyePos);
    }

    public static Vec3d getClosestVec(Vec3d vec, Box box) {
        return new Vec3d(
            MathUtil.clamp(vec.x, box.minX, box.maxX),
            MathUtil.clamp(vec.y, box.minY, box.maxY),
            MathUtil.clamp(vec.z, box.minZ, box.maxZ)
        );
    }

    public static Vec3d getClosestVec(Vec3d vec, Entity entity) {
        return getClosestVec(vec, entity.getBoundingBox());
    }

    public static Vec3d getVector4(LivingEntity entity) {
        double max = entity.getWidth() / 2.0F;
        double d = MathHelper.clamp(entity.getY() - 6.0, 0.0, (double)entity.getHeight());
        double d2 = MathHelper.clamp(mc.player.getX() - entity.getX(), -max, max);
        double d3 = MathHelper.clamp(mc.player.getZ() - entity.getZ(), -max, max);
        return new Vec3d(
            entity.getX() - mc.player.getX() + d2, entity.getY() - mc.player.getY() - 0.8F, entity.getZ() - mc.player.getZ() + d3
        );
    }

    public static Vec3d getVector3(LivingEntity entity) {
        double d = MathHelper.clamp(entity.getY() - entity.getY(), 0.0, (double)entity.getHeight());
        double d2 = MathHelper.clamp(mc.player.getX() - entity.getX(), 0.0, 0.0);
        double d3 = MathHelper.clamp(mc.player.getZ() - entity.getZ(), 0.0, 0.0);
        return new Vec3d(
            entity.getX() - mc.player.getX() + d2, entity.getY() - mc.player.getY() - 0.8F, entity.getZ() - mc.player.getZ() + d3
        );
    }

    public static Vec2f getVecTAKSA1(Vec3d vec) {
        double getX = vec.getX();
        double getY = vec.getY();
        double getZ = vec.getZ();
        double d4 = getX - mc.player.getX();
        double d5 = getY - (mc.player.getY() + mc.player.getEyeHeight(mc.player.getPose()));
        double d6 = getZ - mc.player.getZ();
        double d7 = Math.sqrt(d4 * d4 + d6 * d6);
        float x = (float)Math.toDegrees(Math.atan2(d6, d4)) - 90.0F;
        float y = (float)(-Math.toDegrees(Math.atan2(d5, d7)));
        return new Vec2f(x, y);
    }

    public static float wrapAngleTo180(float f) {
        f %= 360.0F;
        if (f >= 180.0F) {
            f -= 360.0F;
        }

        if (f < -180.0F) {
            f += 360.0F;
        }

        return f;
    }

    public static Vec3d getVector2(LivingEntity entity) {
        double d = MathHelper.clamp(entity.getEyeY() - entity.getY(), 0.0, (double)entity.getHeight());
        double d2 = MathHelper.clamp(mc.player.getX() - entity.getX(), 0.0, 0.0);
        double d3 = MathHelper.clamp(mc.player.getZ() - entity.getZ(), 0.0, 0.0);
        return new Vec3d(
            entity.getX() - mc.player.getX() + d2, entity.getY() - mc.player.getEyeY() + d, entity.getZ() - mc.player.getZ() + d3
        );
    }

    public static Vec3d getVector(LivingEntity entity) {
        double max = entity.getWidth() / 2.0F;
        double d = MathHelper.clamp(entity.getEyeY() - entity.getY(), 0.0, (double)entity.getHeight());
        double d2 = MathHelper.clamp(mc.player.getX() - entity.getX(), -max, max);
        double d3 = MathHelper.clamp(mc.player.getZ() - entity.getZ(), -max, max);
        return new Vec3d(
            entity.getX() - mc.player.getX() + d2, entity.getY() - mc.player.getEyeY() + d, entity.getZ() - mc.player.getZ() + d3
        );
    }

    public static double direction(float f, float f2, float f3) {
        if (f2 < 0.0F) {
            f += 180.0F;
        }

        float f4 = 1.0F;
        if (f2 < 0.0F) {
            f4 = -0.5F;
        }

        if (f2 > 0.0F) {
            f4 = 0.5F;
        }

        if (f3 > 0.0F) {
            f -= 90.0F * f4;
        }

        if (f3 < 0.0F) {
            f += 90.0F * f4;
        }

        return Math.toRadians(f);
    }

    public static Vec3d getClosestTargetPoint(Vec3d vec, Entity o, float f) {
        if (o == null) {
            return Vec3d.ZERO;
        } else {
            Box expand = o.getBoundingBox().expand(-f);
            Vec3d center = expand.getCenter();
            Vec3d vec2 = null;
            double maxValue = Double.MAX_VALUE;

            for (double d = 0.0; d <= (expand.maxX - expand.minX) / 2.0; d += 0.1) {
                for (double d2 = 0.0; d2 <= (expand.maxY - expand.minY) / 2.0; d2 += 0.1) {
                    for (double d3 = 0.0; d3 <= (expand.maxZ - expand.minZ) / 2.0; d3 += 0.1) {
                        for (int i : new int[]{-1, 1}) {
                            for (int i2 : new int[]{-1, 1}) {
                                for (int i3 : new int[]{-1, 1}) {
                                    double x = center.x + i * d;
                                    double y = center.y + i2 * d2;
                                    double z = center.z + i3 * d3;
                                    Vec3d vec3 = new Vec3d(x, y, z);
                                    Vector2f vector2f = calculate(vec3);
                                    if (RayTraceUtil.calculateRayTrace(6.0, vector2f.x, vector2f.y, mc.player, false) instanceof EntityHitResult entityHitResult
                                        && entityHitResult.getEntity().equals(o)) {
                                        double distanceTo = vec.distanceTo(vec3);
                                        if (distanceTo < maxValue) {
                                            maxValue = distanceTo;
                                            vec2 = vec3;
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (vec2 != null) {
                return vec2;
            } else {
                double x2 = MathUtil.clamp(vec.x, expand.minX, expand.maxX);
                double y2 = MathUtil.clamp(vec.y, expand.minY, expand.maxY);
                double z2 = MathUtil.clamp(vec.z, expand.minZ, expand.maxZ);
                return new Vec3d(x2, y2, z2);
            }
        }
    }

    public static Vector2f calculate(Vec3d vec) {
        return calculate(mc.player.getEntityPos().add(0.0, mc.player.getEyeY(), 0.0), vec);
    }

    public static Vector2f calculate(Vec3d vec, Vec3d vec2) {
        Vec3d vec3 = vec2.subtract(vec);
        double x = Math.hypot(vec3.x, vec3.z);
        float f = (float)(MathHelper.atan2(vec3.z, vec3.x) * (180.0 / Math.PI)) - 90.0F;
        float f2 = (float)(-(MathHelper.atan2(vec3.y, x) * (180.0 / Math.PI)));
        return new Vector2f(f, f2);
    }

    public static Vec3d getClosestTargetPoint(Entity entity) {
        float tickProgress = mc.getRenderTickCounter().getTickProgress(false);
        return getClosestTargetPoint(mc.player.getCameraPosVec(tickProgress), entity, Math.min(entity.getWidth(), entity.getHeight()) / 4.0F);
    }

    public static Vector4f calculateRotationFromCamera(LivingEntity entity) {
        float tickProgress = mc.getRenderTickCounter().getTickProgress(false);
        Vec3d cameraPosVec = mc.player.getCameraPosVec(tickProgress);
        Vec3d vec = getClosestTargetPoint(entity).subtract(cameraPosVec);
        float f = MathHelper.wrapDegrees((float)(Math.toDegrees(Math.atan2(vec.z, vec.x)) - 90.0));
        float f2 = (float)(-Math.toDegrees(Math.atan2(vec.y, Math.sqrt(vec.x * vec.x + vec.z * vec.z))));
        float f3 = MathHelper.wrapDegrees(f - mc.player.getYaw());
        float f4 = f2 - mc.player.getPitch();
        return new Vector4f(f, f2, f3, f4);
    }

    public static double calculateFOVFromCamera(LivingEntity entity) {
        Vector4f rotationFromCamera = calculateRotationFromCamera(entity);
        float z = rotationFromCamera.z;
        float w = rotationFromCamera.w;
        return Math.sqrt(z * z + w * w);
    }

    public static Vec3d aimOffset(LivingEntity entity, double d, boolean flag) {
        if (mc.player != null && entity != null) {
            Vec3d eyePos = mc.player.getEyePos();
            Box boundingBox = entity.getBoundingBox();
            boolean holdingMace = MaceUtil.isHoldingMace();
            Vec3d start = holdingMace ? eyePos.add(mc.player.getVelocity()) : eyePos;
            Vec3d eyePos2 = entity.getEyePos();
            double distanceTo = start.distanceTo(eyePos2);
            double value = holdingMace && distanceTo > 3.0 ? eyePos2.y : start.y;
            double d3 = holdingMace ? Math.min(distanceTo, 3.0) : distanceTo;
            double y = MathHelper.lerp(
                MathHelper.clamp(d3 / 3.0, 0.0, 1.0), boundingBox.minY, MathHelper.clamp(value, boundingBox.minY, boundingBox.maxY)
            );
            Vec3d vec = new Vec3d((boundingBox.minX + boundingBox.maxX) * 0.5, y, (boundingBox.minZ + boundingBox.maxZ) * 0.5);
            List<Vec3d> vecs = new ArrayList<>();
            vecs.add(vec);
            double[] doubles = new double[]{0.0, 0.125, 0.25, 0.375, 0.5, 0.625, 0.75, 0.875, 1.0};

            for (double delta : doubles) {
                for (double delta2 : doubles) {
                    for (double delta3 : doubles) {
                        boolean flag2 = delta == 0.0 || delta == 1.0 || delta2 == 0.0 || delta2 == 1.0 || delta3 == 0.0 || delta3 == 1.0;
                        if (flag2) {
                            vecs.add(
                                new Vec3d(
                                    MathHelper.lerp(delta, boundingBox.minX, boundingBox.maxX),
                                    MathHelper.lerp(delta2, boundingBox.minY, boundingBox.maxY),
                                    MathHelper.lerp(delta3, boundingBox.minZ, boundingBox.maxZ)
                                )
                            );
                        }
                    }
                }
            }

            for (double d4 : new double[]{0.0, 0.2}) {
                List<Vec3d> vecs2 = new ArrayList<>();

                for (Vec3d end : vecs) {
                    if ((holdingMace || !(start.distanceTo(end) > d + d4)) && visibleFrom(start, end)) {
                        vecs2.add(end);
                    }
                }

                if (!vecs2.isEmpty()) {
                    Vec3d zero = Vec3d.ZERO;

                    for (Vec3d vec4 : vecs2) {
                        zero = zero.add(vec4);
                    }

                    zero = zero.multiply(1.0 / vecs2.size());
                    Vec3d vec5 = vecs2.get(0);
                    double maxValue = Double.MAX_VALUE;

                    for (Vec3d vec6 : vecs2) {
                        double distanceTo2 = vec6.distanceTo(zero);
                        if (distanceTo2 < maxValue) {
                            maxValue = distanceTo2;
                            vec5 = vec6;
                        }
                    }

                    return vec5.subtract(start);
                }

                if (flag) {
                    Vec3d vec7 = null;
                    double maxValue2 = Double.MAX_VALUE;

                    for (Vec3d vec8 : vecs) {
                        if (holdingMace || !(start.distanceTo(vec8) > d + d4)) {
                            double distanceTo3 = start.distanceTo(vec8);
                            if (distanceTo3 < maxValue2) {
                                maxValue2 = distanceTo3;
                                vec7 = vec8;
                            }
                        }
                    }

                    if (vec7 != null) {
                        return vec7.subtract(start);
                    }
                }
            }

            return Vec3d.ZERO;
        } else {
            return Vec3d.ZERO;
        }
    }

    public static boolean visibleFrom(Vec3d start, Vec3d end) {
        BlockHitResult blockHitResult = mc.world.raycast(new RaycastContext(start, end, ShapeType.COLLIDER, FluidHandling.NONE, mc.player));
        return blockHitResult.getType() == Type.MISS;
    }

    public static boolean canCritEnvironment() {
        return mc.player != null && mc.world != null
            ? !mc.player.hasStatusEffect(StatusEffects.LEVITATION)
                && !mc.player.hasStatusEffect(StatusEffects.BLINDNESS)
                && !mc.player.isTouchingWater()
                && !mc.player.isInLava()
                && !mc.player.getAbilities().flying
                && !mc.player.isGliding()
                && !mc.player.isClimbing()
                && !mc.player.hasVehicle()
                && !mc.world.getStatesInBoxIfLoaded(mc.player.getBoundingBox()).anyMatch(state -> state.isOf(Blocks.COBWEB))
            : false;
    }

    public static boolean canCrit() {
        return mc.player != null && canCritEnvironment() && mc.player.fallDistance > 0.0 && !mc.player.isOnGround();
    }

    public static float smoothRotation(float f, float f2, float value) {
        float f3 = MathHelper.clamp(value, 0.0F, 1.0F);
        float f4 = MathHelper.wrapDegrees(f2 - f);
        if (Math.abs(f4) < 0.5F) {
            return f2;
        } else {
            float f5 = MathHelper.wrapDegrees(f + f4 * f3);
            float f6 = GcdUtil.applyGCD(f5, f);
            float f7 = MathHelper.wrapDegrees(f2 - f6);
            return Math.abs(f7) < 0.5F ? f2 : f6;
        }
    }
}
