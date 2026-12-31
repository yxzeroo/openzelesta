package zelesta.topka.other.utils.other;

import lombok.experimental.UtilityClass;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Frustum;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4d;
import org.joml.Vector4f;
import zelesta.topka.features.module.impl.movement.Speed;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.render.RenderUtil;

@Environment(EnvType.CLIENT)
@UtilityClass
public class ProjectionUtil implements IMinecraft {
    private static final double NEAR_PLANE = 0.05;
    private static final Matrix4d WORLD_MATRIX = new Matrix4d();
    private static final Matrix4d VIEW_PROJECTION_MATRIX = new Matrix4d();
    private static final Matrix4d MODEL_VIEW_MATRIX = new Matrix4d();
    private static final double[] CORNER_CLIP_X = new double[8];
    private static final double[] DOUBLES2 = new double[8];
    private static final double[] DOUBLES3 = new double[8];
    private static final double[] DOUBLES4 = new double[8];
    private static final int[] BOX_EDGES = new int[]{0, 1, 0, 2, 1, 3, 2, 3, 4, 5, 4, 6, 5, 7, 6, 7, 0, 4, 1, 5, 2, 6, 3, 7};

    public static Vec3d worldSpaceToScreenSpace(Vec3d vec) {
        Camera camera = mc.getEntityRenderDispatcher().camera;
        if (camera == null) {
            return Vec3d.ZERO;
        } else {
            int framebufferHeight = mc.getWindow().getFramebufferHeight();
            int[] ints = new int[]{0, 0, mc.getWindow().getFramebufferWidth(), framebufferHeight};
            Vector3f vector3f = new Vector3f();
            double d = vec.x - camera.getCameraPos().x;
            double d2 = vec.y - camera.getCameraPos().y;
            double d3 = vec.z - camera.getCameraPos().z;
            Vector4f vector4f = new Vector4f((float)d, (float)d2, (float)d3, 1.0F);
            vector4f.mul(RenderUtil.Matrices.lastWorldSpaceMatrix);
            Matrix4f matrix4f = new Matrix4f(RenderUtil.Matrices.lastProjMat);
            Matrix4f matrix4f2 = new Matrix4f(RenderUtil.Matrices.lastModMat);
            matrix4f.mul(matrix4f2).project(vector4f.x(), vector4f.y(), vector4f.z(), ints, vector3f);
            return new Vec3d(vector3f.x / 2.0, (framebufferHeight - vector3f.y) / 2.0, vector3f.z);
        }
    }

    private static double viewDepth(double d, double d2, double d3) {
        return -(WORLD_MATRIX.m02() * d + WORLD_MATRIX.m12() * d2 + WORLD_MATRIX.m22() * d3 + WORLD_MATRIX.m32());
    }

    public static double getDistanceToGround() {
        if (mc.player != null && mc.world != null) {
            for (double d = mc.player.getY(); d > 0.0; d -= 0.1) {
                if (!mc.world.getBlockState(mc.player.getBlockPos().down((int)(mc.player.getY() - d + 1.0))).isAir()) {
                    return mc.player.getY() - d;
                }
            }

            return 256.0;
        } else {
            return 256.0;
        }
    }

    public static Vec3d interpolate(Entity entity) {
        float tickProgress = mc.getRenderTickCounter().getTickProgress(true);
        return entity.getLerpedPos(tickProgress);
    }

    public static Vec3d interpolate(Entity entity, float deltaTicks) {
        return entity.getLerpedPos(deltaTicks);
    }

    public static Vector4d getVector4D(Entity entity) {
        return getVector4D(entity, mc.getRenderTickCounter().getTickProgress(true));
    }

