package zelesta.topka.other.utils.math;

import java.security.SecureRandom;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import lombok.experimental.UtilityClass;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
@UtilityClass
public class MathUtil implements IMinecraft {
    private static final double[] SIN_TABLE = new double[65536];
    private static float[] smoothedValues;
    private static float[] targetValues;
    private static long lastTargetPickMillis = 0L;
    public static double PI2 = Math.PI * 2;
    private static final Random RANDOM = new Random();
    public static final Matrix4f lastProjMat = new Matrix4f();
    public static final Matrix4f lastModMat = new Matrix4f();
    public static final Matrix4f lastWorldSpaceMatrix = new Matrix4f();

    public static int floorNearestMulN(int i, int i2) {
        return i2 * (int)Math.floor((double)i / i2);
    }

    public static double deltaTime() {
        return mc.getCurrentFps() > 0 ? 1.0 / mc.getCurrentFps() : 1.0;
    }

    public static float invertScaleValue(float f, float f2, float f3, float f4, float f5) {
        if (f3 - f2 == 0.0F) {
            throw new IllegalArgumentException("Диапазон входных значений не может быть равен нулю.");
        } else {
            float f6 = (f3 - f) / (f3 - f2) * (f5 - f4) + f4;
            return Math.max(f4, Math.min(f5, f6));
        }
    }

    public static float smoothRandom(float f, float f2, float f3) {
        if (smoothedValues == null) {
            smoothedValues = new float[]{(f + f2) / 2.0F};
            targetValues = new float[]{randomValue(f, f2)};
        }

        long currentTimeMillis = System.currentTimeMillis();
        if (currentTimeMillis - lastTargetPickMillis > 250.0 + Math.random() * 300.0) {
            targetValues[0] = randomValue(f, f2);
            lastTargetPickMillis = currentTimeMillis;
        }

        smoothedValues[0] += (targetValues[0] - smoothedValues[0]) * f3;
        return smoothedValues[0];
    }

    public static Vec3d cosSin(int i, int i2, double d) {
        int i3 = Math.min(i, i2);
        float x = (float)(Math.cos(i3 * PI2 / i2) * d);
        float z = (float)(-Math.sin(i3 * PI2 / i2) * d);
        return new Vec3d(x, 0.0, z);
    }

    public static float wrapLerp(float f, float f2, float f3) {
        return f2 + f * MathHelper.wrapDegrees(f3 - f2);
    }

    public static double easeInOutQuadWave(double d) {
        d = (d > 0.5 ? 1.0 - d : d) * 2.0;
        d = d < 0.5 ? 2.0 * d * d : 1.0 - Math.pow(-2.0 * d + 2.0, 2.0) / 2.0;
        return d > 1.0 ? 1.0 : (d < 0.0 ? 0.0 : d);
    }

    public static float wrapAngleTo180_float(float f) {
        if ((f = f % 360.0F) >= 180.0F) {
            f -= 360.0F;
        }

        if (f < -180.0F) {
            f += 360.0F;
        }

        return f;
    }

    public static double sin(double d) {
        int i = (int)(d * 10430.378350470453) & 65535;
        return SIN_TABLE[i];
    }

    public static double cos(double d) {
        int i = (int)(d * 10430.378350470453 + 16384.0) & 65535;
        return SIN_TABLE[i];
    }

    public static float random1(float f, float f2) {
        return (float)(Math.random() * (f2 - f) + f);
    }

    public static float random(double d, double d2) {
        return (float)(d + (d2 - d) * Math.random());
    }

    public static float randomSin(double d, double d2, double d3) {
        return (float)(Math.sin(System.currentTimeMillis() / d3) * randomLerp((float)d, (float)d2));
    }

    public static float randomCos(double d, double d2, double d3) {
        return (float)(Math.cos(System.currentTimeMillis() / d3) * randomLerp((float)d, (float)d2));
    }

    public static float randomGaussian(double d, double d2) {
        double d3 = (d + d2) * 0.5;
        double d4 = (d2 - d) / 6.0;
        double d5 = d3 + RANDOM.nextGaussian() * d4;
        return (float)Math.max(d, Math.min(d2, d5));
    }

    public static float randomGaussianSmooth(double d, double d2, double d3) {
        double d4 = (d + d2) * 0.5;
        double d5 = (d2 - d) / 6.0;
        double d6 = RANDOM.nextGaussian() * d5;
        double d7 = Math.sin(System.currentTimeMillis() / d3);
        double d8 = d4 + d6 * d7;
        return (float)Math.max(d, Math.min(d2, d8));
    }

    public static double lerp(double d, double d2, double d3) {
        return d2 + d * (d3 - d2);
    }

    public static float lerp(float f, float f2, float f3) {
        return f2 + f * (f3 - f2);
    }

