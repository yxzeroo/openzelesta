package zelesta.hud.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class RotationTable {
    public static final int MAX_ROTATION_INDEX = 4;
    private static final float LIFETIME_SECONDS = 1.4F;
    private final float[] firstAngles = new float[4];
    private final float[] secondAngles = new float[4];
    private final float[] thirdAngles = new float[4];
    private final long[] recordedNanos = new long[4];
    private int nextSlot;

    public void add(float f, float f2, float f3) {
        this.firstAngles[this.nextSlot] = f;
        this.secondAngles[this.nextSlot] = f2;
        this.thirdAngles[this.nextSlot] = f3;
        this.recordedNanos[this.nextSlot] = System.nanoTime();
        this.nextSlot = (this.nextSlot + 1) % 4;
    }

    int write(float[] floats) {
        long nanoTime = System.nanoTime();
        int i = 0;

        for (int j = 0; j < 4; j++) {
            if (this.recordedNanos[j] != 0L) {
                float f = (float)(nanoTime - this.recordedNanos[j]) / 1.0E9F;
                if (!(f > LIFETIME_SECONDS)) {
                    int i2 = i * 4;
                    floats[i2] = this.firstAngles[j];
                    floats[i2 + 1] = this.secondAngles[j];
                    floats[i2 + 2] = f;
                    floats[i2 + 3] = this.thirdAngles[j];
                    i++;
                }
            }
        }

        for (int k = i * 4; k < floats.length; k++) {
            floats[k] = 0.0F;
        }

        return i;
    }
}
