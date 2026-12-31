package zelesta.topka.features.cosmetic.skin;

import java.util.ArrayDeque;
import java.util.Deque;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.cosmetic.model.GeoBone;
import zelesta.topka.features.cosmetic.model.GeoCube;
import zelesta.topka.features.cosmetic.model.GeoQuad;

@Environment(EnvType.CLIENT)
public record HeadFit(float centerX, float topY, float centerZ, float scale) {
    private static final float BASE_HEAD_WIDTH = 0.5F;

    public static HeadFit of(GeoBone geoBone) {
        float[] floats = null;
        float f = 0.0F;
        Deque<GeoBone> arrayDeque = new ArrayDeque<>();
        arrayDeque.add(geoBone);

        while (!arrayDeque.isEmpty()) {
            GeoBone geoBone2 = arrayDeque.poll();
            arrayDeque.addAll(geoBone2.children);

            for (GeoCube cube : geoBone2.cubes) {
                if (cube.quads.length != 0) {
                    float[] boundsOf2 = boundsOf(cube);
                    float f2 = (boundsOf2[3] - boundsOf2[0]) * (boundsOf2[4] - boundsOf2[1]) * (boundsOf2[5] - boundsOf2[2]);
                    if (f2 > f) {
                        floats = boundsOf2;
                        f = f2;
                    }
                }
            }
        }

        if (floats == null) {
            return null;
        } else {
            float f3 = Math.max(floats[3] - floats[0], floats[5] - floats[2]);
            return new HeadFit((floats[0] + floats[3]) * 0.5F, floats[4], (floats[2] + floats[5]) * 0.5F, f3 / 0.5F);
        }
    }

    private static float[] boundsOf(GeoCube geoCube) {
        float[] floats = new float[]{Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};

        for (GeoQuad quad : geoCube.quads) {
            for (int b = 0; b < quad.positions.length; b += 3) {
                for (int j = 0; j < 3; j++) {
                    floats[j] = Math.min(floats[j], quad.positions[b + j]);
                    floats[j + 3] = Math.max(floats[j + 3], quad.positions[b + j]);
                }
            }
        }

        return floats;
    }
}
