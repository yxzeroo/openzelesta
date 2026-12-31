package zelesta.topka.features.module.impl.combat.aura.neuro;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public record NeuroBrain(int version, NeuroNetwork.Shape shape, NeuroScaler scaler, float[][] parameters, Style style, Meta meta) {
    public static final int VERSION = 6;
    public static final int MIN_TRAIN_FRAMES = 1200;
    public static final Style DEFAULT_STYLE = new Style(30.0F, 16.0F, 14.0F, 8.0F, 0.35F, 0.3F, 0.6F, 3);

    @Environment(EnvType.CLIENT)
    public record Style(
        float yawPeak,
        float pitchPeak,
        float yawAccel,
        float pitchAccel,
        float yawGain,
        float pitchGain,
        float noiseCorrelation,
        int maxAttackDelay
    ) {
        Style scaled(float f) {
            return new Style(
                this.yawPeak * f,
                this.pitchPeak * f,
                this.yawAccel * f,
                this.pitchAccel * f,
                this.yawGain,
                this.pitchGain,
                this.noiseCorrelation,
                this.maxAttackDelay
            );
        }
    }

    @Environment(EnvType.CLIENT)
    public record Meta(
        int generation,
        long epochs,
        long steps,
        int frames,
        int records,
        long trainedAt,
        long trainMillis,
        int parameterCount,
        float fit,
        float error,
        float aimError,
        float timingAccuracy,
        float onTarget,
        float humanOnTarget
    ) {
    }
}
