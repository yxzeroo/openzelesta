package zelesta.topka.other.utils.animation;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class Stepper {
    private long lastStepNanos;

    public float step(float f, float f2, float f3) {
        long nanoTime = System.nanoTime();
        float f4 = this.lastStepNanos == 0L ? 0.016F : Math.clamp((float)(nanoTime - this.lastStepNanos) / 1.0E9F, 0.001F, 0.1F);
        this.lastStepNanos = nanoTime;
        return f + (f2 - f) * (1.0F - (float)Math.exp(-f3 * f4));
    }
}
