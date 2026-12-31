package zelesta.topka.other.utils.aura;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.PreLaunch;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public class GcdUtil implements IMinecraft {
    private static volatile boolean nativeTrustAnchor = false;

    static {
        PreLaunch.confirmNativeTrust(GcdUtil.class);
    }

    public static float getSensitivity(float f) {
        return getDeltaMouse(f) * getGCDValue();
    }

    public static float getGCDValue() {
        return (float)(getGCD() * 0.15);
    }

    public static float getGCD() {
        float f;
        return (f = (float)(mc.options.getMouseSensitivity().getValue() * 0.6 + 0.2)) * f * f * 8.0F;
    }

    public static float getDeltaMouse(float f) {
        return getDeltaMouse(f, getGCDValue());
    }

    public static float getDeltaMouse(float f, float f2) {
        return PreLaunch.invokeNativeF2(39939, f, f2);
    }

    public static float quantizeStep(float f, float f2) {
        return quantizeStep(f, f2, getGCDValue());
    }

    public static float quantizeStep(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(39938, f, f2, f3);
    }

    public static float calcAdjustedDelta(float f, float f2) {
        return PreLaunch.invokeNativeF2(39937, f, f2);
    }

    public static float applyGCD(float f, float f2) {
        if (!nativeTrustAnchor) {
            throw new IllegalStateException("Rotation native security unavailable");
        } else {
            float floatValue = mc.options.getMouseSensitivity().getValue().floatValue();
            float f3 = floatValue * 0.6F + 0.2F;
            float f4 = f3 * f3 * f3 * 8.0F;
            float f5 = f - f2;
            float f6 = calcAdjustedDelta(f5, f4);
            return f2 + f6;
        }
    }

    static {
        if (!nativeTrustAnchor) {
            throw new IllegalStateException("Rotation native security initialization failed");
        }
    }
}