    public static Vector4d getVector4D(Entity entity, float deltaTicks) {
        if (entity == null) {
            return null;
        } else {
            Camera camera = mc.getEntityRenderDispatcher().camera;
            if (camera == null) {
                return null;
            } else {
                Vec3d cameraPos = camera.getCameraPos();
                Vec3d lerpedPos = entity.getLerpedPos(deltaTicks);
                Vec3d entityPos = entity.getEntityPos();
                Box box = entity.getBoundingBox().offset(lerpedPos.x - entityPos.x, Speed.tpAuraRenderY(entity, lerpedPos.y) - entityPos.y, lerpedPos.z - entityPos.z);
                WORLD_MATRIX.set(RenderUtil.Matrices.lastWorldSpaceMatrix);
                double d = viewDepth(
                    (box.minX + box.maxX) * 0.5 - cameraPos.x, (box.minY + box.maxY) * 0.5 - cameraPos.y, (box.minZ + box.maxZ) * 0.5 - cameraPos.z
                );
                if (d < -5.0) {
                    return null;
                } else {
                    VIEW_PROJECTION_MATRIX.set(RenderUtil.Matrices.lastProjMat).mul(MODEL_VIEW_MATRIX.set(RenderUtil.Matrices.lastModMat)).mul(WORLD_MATRIX);
                    double d2 = mc.getWindow().getFramebufferWidth() / 2.0;
                    double d3 = mc.getWindow().getFramebufferHeight() / 2.0;
                    double maxValue = Double.MAX_VALUE;
                    double maxValue2 = Double.MAX_VALUE;
                    double d4 = -Double.MAX_VALUE;
                    double d5 = -Double.MAX_VALUE;
                    int i = 0;

                    for (int j = 0; j < 8; j++) {
                        double d6 = ((j & 2) == 0 ? box.minX : box.maxX) - cameraPos.x;
                        double d7 = ((j & 4) == 0 ? box.minY : box.maxY) - cameraPos.y;
                        double d8 = ((j & 1) == 0 ? box.minZ : box.maxZ) - cameraPos.z;
                        CORNER_CLIP_X[j] = VIEW_PROJECTION_MATRIX.m00() * d6 + VIEW_PROJECTION_MATRIX.m10() * d7 + VIEW_PROJECTION_MATRIX.m20() * d8 + VIEW_PROJECTION_MATRIX.m30();
                        DOUBLES2[j] = VIEW_PROJECTION_MATRIX.m01() * d6 + VIEW_PROJECTION_MATRIX.m11() * d7 + VIEW_PROJECTION_MATRIX.m21() * d8 + VIEW_PROJECTION_MATRIX.m31();
                        DOUBLES3[j] = VIEW_PROJECTION_MATRIX.m03() * d6 + VIEW_PROJECTION_MATRIX.m13() * d7 + VIEW_PROJECTION_MATRIX.m23() * d8 + VIEW_PROJECTION_MATRIX.m33();
                        DOUBLES4[j] = viewDepth(d6, d7, d8);
                        if (DOUBLES4[j] > 0.05) {
                            i++;
                            double d9 = ndcToScreenX(CORNER_CLIP_X[j], DOUBLES3[j], d2);
                            double d10 = ndcToScreenY(DOUBLES2[j], DOUBLES3[j], d3);
                            maxValue = Math.min(maxValue, d9);
                            maxValue2 = Math.min(maxValue2, d10);
                            d4 = Math.max(d4, d9);
                            d5 = Math.max(d5, d10);
                        }
                    }

                    if (i > 0 && i < 8) {
                        for (int b = 0; b < BOX_EDGES.length; b += 2) {
                            int i2 = BOX_EDGES[b];
                            int i3 = BOX_EDGES[b + 1];
                            if (DOUBLES4[i2] > 0.05 != DOUBLES4[i3] > 0.05) {
                                double d11 = DOUBLES4[i3] - DOUBLES4[i2];
                                if (!(Math.abs(d11) < 1.0E-14)) {
                                    double d12 = Math.max(0.0, Math.min(1.0, (0.05 - DOUBLES4[i2]) / d11));
                                    double d13 = DOUBLES3[i2] + d12 * (DOUBLES3[i3] - DOUBLES3[i2]);
                                    double d14 = ndcToScreenX(CORNER_CLIP_X[i2] + d12 * (CORNER_CLIP_X[i3] - CORNER_CLIP_X[i2]), d13, d2);
                                    double d15 = ndcToScreenY(DOUBLES2[i2] + d12 * (DOUBLES2[i3] - DOUBLES2[i2]), d13, d3);
                                    maxValue = Math.min(maxValue, d14);
                                    maxValue2 = Math.min(maxValue2, d15);
                                    d4 = Math.max(d4, d14);
                                    d5 = Math.max(d5, d15);
                                }
                            }
                        }
                    }

                    if (i == 0 && maxValue == Double.MAX_VALUE) {
                        return null;
                    } else if (!(d4 <= maxValue) && !(d5 <= maxValue2)) {
                        maxValue = Math.max(-d2, maxValue);
                        maxValue2 = Math.max(-d3, maxValue2);
                        d4 = Math.min(d2 * 2.0, d4);
                        d5 = Math.min(d3 * 2.0, d5);
                        return new Vector4d(maxValue, maxValue2, d4, d5);
                    } else {
                        return null;
                    }
                }
            }
        }
    }

