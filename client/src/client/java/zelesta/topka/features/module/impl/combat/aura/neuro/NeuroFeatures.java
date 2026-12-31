package zelesta.topka.features.module.impl.combat.aura.neuro;

import java.util.Arrays;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.PreLaunch;

@Environment(EnvType.CLIENT)
public final class NeuroFeatures {
    public static final int COUNT = 54;
    public static final float REF_HEIGHT = 0.9F;
    public static final float MAX_RAY = 6.0F;
    private static final int TURN_HISTORY = 4;
    private static final int AIM_HISTORY = 3;
    private static final int MAX_AIR_TICKS = 20;
    private static final int MAX_TICKS_SINCE_ATTACK = 40;
    private static final float MAX_PITCH = 89.5F;
    private static final float MAX_FALL_DISTANCE = 8.0F;
    private static final double MIN_DISTANCE = 1.0E-4;
    private NeuroFrame neuroFrame;
    private final float[] yawStepHistory = new float[4];
    private final float[] pitchStepHistory = new float[4];
    private final float[] yawErrorHistory = new float[2];
    private final float[] pitchErrorHistory = new float[2];
    private final float[] aimYawStepHistory = new float[3];
    private final float[] aimPitchStepHistory = new float[3];
    private float lastAimYaw;
    private float lastAimPitch;
    private float errorYaw;
    private float errorPitch;
    private double targetDeltaX;
    private double targetDeltaY;
    private double targetDeltaZ;
    private double horizontalDistance;
    private double distance;
    private double closingSpeed;
    private int ticksSinceAttack = 40;
    private int airTicks;
    private boolean aimHistoryReady;

    public void reset() {
        this.neuroFrame = null;
        this.aimHistoryReady = false;
    }

    public void observe(NeuroFrame neuroFrame) {
        NeuroFrame neuroFrame3 = this.neuroFrame;
        if (neuroFrame3 == null) {
            Arrays.fill(this.yawStepHistory, 0.0F);
            Arrays.fill(this.pitchStepHistory, 0.0F);
            this.targetDeltaX = this.targetDeltaY = this.targetDeltaZ = 0.0;
            this.closingSpeed = 0.0;
            this.ticksSinceAttack = 40;
            this.airTicks = 0;
            this.aimHistoryReady = false;
        } else {
            for (int i = 3; i > 0; i--) {
                this.yawStepHistory[i] = this.yawStepHistory[i - 1];
                this.pitchStepHistory[i] = this.pitchStepHistory[i - 1];
            }

            this.yawStepHistory[0] = wrap(neuroFrame.yaw() - neuroFrame3.yaw());
            this.pitchStepHistory[0] = neuroFrame.pitch() - neuroFrame3.pitch();
            this.targetDeltaX = neuroFrame.targetX() - neuroFrame3.targetX();
            this.targetDeltaY = neuroFrame.targetY() - neuroFrame3.targetY();
            this.targetDeltaZ = neuroFrame.targetZ() - neuroFrame3.targetZ();
        }

        double d = neuroFrame.targetX() - neuroFrame.playerX();
        double d2 = neuroFrame.targetZ() - neuroFrame.playerZ();
        double horizontalDistance = Math.hypot(d, d2);
        double d4 = neuroFrame.targetY() + neuroFrame.targetHeight() * 0.5 - (neuroFrame.playerY() + neuroFrame.eyeHeight());
        if (neuroFrame3 != null) {
            this.closingSpeed = this.horizontalDistance - horizontalDistance;
        }

        this.horizontalDistance = horizontalDistance;
        this.distance = Math.sqrt(horizontalDistance * horizontalDistance + d4 * d4);
        this.ticksSinceAttack = neuroFrame.has(256) ? 0 : Math.min(this.ticksSinceAttack + 1, 40);
        this.airTicks = neuroFrame.has(1) ? 0 : Math.min(this.airTicks + 1, MAX_AIR_TICKS);
        this.neuroFrame = neuroFrame;
    }

