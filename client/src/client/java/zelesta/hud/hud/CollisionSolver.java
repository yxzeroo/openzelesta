package zelesta.hud.hud;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class CollisionSolver {
    public static final int NONE = 0;
    public static final int LEFT = 1;
    public static final int RIGHT = 2;
    public static final int UP = 3;
    public static final int DOWN = 4;
    private static final float OVERLAP_TOLERANCE = 1.0F;
    private static final float SAME_SIDE_BONUS = 14.0F;

    private CollisionSolver() {
    }

    public static boolean overlaps(float f, float f2, float f3, float f4, float[] floats) {
        return f + f3 > floats[0] + 1.0F
            && floats[0] + floats[2] > f + 1.0F
            && f2 + f4 > floats[1] + 1.0F
            && floats[1] + floats[3] > f2 + 1.0F;
    }

    public static boolean free(float f, float f2, float f3, float f4, List<float[]> floats) {
        for (float[] floats2 : floats) {
            if (overlaps(f, f2, f3, f4, floats2)) {
                return false;
            }
        }

        return true;
    }

    public static int side(float f, float f2) {
        if (Math.abs(f) < 0.5F && Math.abs(f2) < 0.5F) {
            return 0;
        } else if (Math.abs(f) > Math.abs(f2)) {
            return f < 0.0F ? 1 : 2;
        } else {
            return f2 < 0.0F ? 3 : 4;
        }
    }

    public static float[] nearestFree(
        float f,
        float f2,
        float f3,
        float f4,
        List<float[]> floats,
        float f5,
        float f6,
        float f7,
        MoveCost data,
        int i
    ) {
        if (free(f, f2, f3, f4, floats)) {
            return new float[]{f, f2};
        } else {
            float[] floats2 = candidateCoordinates(f, f3, floats, 0, f5, Math.max(0.0F, f6 - f3));
            float[] floats3 = candidateCoordinates(f2, f4, floats, 1, f5, Math.max(0.0F, f7 - f4));
            float[] floats4 = new float[]{f, f2};
            float maxValue = Float.MAX_VALUE;

            for (float f8 : floats2) {
                for (float f9 : floats3) {
                    float f10 = data.cost(f8 - f, f9 - f2);
                    if (i != 0 && side(f8 - f, f9 - f2) == i) {
                        f10 -= SAME_SIDE_BONUS;
                    }

                    if (f10 < maxValue && free(f8, f9, f3, f4, floats)) {
                        maxValue = f10;
                        floats4[0] = f8;
                        floats4[1] = f9;
                    }
                }
            }

            return floats4;
        }
    }

    private static float[] candidateCoordinates(float f, float f2, List<float[]> floats, int i, float f3, float f4) {
        float[] floats2 = new float[3 + floats.size() * 2];
        floats2[0] = Math.clamp(f, 0.0F, f4);
        floats2[1] = 0.0F;
        floats2[2] = f4;
        int i2 = 3;

        for (float[] floats3 : floats) {
            floats2[i2++] = Math.clamp(floats3[i] - f3 - f2, 0.0F, f4);
            floats2[i2++] = Math.clamp(floats3[i] + floats3[i + 2] + f3, 0.0F, f4);
        }

        return floats2;
    }

    public static int entrySide(float f, float f2, float f3, float f4, float[] floats, float f5) {
        if (!overlaps(f, f2, f3, f4, floats)) {
            return 0;
        } else {
            float f6 = f + f3 - floats[0];
            float f7 = floats[0] + floats[2] - f;
            float f8 = f2 + f4 - floats[1];
            float f9 = floats[1] + floats[3] - f2;
            float f10 = Math.min(Math.min(f6, f7), Math.min(f8, f9));
            if (f10 > f5) {
                return 0;
            } else if (f10 == f6) {
                return 1;
            } else if (f10 == f7) {
                return 2;
            } else {
                return f10 == f8 ? 3 : 4;
            }
        }
    }

    @Environment(EnvType.CLIENT)
    public record MoveCost(float left, float right, float up, float down) {
        public static final MoveCost EVEN = new MoveCost(1.0F, 1.0F, 1.0F, 1.0F);
        public static final MoveCost DOWNWARD = new MoveCost(3.0F, 3.0F, 3.0F, 1.0F);
        public static final MoveCost UPWARD = new MoveCost(3.0F, 3.0F, 1.0F, 3.0F);

        float cost(float f, float f2) {
            return (f < 0.0F ? -f * this.left : f * this.right) + (f2 < 0.0F ? -f2 * this.up : f2 * this.down);
        }
    }
}
