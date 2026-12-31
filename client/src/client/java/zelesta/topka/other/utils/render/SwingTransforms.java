package zelesta.topka.other.utils.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class SwingTransforms {
    private static final float SMOOTHING_RATE = 22.0F;
    private static final long MAX_GAP_NANOS = 250000000L;
    private final float[] progresses;
    private final long[] lastUpdateNanos;

    public SwingTransforms(int i) {
        this.progresses = new float[i];
        this.lastUpdateNanos = new long[i];
    }

    public float get(int i, float f, boolean flag) {
        long nanoTime = System.nanoTime();
        long l = this.lastUpdateNanos[i];
        this.lastUpdateNanos[i] = nanoTime;
        if (!flag && l != 0L && nanoTime - l <= MAX_GAP_NANOS) {
            float f2 = (float)(nanoTime - l) / 1.0E9F;
            float f3 = this.progresses[i];
            float f4 = f3 + (f - f3) * (1.0F - (float)Math.exp(-22.0F * f2));
            if (Math.abs(f - f4) < 1.0E-4F) {
                f4 = f;
            }

            this.progresses[i] = f4;
            return f4;
        } else {
            this.progresses[i] = f;
            return f;
        }
    }
}
