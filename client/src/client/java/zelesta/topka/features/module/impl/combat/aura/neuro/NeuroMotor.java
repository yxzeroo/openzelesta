package zelesta.topka.features.module.impl.combat.aura.neuro;

import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class NeuroMotor {
    private static final int MAX_SAMPLE_ATTEMPTS = 6;
    private static final float PITCH_ERROR_BLEND = 0.2F;
    private static final float LARGE_YAW_ERROR = 60.0F;
    private final Random rng;
    private final float[] noiseState = new float[2];
    private final float[] rotationSteps = new float[2];
    private float lastYawStep;
    private float lastPitchStep;
    private float lastYawAccel;
    private float lastPitchAccel;

    NeuroMotor(Random rng) {
        this.rng = rng;
    }

    void reset() {
        this.noiseState[0] = this.noiseState[1] = 0.0F;
        this.lastYawStep = this.lastPitchStep = this.lastYawAccel = this.lastPitchAccel = 0.0F;
    }

    float[] choose(
        NeuroPolicy neuroPolicy,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        NeuroBrain.Style style,
        float f7,
        boolean flag,
        HitsFunction hitsFunction
    ) {
        float f8 = style.yawGain() * f3;
        float f9 = style.pitchGain() * f4;
        float f10 = Math.clamp((Math.abs(f5) - LARGE_YAW_ERROR) / 120.0F, 0.0F, 1.0F);
        float noiseCorrelation = style.noiseCorrelation();
        float f11 = (float)Math.sqrt(Math.max(0.0F, 1.0F - noiseCorrelation * noiseCorrelation));
        float f12 = 0.0F;
        float f13 = 0.0F;
        float f14 = 0.0F;
        float f15 = 0.0F;

        for (int i = 0; i < (flag ? MAX_SAMPLE_ATTEMPTS : 1); i++) {
            int component = neuroPolicy.sampleComponent(this.rng);
            float f16 = noiseCorrelation * this.noiseState[0] + f11 * (float)this.rng.nextGaussian();
            float f17 = noiseCorrelation * this.noiseState[1] + f11 * (float)this.rng.nextGaussian();
            float f18 = f8 + neuroPolicy.step(component, 0, f16);
            float f19 = f9 + neuroPolicy.step(component, 1, f17);
            float f20 = this.limitYawStep(f18 + f10 * (f5 - f18), f5, style, f7);
            float f21 = this.limitPitchStep(f19 + PITCH_ERROR_BLEND * (f6 - f19), f6, style, f7);
            if (i == 0) {
                f12 = f20;
                f13 = f21;
                f14 = f16;
                f15 = f17;
            }

            if (!flag || wouldHit(hitsFunction, f, f2, f20, f21)) {
                return this.commitStep(f20, f21, f16, f17);
            }
        }

        float f22 = this.limitYawStep(f5, f5, style, f7);
        float f23 = this.limitPitchStep(f6, f6, style, f7);
        return wouldHit(hitsFunction, f, f2, f22, f23)
            ? this.commitStep(f22, f23, f14, f15)
            : this.commitStep(f12, f13, f14, f15);
    }

    private float limitYawStep(float f, float f2, NeuroBrain.Style style, float f3) {
        return NeuroLimits.quantize(NeuroLimits.limit(f, f2, style.yawPeak(), style.yawAccel(), this.lastYawStep, this.lastYawAccel), f3);
    }

    private float limitPitchStep(float f, float f2, NeuroBrain.Style style, float f3) {
        return NeuroLimits.quantize(NeuroLimits.limit(f, f2, style.pitchPeak(), style.pitchAccel(), this.lastPitchStep, this.lastPitchAccel), f3);
    }

    private static boolean wouldHit(HitsFunction hitsFunction, float f, float f2, float f3, float f4) {
        return hitsFunction.hits(f + f3, Math.clamp(f2 + f4, -90.0F, 90.0F));
    }

    private float[] commitStep(float lastYawStep, float lastPitchStep, float f3, float f4) {
        this.noiseState[0] = f3;
        this.noiseState[1] = f4;
        this.remember(lastYawStep, lastPitchStep);
        this.rotationSteps[0] = lastYawStep;
        this.rotationSteps[1] = lastPitchStep;
        return this.rotationSteps;
    }

    void remember(float lastYawStep, float lastPitchStep) {
        this.lastYawAccel = lastYawStep - this.lastYawStep;
        this.lastPitchAccel = lastPitchStep - this.lastPitchStep;
        this.lastYawStep = lastYawStep;
        this.lastPitchStep = lastPitchStep;
    }

    float lastYawStep() {
        return this.lastYawStep;
    }

    float lastPitchStep() {
        return this.lastPitchStep;
    }

    float lastYawAccel() {
        return this.lastYawAccel;
    }

    float lastPitchAccel() {
        return this.lastPitchAccel;
    }

    @FunctionalInterface
    @Environment(EnvType.CLIENT)
    interface HitsFunction {
        boolean hits(float f, float f2);
    }
}