    private static double ndcToScreenX(double d, double d2, double d3) {
        double d4 = Math.abs(d2) < 1.0E-14 ? d3 * 0.5 : (d / d2 * 0.5 + 0.5) * d3;
        return Math.max(-d3 * 2.0, Math.min(d3 * 3.0, d4));
    }

    private static double ndcToScreenY(double d, double d2, double d3) {
        double d4 = Math.abs(d2) < 1.0E-14 ? d3 * 0.5 : (0.5 - d / d2 * 0.5) * d3;
        return Math.max(-d3 * 2.0, Math.min(d3 * 3.0, d4));
    }

    private static boolean isNotBehindCamera(Vec3d vec, Vec3d vec2, Camera camera) {
        double d = vec.x - vec2.x;
        double d2 = vec.y - vec2.y;
        double d3 = vec.z - vec2.z;
        double yaw = camera.getYaw();
        double pitch = camera.getPitch();
        double radians = Math.toRadians(yaw);
        double radians2 = Math.toRadians(pitch);
        double d4 = Math.cos(radians2);
        double d5 = -Math.sin(radians) * d4;
        double d6 = -Math.sin(radians2);
        double d7 = Math.cos(radians) * d4;
        double d8 = d5 * d + d6 * d2 + d7 * d3;
        return d8 > -10.0;
    }

    public static boolean canSee(Vec3d pos) {
        Camera camera = mc.gameRenderer.getCamera();
        if (camera == null) {
            return false;
        } else {
            Vec2f vec2f = fromVec3d(pos.subtract(camera.getCameraPos()));
            return Math.abs(MathHelper.wrapDegrees(vec2f.x - camera.getYaw())) < 90.0F
                    && Math.abs(MathHelper.wrapDegrees(vec2f.y - camera.getPitch())) < 60.0F
                || canSee(new Box(BlockPos.ofFloored(pos)));
        }
    }

    public static Vec2f fromVec3d(Vec3d vec) {
        return new Vec2f(
            (float)MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(vec.z, vec.x)) - 90.0),
            (float)MathHelper.wrapDegrees(Math.toDegrees(-Math.atan2(vec.y, Math.hypot(vec.x, vec.z))))
        );
    }

    public static boolean canSee(Box box) {
        if (box != null && mc.gameRenderer != null) {
            Camera camera = mc.gameRenderer.getCamera();
            if (camera != null && camera.isReady()) {
                Vec3d cameraPos = camera.getCameraPos();
                Matrix4f positionMatrix = new Matrix4f().rotation(camera.getRotation().conjugate(new Quaternionf()));
                Matrix4f projectionMatrix = new Matrix4f(RenderUtil.Matrices.lastProjMat);
                Frustum frustum = new Frustum(positionMatrix, projectionMatrix);
                frustum.setPosition(cameraPos.x, cameraPos.y, cameraPos.z);
                return frustum.isVisible(box);
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    public static boolean cantSee(Vector4d vector4d) {
        if (vector4d == null) {
            return true;
        } else {
            double d = mc.getWindow().getFramebufferWidth() / 2.0;
            double d2 = mc.getWindow().getFramebufferHeight() / 2.0;
            if (Double.isNaN(vector4d.x) || Double.isNaN(vector4d.y) || Double.isNaN(vector4d.z) || Double.isNaN(vector4d.w)) {
                return true;
            } else if (Double.isInfinite(vector4d.x) || Double.isInfinite(vector4d.y) || Double.isInfinite(vector4d.z) || Double.isInfinite(vector4d.w)) {
                return true;
            } else {
                return vector4d.z < -d || vector4d.x > d * 2.0 ? true : vector4d.w < -d2 || vector4d.y > d2 * 2.0;
            }
        }
    }

    public static double centerX(Vector4d vector4d) {
        return vector4d.x + (vector4d.z - vector4d.x) / 2.0;
    }

    public static boolean isInFrontOfCamera(Vec3d vec) {
        Camera camera = mc.gameRenderer.getCamera();
        return camera != null && camera.isReady() ? isNotBehindCamera(vec, camera.getCameraPos(), camera) : false;
    }
}
