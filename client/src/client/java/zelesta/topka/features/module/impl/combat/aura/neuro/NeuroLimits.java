package zelesta.topka.features.module.impl.combat.aura.neuro;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.PreLaunch;

@Environment(EnvType.CLIENT)
public final class NeuroLimits {
    public static final float PEAK_MARGIN = 1.1F;
    private static final float FLOAT_1_2 = 1.2F;
    private static final float FLOAT_1_25 = 1.25F;
    private static final float FLOAT_0_85 = 0.85F;
    private static final float FLOAT_1_3 = 1.3F;
    private static final float FLOAT_0_5 = 0.5F;

    private NeuroLimits() {
    }

    public static float limit(float f, float f2, float f3, float f4, float f5, float f6) {
        return PreLaunch.invokeNativeF6(24167, f, f2, f3, f4, f5, f6);
    }

    public static float towardTarget(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(12043, f, f2, f3);
    }

    public static float gridStep(float f) {
        return PreLaunch.invokeNativeF1(27169, f);
    }

    public static float quantize(float f, float f2) {
        return PreLaunch.invokeNativeF2(19539, f, f2);
    }

    public static float motorAccel(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(27170, f, f2, f3);
    }

    public static float motorFriction(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(27171, f, f2, f3);
    }

    public static float motorDecel(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(27172, f, f2, f3);
    }

    public static float motorDeadzone(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(27173, f, f2, f3);
    }
}
