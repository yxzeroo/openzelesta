package zelesta.topka.features.module.impl.combat.aura.neuro;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public record NeuroScaler(float[] mean, float[] std) {
    private static final float MIN_STD = 0.01F;
    private static final float CLIP_LIMIT = 6.0F;

    static NeuroScaler fit(float[] floats, int i, int i2) {
        double[] doubles = new double[i2];
        double[] doubles2 = new double[i2];

        for (int j = 0; j < i; j++) {
            for (int k = 0; k < i2; k++) {
                double d = floats[j * i2 + k];
                doubles[k] += d;
                doubles2[k] += d * d;
            }
        }

        float[] mean = new float[i2];
        float[] std = new float[i2];

        for (int l = 0; l < i2; l++) {
            double d2 = doubles[l] / Math.max(1, i);
            mean[l] = (float)d2;
            std[l] = Math.max(MIN_STD, (float)Math.sqrt(Math.max(0.0, doubles2[l] / Math.max(1, i) - d2 * d2)));
        }

        return new NeuroScaler(mean, std);
    }

    void applyInto(float[] floats, int i, float[] floats2, int i2) {
        for (int j = 0; j < this.mean.length; j++) {
            floats2[i2 + j] = Math.clamp((floats[i + j] - this.mean[j]) / this.std[j], -6.0F, CLIP_LIMIT);
        }
    }
}
