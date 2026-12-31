package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class BlastReadiness {
    private BlastReadiness() {
    }

    static boolean acceptable(float f, float f2, float f3, float f4) {
        return f <= f2 && f < f3 && f3 - f >= f4;
    }

    static boolean canCharge(int i, int i2) {
        return i >= 0 && i < Math.clamp((long)i2, 1, 4);
    }

    static float requiredDamage(float f, float f2, boolean flag, float f3, float f4) {
        return flag && f2 <= f3 ? Math.min(f, f4) : f;
    }
}
