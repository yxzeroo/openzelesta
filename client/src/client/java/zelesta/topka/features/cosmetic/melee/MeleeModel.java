package zelesta.topka.features.cosmetic.melee;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zelesta.topka.features.cosmetic.model.GeoBone;
import zelesta.topka.features.cosmetic.model.GeoCube;
import zelesta.topka.features.cosmetic.model.GeoModel;
import zelesta.topka.features.cosmetic.model.GeoQuad;

@Environment(EnvType.CLIENT)
public final class MeleeModel {
    public static final int VERTEX_STRIDE = 8;
    private final int[] parentIndices;
    private final float[] pivots;
    private final float[] restRotations;
    private final float[][] boneVertices;
    private final Map<String, Integer> boneIndexByName;
    private final Map<String, MeleeKeyframes> clips;
    public final int rightHandBone;
    public final int leftHandBone;
    public final int cameraBone;
    public final int viewAnchorBone;

    private MeleeModel(int[] countArray, float[] amountArray, float[] restRotations, float[][] boneVertices, Map<String, Integer> boneIndexByName, Map<String, MeleeKeyframes> clips) {
        this.parentIndices = countArray;
        this.pivots = amountArray;
        this.restRotations = restRotations;
        this.boneVertices = boneVertices;
        this.boneIndexByName = boneIndexByName;
        this.clips = clips;
        this.rightHandBone = boneIndexByName.getOrDefault("righthand_pos", -1);
        this.leftHandBone = boneIndexByName.getOrDefault("lefthand_pos", -1);
        this.cameraBone = boneIndexByName.getOrDefault("camera", -1);
        this.viewAnchorBone = boneIndexByName.getOrDefault("idle_view", this.cameraBone);
    }

    public static MeleeModel bake(GeoModel geoModel, String text) {
        List<GeoBone> bones = geoModel.bones();
        int i = bones.size();
        Map<String, Integer> map3 = new HashMap<>(i);

        for (int j = 0; j < i; j++) {
            map3.put(bones.get(j).name, j);
        }

        int[] countArray = new int[i];
        float[] amountArray = new float[i * 3];
        float[] floats2 = new float[i * 3];
        float[][] floats3 = new float[i][];

        for (int k = 0; k < i; k++) {
            GeoBone geoBone = bones.get(k);
            countArray[k] = geoBone.parent == null ? -1 : map3.getOrDefault(geoBone.parent.name, -1);
            amountArray[k * 3] = geoBone.pivotX;
            amountArray[k * 3 + 1] = geoBone.pivotY;
            amountArray[k * 3 + 2] = geoBone.pivotZ;
            floats2[k * 3] = geoBone.rotX;
            floats2[k * 3 + 1] = geoBone.rotY;
            floats2[k * 3 + 2] = geoBone.rotZ;
            floats3[k] = buildBoneVertices(geoBone);
        }

        return new MeleeModel(countArray, amountArray, floats2, floats3, Map.copyOf(map3), MeleeKeyframes.parseAll(text, map3));
    }

    private static float[] buildBoneVertices(GeoBone geoBone) {
        int i = 0;

        for (GeoCube cube : geoBone.cubes) {
            i += cube.quads.length;
        }

        if (i == 0) {
            return null;
        } else {
            float[] floats = new float[i * 4 * 8];
            Quaternionf quaternionf = new Quaternionf();
            Vector3f vector3f = new Vector3f();
            int b = 0;

            for (GeoCube cube2 : geoBone.cubes) {
                quaternionf.rotationZ(cube2.rotZ).rotateY(cube2.rotY).rotateX(cube2.rotX);
                float f = cube2.pivotX / 16.0F;
                float f2 = cube2.pivotY / 16.0F;
                float f3 = cube2.pivotZ / 16.0F;

                for (GeoQuad quad : cube2.quads) {
                    quaternionf.transform(vector3f.set(cube2.faceNormalX(quad), cube2.faceNormalY(quad), cube2.faceNormalZ(quad)));
                    float x = vector3f.x;
                    float y = vector3f.y;
                    float z = vector3f.z;

                    for (int j = 0; j < 4; j++) {
                        quaternionf.transform(
                            vector3f.set(
                                quad.positions[j * 3] - f,
                                quad.positions[j * 3 + 1] - f2,
                                quad.positions[j * 3 + 2] - f3
                            )
                        );
                        floats[b] = vector3f.x + f;
                        floats[b + 1] = vector3f.y + f2;
                        floats[b + 2] = vector3f.z + f3;
                        floats[b + 3] = quad.u[j];
                        floats[b + 4] = quad.v[j];
                        floats[b + 5] = x;
                        floats[b + 6] = y;
                        floats[b + 7] = z;
                        b += 8;
                    }
                }
            }

            return floats;
        }
    }

    public int boneCount() {
        return this.parentIndices.length;
    }

    public int parentOf(int i) {
        return this.parentIndices[i];
    }

    public float pivotX(int i) {
        return this.pivots[i * 3];
    }

    public float pivotY(int i) {
        return this.pivots[i * 3 + 1];
    }

    public float pivotZ(int i) {
        return this.pivots[i * 3 + 2];
    }

    public float restRotation(int i, int i2) {
        return this.restRotations[i * 3 + i2];
    }

    public float[] mesh(int i) {
        return this.boneVertices[i];
    }

    public Integer boneIndex(String text) {
        return this.boneIndexByName.get(text);
    }

    public MeleeKeyframes clip(String text) {
        return this.clips.get(text);
    }

    public boolean hasClip(String text) {
        return this.clips.containsKey(text);
    }

    public boolean markBranches(List<String> texts, boolean[] flags) {
        Arrays.fill(flags, false);
        boolean flag = false;

        for (String text : texts) {
            Integer i = this.boneIndexByName.get(text);
            if (i != null) {
                flags[i] = true;
                flag = true;
            }
        }

        if (!flag) {
            return false;
        } else {
            for (int j = 0; j < flags.length; j++) {
                int i2 = this.parentIndices[j];
                if (i2 >= 0 && flags[i2]) {
                    flags[j] = true;
                }
            }

            return true;
        }
    }
}
