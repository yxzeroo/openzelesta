package zelesta.topka.features.cosmetic.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector3f;

@Environment(EnvType.CLIENT)
final class GeoSeparator {
    private static final float PARALLEL_THRESHOLD = 0.9999F;
    private static final float PLANE_EPSILON = 2.0E-4F;
    private static final float MIN_OVERLAP_AREA = 1.0E-6F;
    private static final float LAYER_OFFSET = 2.0E-4F;
    private static final int MAX_LAYERS = 6;

    private GeoSeparator() {
    }

    static void separate(GeoModel geoModel) {
        List<Face> faces = collectFaces(geoModel);
        int[] ints = new int[faces.size()];
        boolean[] flags = new boolean[faces.size()];

        for (int i = 1; i < faces.size(); i++) {
            Face data = faces.get(i);

            for (int j = 0; j < i; j++) {
                Face data2 = faces.get(j);
                float f = data.normal().dot(data2.normal());
                if (!(Math.abs(f) < PARALLEL_THRESHOLD)) {
                    boolean flag = f > 0.0F;
                    float f2 = Math.abs(flag ? data.distance() - data2.distance() : data.distance() + data2.distance());
                    if (!(f2 > 2.0E-4F) && !(overlapArea(data, data2) < MIN_OVERLAP_AREA)) {
                        if (flag) {
                            ints[i]++;
                        } else {
                            flags[i] = true;
                            flags[j] = true;
                        }
                    }
                }
            }
        }

        for (int k = 0; k < faces.size(); k++) {
            int i2 = Math.min(ints[k] + (flags[k] ? 1 : 0), MAX_LAYERS);
            if (i2 > 0) {
                offsetFace(faces.get(k), i2 * 2.0E-4F);
            }
        }
    }

    private static List<Face> collectFaces(GeoModel geoModel) {
        Map<GeoBone, Matrix4fc> map = new HashMap<>();
        Quaternionf quaternionf = new Quaternionf();
        List<Face> datas = new ArrayList<>();

        for (GeoBone bone : geoModel.bones()) {
            Matrix4f matrix4f = new Matrix4f();
            if (bone.parent != null) {
                matrix4f.set(map.get(bone.parent));
            }

            matrix4f.translate(bone.pivotX / 16.0F, bone.pivotY / 16.0F, bone.pivotZ / 16.0F)
                .rotate(quaternionf.rotationZ(bone.rotZ).rotateY(bone.rotY).rotateX(bone.rotX))
                .translate(-bone.pivotX / 16.0F, -bone.pivotY / 16.0F, -bone.pivotZ / 16.0F);
            map.put(bone, matrix4f);

            for (GeoCube cube : bone.cubes) {
                Matrix4f matrix4f2 = new Matrix4f(matrix4f)
                    .translate(cube.pivotX / 16.0F, cube.pivotY / 16.0F, cube.pivotZ / 16.0F)
                    .rotate(quaternionf.rotationZ(cube.rotZ).rotateY(cube.rotY).rotateX(cube.rotX))
                    .translate(-cube.pivotX / 16.0F, -cube.pivotY / 16.0F, -cube.pivotZ / 16.0F);

                for (GeoQuad quad : cube.quads) {
                    Face data = toFace(quad, matrix4f2);
                    if (data != null) {
                        datas.add(data);
                    }
                }
            }
        }

        return datas;
    }

    private static Face toFace(GeoQuad quad, Matrix4f matrix4f) {
        float[] world = new float[12];
        Vector3f vector3f = new Vector3f();

        for (int i = 0; i < 4; i++) {
            matrix4f.transformPosition(vector3f.set(quad.positions[i * 3], quad.positions[i * 3 + 1], quad.positions[i * 3 + 2]));
            world[i * 3] = vector3f.x;
            world[i * 3 + 1] = vector3f.y;
            world[i * 3 + 2] = vector3f.z;
        }

        Vector3f localNormal = normalOf(quad.positions);
        if (localNormal == null) {
            return null;
        } else {
            if (localNormal.dot(quad.normalX, quad.normalY, quad.normalZ) < 0.0F) {
                localNormal.negate();
            }

            Vector3f normal = normalOf(world);
            if (normal.dot(matrix4f.transformDirection(new Vector3f(localNormal))) < 0.0F) {
                normal.negate();
            }

            float distance = normal.x * world[0] + normal.y * world[1] + normal.z * world[2];
            return new Face(quad, world, normal, distance, localNormal);
        }
    }

    private static Vector3f normalOf(float[] floats) {
        Vector3f vector3f = new Vector3f(floats[3] - floats[0], floats[4] - floats[1], floats[5] - floats[2]);
        Vector3f vector3f2 = new Vector3f(floats[9] - floats[0], floats[10] - floats[1], floats[11] - floats[2]);
        Vector3f vector3f3 = vector3f.cross(vector3f2);
        return vector3f3.lengthSquared() < 1.0E-12F ? null : vector3f3.normalize();
    }

    private static float overlapArea(Face data, Face data2) {
        Vector3f vector3f = new Vector3f(
                data.world()[3] - data.world()[0], data.world()[4] - data.world()[1], data.world()[5] - data.world()[2]
            )
            .normalize();
        Vector3f vector3f2 = new Vector3f(data.normal()).cross(vector3f);
        float[] floats = projectedBounds(data.world(), vector3f, vector3f2);
        float[] floats2 = projectedBounds(data2.world(), vector3f, vector3f2);
        float f = Math.min(floats[1], floats2[1]) - Math.max(floats[0], floats2[0]);
        float f2 = Math.min(floats[3], floats2[3]) - Math.max(floats[2], floats2[2]);
        return f > 0.0F && f2 > 0.0F ? f * f2 : 0.0F;
    }

    private static float[] projectedBounds(float[] floats, Vector3f vector3f, Vector3f vector3f2) {
        float[] floats2 = new float[]{Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE};

        for (int i = 0; i < 4; i++) {
            float f = floats[i * 3];
            float f2 = floats[i * 3 + 1];
            float f3 = floats[i * 3 + 2];
            float f4 = vector3f.dot(f, f2, f3);
            float f5 = vector3f2.dot(f, f2, f3);
            floats2[0] = Math.min(floats2[0], f4);
            floats2[1] = Math.max(floats2[1], f4);
            floats2[2] = Math.min(floats2[2], f5);
            floats2[3] = Math.max(floats2[3], f5);
        }

        return floats2;
    }

    private static void offsetFace(Face data, float f) {
        float[] positions = data.quad().positions;

        for (int i = 0; i < 4; i++) {
            positions[i * 3] += data.localNormal().x * f;
            positions[i * 3 + 1] += data.localNormal().y * f;
            positions[i * 3 + 2] += data.localNormal().z * f;
        }
    }

    @Environment(EnvType.CLIENT)
    private record Face(GeoQuad quad, float[] world, Vector3f normal, float distance, Vector3f localNormal) {
    }
}
