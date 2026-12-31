package zelesta.topka.features.module.impl.combat.aura.neuro;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class NeuroNative {
    public static final boolean LOADED = false;

    private NeuroNative() {
    }

    public static boolean isBrainAttached() {
        return false;
    }

    public static NeuroBrain getEmbeddedBrain() {
        return null;
    }

    public static boolean attachBrain(int[] ints, float[][] floats) {
        return false;
    }

    public static int step(
        int[] ints,
        float[] floats,
        float[][] floats2,
        float[] floats3,
        float[] floats4,
        float[][] floats5,
        float[][] floats6,
        int i,
        float[] floats7,
        float[] floats8
    ) {
        throw new UnsatisfiedLinkError("Pure-Java NeuroPolicy mode");
    }
}