    public static float fast(float f, float f2, float f3) {
        return (1.0F - MathHelper.clamp((float)(deltaTime() * f3), 0.0F, 1.0F)) * f
            + MathHelper.clamp((float)(deltaTime() * f3), 0.0F, 1.0F) * f2;
    }

    public static double clamps(double d, double d2, double d3) {
        return Math.max(d, Math.min(d2, d3));
    }

    public static float randomLerp(float f, float f2) {
        return InterpolationUtil.lerp(f2, f, new SecureRandom().nextFloat());
    }

    public static double getRandomNumberBetween(double d, double d2) {
        return Math.random() * (d2 - d) + d;
    }

    public static float interpolate(double d, double d2, double d3) {
        return (float)(d + (d2 - d) * d3);
    }

    public static Vec3d interpolate(Vec3d vec, Vec3d vec2) {
        return new Vec3d(interpolate(vec.x, vec2.x), interpolate(vec.y, vec2.y), interpolate(vec.z, vec2.z));
    }

    public static double interpolate(double d, double d2) {
        return lerp((double)mc.getRenderTickCounter().getTickProgress(false), d, d2);
    }

    public static double clamp(double d, double d2, double d3) {
        return Math.max(d2, Math.min(d3, d));
    }

    public static float clamp(float f, float f2, float f3) {
        if (f < f2) {
            return f2;
        } else {
            return f > f3 ? f3 : f;
        }
    }

    public static int randomInt(int i, int i2) {
        return i + (int)(Math.random() * (i2 - i + 1));
    }

    public static double randomValue(double d, double d2) {
        requireOrdered(d, d2);
        return d + ThreadLocalRandom.current().nextDouble() * (d2 - d);
    }

    public static float randomValue(float f, float f2) {
        requireOrdered(f, f2);
        return f + ThreadLocalRandom.current().nextFloat() * (f2 - f);
    }

    private static void requireOrdered(double d, double d2) {
        if (d2 < d) {
            throw new IllegalArgumentException("max cannot be less than min.");
        }
    }

    public static float textScrolling(float f) {
        int s = 6000;
        return (float)MathHelper.clamp(System.currentTimeMillis() % s * Math.PI / s, 0.0, 1.0) * f;
    }

    public static int clampMin(int i, int i2) {
        return i < i2 ? i2 : i;
    }

    public static float clampMin(float f, float f2) {
        return f < f2 ? f2 : f;
    }

    public static double clampMin(double d, double d2) {
        return d < d2 ? d2 : d;
    }

    public static boolean isInRegion(int i, int i2, float f, float f2, float f3, float f4) {
        return i >= f && i2 >= f2 && i <= f + f3 && i2 <= f2 + f4;
    }

    public static boolean isHovered(float f, float f2, float f3, float f4, float f5, float f6) {
        return f > f3 && f < f3 + f5 && f2 > f4 && f2 < f4 + f6;
    }

    public static float step(float f, float f2) {
        return Math.round(f / f2) * f2;
    }

    public static double round(double d, int i) {
        double d2 = Math.pow(10.0, i);
        return Math.round(d * d2) / d2;
    }

    public static float round(float f, int i) {
        float f2 = (float)Math.pow(10.0, i);
        return Math.round(f * f2) / f2;
    }

    public static float round(float f, float f2) {
        return Math.round(f / f2) * f2;
    }

    public static Float parseFloatOrNull(String text) {
        try {
            return Float.parseFloat(text.replace(',', '.'));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    public static double getScaleFactor() {
        return mc.getWindow().getScaleFactor();
    }

    public static float calcHypot(float f, float f2) {
        return (float)Math.sqrt(f * f + f2 * f2);
    }

    public static float normalizeAngle(float f) {
        return wrapAngleTo180_float(f);
    }

    public static float distanceSq(float f, float f2, float f3, float f4) {
        float f5 = f3 - f;
        float f6 = f4 - f2;
        return f5 * f5 + f6 * f6;
    }

    public static float distance3d(float f, float f2, float f3, float f4, float f5, float f6) {
        float f7 = f4 - f;
        float f8 = f5 - f2;
        float f9 = f6 - f3;
        return (float)Math.sqrt(f7 * f7 + f8 * f8 + f9 * f9);
    }

    public static float degreeToRad(float f) {
        return f * (float) (Math.PI / 180.0);
    }

    public static float radToDegree(float f) {
        return f * (float) (180.0 / Math.PI);
    }

    public static float expDecay(float f, float f2, float f3) {
        return f2 + (f - f2) * (float)Math.exp(-f3);
    }

    public static float springInterp(float f, float f2, float f3, float f4) {
        float f5 = (f2 - f) * f3;
        return f + f5 * (1.0F - f4);
    }

    static {
        for (int i = 0; i < 65536; i++) {
            SIN_TABLE[i] = Math.sin(i * (Math.PI * 2) / 65536.0);
        }
    }
}