    public float[] policyInputs() {
        NeuroFrame neuroFrame = this.neuroFrame;
        double d = neuroFrame.targetX() - neuroFrame.playerX();
        double d2 = neuroFrame.targetY() + neuroFrame.targetHeight() * 0.9F - (neuroFrame.playerY() + neuroFrame.eyeHeight());
        double d3 = neuroFrame.targetZ() - neuroFrame.playerZ();
        double d4 = Math.hypot(d, d3);
        float[] floats = aimAngles(neuroFrame, 0.9F);
        float lastAimYaw = floats[0];
        float lastAimPitch = floats[1];
        this.errorYaw = wrap(lastAimYaw - neuroFrame.yaw());
        this.errorPitch = lastAimPitch - neuroFrame.pitch();
        if (!this.aimHistoryReady) {
            Arrays.fill(this.yawErrorHistory, this.errorYaw);
            Arrays.fill(this.pitchErrorHistory, this.errorPitch);
            Arrays.fill(this.aimYawStepHistory, 0.0F);
            Arrays.fill(this.aimPitchStepHistory, 0.0F);
            this.aimHistoryReady = true;
        } else {
            for (int i = 2; i > 0; i--) {
                this.aimYawStepHistory[i] = this.aimYawStepHistory[i - 1];
                this.aimPitchStepHistory[i] = this.aimPitchStepHistory[i - 1];
            }

            this.aimYawStepHistory[0] = wrap(lastAimYaw - this.lastAimYaw);
            this.aimPitchStepHistory[0] = lastAimPitch - this.lastAimPitch;
        }

        this.lastAimYaw = lastAimYaw;
        this.lastAimPitch = lastAimPitch;
        double d5 = d4 < 1.0E-4 ? 0.0 : d / d4;
        double d6 = d4 < 1.0E-4 ? 1.0 : d3 / d4;
        double d7 = -d6;
        float[] floats2 = new float[COUNT];
        int i2 = 0;
        floats2[i2++] = squash(this.errorYaw);
        floats2[i2++] = squash(this.errorPitch);
        floats2[i2++] = squash(this.yawErrorHistory[0]);
        floats2[i2++] = squash(this.pitchErrorHistory[0]);
        floats2[i2++] = squash(this.yawErrorHistory[1]);
        floats2[i2++] = squash(this.pitchErrorHistory[1]);

        for (int j = 0; j < 4; j++) {
            floats2[i2++] = squash(this.yawStepHistory[j]);
            floats2[i2++] = squash(this.pitchStepHistory[j]);
        }

        for (int k = 0; k < 3; k++) {
            floats2[i2++] = squash(this.aimYawStepHistory[k]);
            floats2[i2++] = squash(this.aimPitchStepHistory[k]);
        }

        floats2[i2++] = (float)this.distance;
        floats2[i2++] = (float)this.horizontalDistance;
        floats2[i2++] = (float)this.closingSpeed;
        floats2[i2++] = (float)d2;
        floats2[i2++] = (float)(this.targetDeltaX * d5 + this.targetDeltaZ * d6);
        floats2[i2++] = (float)(this.targetDeltaX * d7 + this.targetDeltaZ * d5);
        floats2[i2++] = (float)this.targetDeltaY;
        floats2[i2++] = (float)(neuroFrame.velocityX() * d5 + neuroFrame.velocityZ() * d6);
        floats2[i2++] = (float)(neuroFrame.velocityX() * d7 + neuroFrame.velocityZ() * d5);
        floats2[i2++] = neuroFrame.velocityY();
        floats2[i2++] = Math.min(neuroFrame.fallDistance(), MAX_FALL_DISTANCE);
        floats2[i2++] = neuroFrame.cooldown();
        floats2[i2++] = flagValue(neuroFrame, 1);
        floats2[i2++] = flagValue(neuroFrame, 512);
        floats2[i2++] = neuroFrame.hurt() / 10.0F;
        floats2[i2++] = neuroFrame.targetHurt() / 10.0F;
        floats2[i2++] = flagValue(neuroFrame, 2);
        floats2[i2++] = flagValue(neuroFrame, 4);
        floats2[i2++] = flagValue(neuroFrame, 8);
        floats2[i2++] = flagValue(neuroFrame, 16);
        floats2[i2++] = flagValue(neuroFrame, 32);
        floats2[i2++] = flagValue(neuroFrame, 64);
        floats2[i2++] = flagValue(neuroFrame, 128);
        floats2[i2++] = this.ticksSinceAttack / 20.0F;
        floats2[i2++] = this.airTicks / 10.0F;
        floats2[i2++] = flagValue(neuroFrame, 1024);
        floats2[i2++] = flagValue(neuroFrame, 2048);
        floats2[i2++] = flagValue(neuroFrame, 4096);
        floats2[i2++] = flagValue(neuroFrame, 8192);
        floats2[i2++] = flagValue(neuroFrame, 16384);
        floats2[i2++] = flagValue(neuroFrame, 32768);
        boolean flag2 = neuroFrame.has(65536);
        double radians = Math.toRadians(wrap(neuroFrame.targetYaw() - (lastAimYaw + 180.0F)));
        floats2[i2++] = flag2 ? (float)Math.sin(radians) : 0.0F;
        floats2[i2++] = flag2 ? (float)Math.cos(radians) : 0.0F;
        floats2[i2] = flag2 ? 1.0F : 0.0F;
        this.yawErrorHistory[1] = this.yawErrorHistory[0];
        this.pitchErrorHistory[1] = this.pitchErrorHistory[0];
        this.yawErrorHistory[0] = this.errorYaw;
        this.pitchErrorHistory[0] = this.errorPitch;
        return floats2;
    }

