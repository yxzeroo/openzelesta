package zelesta.topka.features.cosmetic.watch;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;

@Environment(EnvType.CLIENT)
final class WatchArm {
    private static final float EASE_X1 = 0.45F;
    private static final float EASE_Y1 = 1.45F;
    private static final float EASE_X2 = 0.49F;
    private static final float EASE_Y2 = 1.15F;
    private static final int NEWTON_ITERATIONS = 8;
    private static final int BISECTION_ITERATIONS = 32;
    private static final float EPSILON = 1.0E-6F;

    private WatchArm() {
    }

    static float ease(long l, long l2) {
        float f = progress(l, l2);
        float f2 = f - 1.0F;
        return f2 * f2 * f2 + 1.0F;
    }

    static float retract(long l, long l2) {
        float f = progress(l, l2);
        return f * f * f;
    }

    static float raise(long l, long l2) {
        float f = progress(l, l2);
        return !(f <= 0.0F) && !(f >= 1.0F) ? bezier(solveBezierParameter(f), EASE_Y1, EASE_Y2) : f;
    }

    private static float progress(long l, long l2) {
        return MathHelper.clamp((float)l / (float)l2, 0.0F, 1.0F);
    }

    private static float solveBezierParameter(float f) {
        float f2 = f;

        for (int i = 0; i < NEWTON_ITERATIONS; i++) {
            float f3 = bezier(f2, 0.45F, 0.49F) - f;
            if (Math.abs(f3) < 1.0E-6F) {
                return f2;
            }

            float f4 = bezierDerivative(f2, 0.45F, 0.49F);
            if (Math.abs(f4) < 1.0E-6F) {
                break;
            }

            f2 -= f3 / f4;
        }

        float f5 = 0.0F;
        float f6 = 1.0F;
        f2 = f;

        for (int j = 0; j < BISECTION_ITERATIONS; j++) {
            float f7 = bezier(f2, 0.45F, 0.49F);
            if (Math.abs(f7 - f) < 1.0E-6F) {
                return f2;
            }

            if (f7 < f) {
                f5 = f2;
            } else {
                f6 = f2;
            }

            f2 = (f5 + f6) * 0.5F;
        }

        return f2;
    }

    private static float bezier(float f, float f2, float f3) {
        float f4 = 1.0F - f;
        return 3.0F * f4 * f4 * f * f2 + 3.0F * f4 * f * f * f3 + f * f * f;
    }

    private static float bezierDerivative(float f, float f2, float f3) {
        float f4 = 1.0F - f;
        return 3.0F * f4 * f4 * f2 + 6.0F * f4 * f * (f3 - f2) + 3.0F * f * f * (1.0F - f3);
    }
}
