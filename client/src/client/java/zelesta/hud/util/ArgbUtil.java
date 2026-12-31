package zelesta.hud.util;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class ArgbUtil {
    private ArgbUtil() {
    }

    public static int argb(int i, int i2, int i3, int i4) {
        return (i & 0xFF) << 24 | (i2 & 0xFF) << 16 | (i3 & 0xFF) << 8 | i4 & 0xFF;
    }

    public static int getAlpha(int i) {
        return i >>> 24;
    }

    public static int getRed(int i) {
        return i >> 16 & 0xFF;
    }

    public static int getGreen(int i) {
        return i >> 8 & 0xFF;
    }

    public static int getBlue(int i) {
        return i & 0xFF;
    }

    public static int withAlpha(int i, int i2) {
        return Math.clamp((long)i2, 0, 255) << 24 | i & 16777215;
    }

    public static int fade(int i, float f) {
        return withAlpha(i, Math.round(getAlpha(i) * f));
    }

    public static int lerp(int i, int i2, float f) {
        return argb(
            Math.round(getAlpha(i) + (getAlpha(i2) - getAlpha(i)) * f),
            Math.round(getRed(i) + (getRed(i2) - getRed(i)) * f),
            Math.round(getGreen(i) + (getGreen(i2) - getGreen(i)) * f),
            Math.round(getBlue(i) + (getBlue(i2) - getBlue(i)) * f)
        );
    }

    public static float[] toOklab(int i) {
        double srgbToLinear2 = srgbToLinear(getRed(i) / 255.0);
        double srgbToLinear3 = srgbToLinear(getGreen(i) / 255.0);
        double srgbToLinear4 = srgbToLinear(getBlue(i) / 255.0);
        double d4 = Math.cbrt(0.4122214708 * srgbToLinear2 + 0.5363325363 * srgbToLinear3 + 0.0514459929 * srgbToLinear4);
        double d5 = Math.cbrt(0.2119034982 * srgbToLinear2 + 0.6806995451 * srgbToLinear3 + 0.1073969566 * srgbToLinear4);
        double d6 = Math.cbrt(0.0883024619 * srgbToLinear2 + 0.2817188376 * srgbToLinear3 + 0.6299787005 * srgbToLinear4);
        return new float[]{
            (float)(0.2104542553 * d4 + 0.793617785 * d5 - 0.0040720468 * d6),
            (float)(1.9779984951 * d4 - 2.428592205 * d5 + 0.4505937099 * d6),
            (float)(0.0259040371 * d4 + 0.7827717662 * d5 - 0.808675766 * d6)
        };
    }

    private static double srgbToLinear(double d) {
        return d <= 0.04045 ? d / 12.92 : Math.pow((d + 0.055) / 1.055, 2.4);
    }

    public static float[] toHsb(int i) {
        float f = getRed(i) / 255.0F;
        float f2 = getGreen(i) / 255.0F;
        float f3 = getBlue(i) / 255.0F;
        float f4 = Math.max(f, Math.max(f2, f3));
        float f5 = Math.min(f, Math.min(f2, f3));
        float f6 = f4 - f5;
        float f7 = 0.0F;
        if (f6 > 0.0F) {
            if (f4 == f) {
                f7 = (f2 - f3) / f6 % 6.0F;
            } else if (f4 == f2) {
                f7 = (f3 - f) / f6 + 2.0F;
            } else {
                f7 = (f - f2) / f6 + 4.0F;
            }

            f7 /= 6.0F;
            if (f7 < 0.0F) {
                f7++;
            }
        }

        return new float[]{f7, f4 == 0.0F ? 0.0F : f6 / f4, f4};
    }

    public static int hsb(float f, float f2, float f3, int i) {
        float f4 = (f - (float)Math.floor(f)) * 6.0F;
        int i2 = (int)f4;
        float f5 = f4 - i2;
        float f6 = f3 * (1.0F - f2);
        float f7 = f3 * (1.0F - f2 * f5);
        float f8 = f3 * (1.0F - f2 * (1.0F - f5));
        float f9;
        float f10;
        float f11;
        switch (i2) {
            case 0:
                f9 = f3;
                f10 = f8;
                f11 = f6;
                break;
            case 1:
                f9 = f7;
                f10 = f3;
                f11 = f6;
                break;
            case 2:
                f9 = f6;
                f10 = f3;
                f11 = f8;
                break;
            case 3:
                f9 = f6;
                f10 = f7;
                f11 = f3;
                break;
            case 4:
                f9 = f8;
                f10 = f6;
                f11 = f3;
                break;
            default:
                f9 = f3;
                f10 = f6;
                f11 = f7;
        }

        return argb(i, Math.round(f9 * 255.0F), Math.round(f10 * 255.0F), Math.round(f11 * 255.0F));
    }
}
