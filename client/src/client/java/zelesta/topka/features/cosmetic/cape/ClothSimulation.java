package zelesta.topka.features.cosmetic.cape;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class ClothSimulation {
    public static final int PART_COUNT = 16;
    private static final int RELAXATION_PASSES = 3;
    private static final float MAX_BEND_DEGREES = 20.0F;
    private static final float TIME_STEP = 0.05F;
    private static final int MAX_SEPARATION_FIXES = 32;
    private static final float EPSILON = 1.0E-4F;
    private final float[] positions = new float[48];
    private final float[] previousPositions = new float[48];
    private final float[] gravityDirection = new float[]{0.0F, -1.0F, 0.0F};
    private float gravity;
    private boolean sneaking;
    private boolean initialized;

    public boolean init() {
        if (this.initialized) {
            return false;
        } else {
            for (int i = 0; i < 16; i++) {
                this.positions[i * 3] = -i;
                this.positions[i * 3 + 1] = -i;
                this.positions[i * 3 + 2] = 0.0F;
            }

            this.initialized = true;
            return true;
        }
    }

    public boolean isSneaking() {
        return this.sneaking;
    }

    public void setSneaking(boolean sneaking) {
        this.sneaking = sneaking;
    }

    public void setGravity(float gravity) {
        this.gravity = gravity;
    }

    public void setGravityDirection(float f, float f2, float f3) {
        this.gravityDirection[0] = f;
        this.gravityDirection[1] = f2;
        this.gravityDirection[2] = f3;
    }

    public void applyMovement(float f, float f2, float f3) {
        System.arraycopy(this.positions, 0, this.previousPositions, 0, 3);
        this.positions[0] += f;
        this.positions[1] += f2;
        this.positions[2] += f3;
    }

    public float lerpX(int i, float f) {
        return this.previousPositions[i * 3] + (this.positions[i * 3] - this.previousPositions[i * 3]) * f;
    }

    public float lerpY(int i, float f) {
        return this.previousPositions[i * 3 + 1] + (this.positions[i * 3 + 1] - this.previousPositions[i * 3 + 1]) * f;
    }

    public float lerpZ(int i, float f) {
        return this.previousPositions[i * 3 + 2] + (this.positions[i * 3 + 2] - this.previousPositions[i * 3 + 2]) * f;
    }

    public void simulate() {
        this.applyGravity();
        this.keepBehindAnchor();
        this.separatePoints();
        this.relaxLinks();
        this.separatePoints();
        this.limitBending();
        this.enforceLinkLengths();
    }

    private void applyGravity() {
        float f = this.gravity * TIME_STEP;

        for (int i = 1; i < 16; i++) {
            int i2 = i * 3;
            this.previousPositions[i2] = this.positions[i2];
            this.previousPositions[i2 + 1] = this.positions[i2 + 1];
            this.previousPositions[i2 + 2] = this.positions[i2 + 2];
            this.positions[i2] += this.gravityDirection[0] * f;
            this.positions[i2 + 1] += this.gravityDirection[1] * f;
            this.positions[i2 + 2] += this.gravityDirection[2] * f;
        }
    }

    private void relaxLinks() {
        for (int i = 0; i < 3; i++) {
            for (int j = 14; j >= 0; j--) {
                int i2 = j * 3;
                int i3 = (j + 1) * 3;
                float f = (this.positions[i2] + this.positions[i3]) * 0.5F;
                float f2 = (this.positions[i2 + 1] + this.positions[i3 + 1]) * 0.5F;
                float f3 = (this.positions[i2 + 2] + this.positions[i3 + 2]) * 0.5F;
                float f4 = this.positions[i2] - this.positions[i3];
                float f5 = this.positions[i2 + 1] - this.positions[i3 + 1];
                float f6 = this.positions[i2 + 2] - this.positions[i3 + 2];
                float f7 = (float)Math.sqrt(f4 * f4 + f5 * f5 + f6 * f6);
                if (f7 < 1.0E-4F) {
                    f4 = 0.0F;
                    f5 = 0.0F;
                    f6 = 0.0F;
                } else {
                    f4 /= f7;
                    f5 /= f7;
                    f6 /= f7;
                }

                float f8 = f4 * 0.5F;
                float f9 = f5 * 0.5F;
                float f10 = f6 * 0.5F;
                if (j != 0) {
                    this.positions[i2] = f + f8;
                    this.positions[i2 + 1] = f2 + f9;
                    this.positions[i2 + 2] = f3 + f10;
                }

                this.positions[i3] = f - f8;
                this.positions[i3 + 1] = f2 - f9;
                this.positions[i3 + 2] = f3 - f10;
            }
        }
    }

    private void enforceLinkLengths() {
        for (int i = 0; i < 15; i++) {
            int i2 = i * 3;
            int i3 = (i + 1) * 3;
            float f = this.positions[i2] - this.positions[i3];
            float f2 = this.positions[i2 + 1] - this.positions[i3 + 1];
            float f3 = this.positions[i2 + 2] - this.positions[i3 + 2];
            float f4 = (float)Math.sqrt(f * f + f2 * f2 + f3 * f3);
            if (f4 < 1.0E-4F) {
                f = 0.0F;
                f2 = 0.0F;
                f3 = 0.0F;
            } else {
                f /= f4;
                f2 /= f4;
                f3 /= f4;
            }

            this.positions[i3] = this.positions[i2] - f;
            this.positions[i3 + 1] = this.positions[i2 + 1] - f2;
            this.positions[i3 + 2] = this.positions[i2 + 2] - f3;
        }
    }

    private void separatePoints() {
        int i = 0;

        boolean flag2;
        do {
            flag2 = false;

            for (int j = 0; j < 16; j++) {
                for (int k = j + 1; k < 16; k++) {
                    int i2 = j * 3;
                    int i3 = k * 3;
                    float f = this.positions[i2] - this.positions[i3];
                    float f2 = this.positions[i2 + 1] - this.positions[i3 + 1];
                    float f3 = this.positions[i2 + 2] - this.positions[i3 + 2];
                    float f4 = f * f + f2 * f2 + f3 * f3;
                    if (!(f4 >= 0.99F)) {
                        flag2 = true;
                        i++;
                        float f5 = (float)Math.sqrt(f4);
                        if (f5 < 1.0E-4F) {
                            f = 0.0F;
                            f2 = 0.0F;
                            f3 = 0.0F;
                        } else {
                            f /= f5;
                            f2 /= f5;
                            f3 /= f5;
                        }

                        float f6 = (this.positions[i2] + this.positions[i3]) * 0.5F;
                        float f7 = (this.positions[i2 + 1] + this.positions[i3 + 1]) * 0.5F;
                        float f8 = (this.positions[i2 + 2] + this.positions[i3 + 2]) * 0.5F;
                        if (j != 0) {
                            this.positions[i2] = f6 + f * 0.5F;
                            this.positions[i2 + 1] = f7 + f2 * 0.5F;
                            this.positions[i2 + 2] = f8 + f3 * 0.5F;
                        }

                        this.positions[i3] = f6 - f * 0.5F;
                        this.positions[i3 + 1] = f7 - f2 * 0.5F;
                        this.positions[i3 + 2] = f8 - f3 * 0.5F;
                    }
                }
            }
        } while (flag2 && i < MAX_SEPARATION_FIXES);
    }

    private void limitBending() {
        for (int i = 1; i < 14; i++) {
            double d = this.bendAngle(i, i - 1, i + 1);
            if (d < -20.0) {
                this.placeAtAngle(i + 1, i, i - 1, -40.0F);
            } else if (d > 20.0) {
                this.placeAtAngle(i + 1, i, i - 1, 40.0F);
            }
        }
    }

    private void keepBehindAnchor() {
        for (int i = 1; i < 16; i++) {
            int i2 = i * 3;
            if (this.positions[i2] - this.positions[0] > 0.0F) {
                this.positions[i2] = this.positions[0];
            }

            float f = i / 16.0F;
            float f2 = f * f * 5.0F;
            float f3 = this.positions[2] - this.positions[i2 + 2];
            if (f3 > f2) {
                this.positions[i2 + 2] = this.positions[2] - f2;
            }

            if (f3 < -f2) {
                this.positions[i2 + 2] = this.positions[2] + f2;
            }
        }
    }

    private void placeAtAngle(int i, int i2, int i3, float f) {
        float f2 = this.positions[i2 * 3] - this.positions[i3 * 3];
        float f3 = this.positions[i2 * 3 + 1] - this.positions[i3 * 3 + 1];
        float f4 = this.positions[i2 * 3 + 2] - this.positions[i3 * 3 + 2];
        float radians = (float)Math.toRadians(f);
        float f5 = (float)Math.cos(radians);
        float f6 = (float)Math.sin(radians);
        this.positions[i * 3] = f5 * f2 - f6 * f3 + this.positions[i2 * 3];
        this.positions[i * 3 + 1] = f6 * f2 + f5 * f3 + this.positions[i2 * 3 + 1];
        this.positions[i * 3 + 2] = f4 + this.positions[i2 * 3 + 2];
    }

    private double bendAngle(int i, int i2, int i3) {
        float f = this.positions[i2 * 3] - this.positions[i * 3];
        float f2 = this.positions[i2 * 3 + 1] - this.positions[i * 3 + 1];
        float f3 = this.positions[i2 * 3] - this.positions[i3 * 3];
        float f4 = this.positions[i2 * 3 + 1] - this.positions[i3 * 3 + 1];
        return Math.toDegrees(Math.atan2(f * f4 - f2 * f3, f * f3 + f2 * f4));
    }
}