    public float errorYaw() {
        return this.errorYaw;
    }

    public float errorPitch() {
        return this.errorPitch;
    }

    public double distance() {
        return this.distance;
    }

    public static float[] aimAngles(NeuroFrame neuroFrame, float f) {
        double d = neuroFrame.targetX() - neuroFrame.playerX();
        double d2 = neuroFrame.targetZ() - neuroFrame.playerZ();
        double d3 = neuroFrame.targetY() + neuroFrame.targetHeight() * f - (neuroFrame.playerY() + neuroFrame.eyeHeight());
        return new float[]{
            wrap((float)(Math.toDegrees(Math.atan2(d2, d)) - 90.0)),
            Math.clamp((float)(-Math.toDegrees(Math.atan2(d3, Math.hypot(d, d2)))), -89.5F, MAX_PITCH)
        };
    }

    public static float[] rayHit(NeuroFrame neuroFrame) {
        double radians = Math.toRadians(neuroFrame.yaw());
        double radians2 = Math.toRadians(neuroFrame.pitch());
        double d = Math.cos(radians2);
        double[] doubles = new double[]{-Math.sin(radians) * d, -Math.sin(radians2), Math.cos(radians) * d};
        double[] doubles2 = new double[]{neuroFrame.playerX(), neuroFrame.playerY() + neuroFrame.eyeHeight(), neuroFrame.playerZ()};
        double d2 = neuroFrame.targetWidth() / 2.0;
        double[] doubles3 = new double[]{neuroFrame.targetX() - d2, neuroFrame.targetY(), neuroFrame.targetZ() - d2};
        double[] doubles4 = new double[]{neuroFrame.targetX() + d2, neuroFrame.targetY() + neuroFrame.targetHeight(), neuroFrame.targetZ() + d2};
        double d3 = 0.0;
        double d4 = 6.0;

        for (int i = 0; i < 3; i++) {
            if (Math.abs(doubles[i]) < 1.0E-9) {
                if (doubles2[i] < doubles3[i] || doubles2[i] > doubles4[i]) {
                    return null;
                }
            } else {
                double d5 = (doubles3[i] - doubles2[i]) / doubles[i];
                double d6 = (doubles4[i] - doubles2[i]) / doubles[i];
                d3 = Math.max(d3, Math.min(d5, d6));
                d4 = Math.min(d4, Math.max(d5, d6));
                if (d3 > d4) {
                    return null;
                }
            }
        }

        if (d3 <= 0.0) {
            return null;
        } else {
            double d7 = neuroFrame.targetX() - neuroFrame.playerX();
            double d8 = neuroFrame.targetZ() - neuroFrame.playerZ();
            double d9 = Math.max(1.0E-4, Math.hypot(d7, d8));
            double d10 = doubles2[0] + doubles[0] * d3 - neuroFrame.targetX();
            double d11 = doubles2[2] + doubles[2] * d3 - neuroFrame.targetZ();
            float f = (float)((-d10 * d8 + d11 * d7) / d9 / Math.max(neuroFrame.targetWidth(), 0.1F));
            float f2 = (float)((doubles2[1] + doubles[1] * d3 - neuroFrame.targetY()) / neuroFrame.targetHeight());
            return new float[]{f, f2};
        }
    }

    public static float wrap(float f) {
        return PreLaunch.invokeNativeF1(28417, f);
    }

    public static float squash(float f) {
        return PreLaunch.invokeNativeF1(28418, f);
    }

    public static float unsquash(float f) {
        return PreLaunch.invokeNativeF1(28419, f);
    }

    private static float flagValue(NeuroFrame neuroFrame, int i) {
        return neuroFrame.has(i) ? 1.0F : 0.0F;
    }

    public static float angleDiff(float f, float f2) {
        return PreLaunch.invokeNativeF2(28420, f, f2);
    }

    public static float distNorm(float f, float f2) {
        return PreLaunch.invokeNativeF2(28421, f, f2);
    }

    public static float speedNorm(float f, float f2) {
        return PreLaunch.invokeNativeF2(28422, f, f2);
    }
}
