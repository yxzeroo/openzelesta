package zelesta.topka.other.utils.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;

@Environment(EnvType.CLIENT)
public final class ViewportScale {
    private static float scale = 1.0F;

    private ViewportScale() {
    }

    public static float enterWindowScale() {
        float scale2 = scale;
        use(MinecraftClient.getInstance().getWindow().getScaleFactor());
        return scale2;
    }

    public static float fromGui(float f) {
        return f * MinecraftClient.getInstance().getWindow().getScaleFactor() / 2.0F;
    }

    public static void restore(float scale2) {
        scale = scale2;
    }

    public static void use(float f) {
        scale = Math.max(0.01F, f) / 2.0F;
    }

    public static void reset() {
        scale = 1.0F;
    }

    public static float get() {
        return scale;
    }

    public static boolean identity() {
        return scale > 0.999F && scale < 1.001F;
    }

    public static float of(float f) {
        return f * scale;
    }

    public static float size(float f) {
        return f * scale;
    }

    public static float[] of(float... floats) {
        if (identity()) {
            return floats;
        } else {
            float[] floats2 = new float[floats.length];

            for (int i = 0; i < floats.length; i++) {
                floats2[i] = floats[i] * scale;
            }

            return floats2;
        }
    }
}
