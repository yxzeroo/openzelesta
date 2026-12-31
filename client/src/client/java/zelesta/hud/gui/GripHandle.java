package zelesta.hud.gui;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class GripHandle {
    public static final float GRIP_W = 16.0F;
    public static final float GRIP_H = 10.0F;
    private static final float DRAG_THRESHOLD = 3.0F;

    private GripHandle() {
    }

    public static boolean inside(double d, double d2, float[] floats) {
        return floats != null
            && floats.length == 4
            && d >= floats[0]
            && d <= floats[0] + floats[2]
            && d2 >= floats[1]
            && d2 <= floats[1] + floats[3];
    }

    public static float gripY(float[] floats) {
        return floats[1] >= 10.0F ? floats[1] - 10.0F : floats[1] + floats[3];
    }

    public static boolean onGrip(double d, double d2, float[] floats) {
        if (floats != null && floats.length == 4 && !(floats[2] <= 0.0F)) {
            float gripY2 = gripY(floats);
            return d >= floats[0] && d <= floats[0] + GRIP_W && d2 >= gripY2 && d2 <= gripY2 + 10.0F;
        } else {
            return false;
        }
    }

    public static boolean movesRow(double d, double d2, float f, float f2) {
        float f3 = Math.abs((float)d - f);
        float f4 = Math.abs((float)d2 - f2);
        return f4 > f3 && f4 > DRAG_THRESHOLD;
    }
}
