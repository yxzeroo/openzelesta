package zelesta.topka.features.module.impl.render.emotes;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;

@Environment(EnvType.CLIENT)
final class BoneCurve {
    private static final float BEATS_PER_BAR = 4.0F;
    private static final float CROSSFADE_BEATS = 0.5F;
    private static final EmotePose NEXT_POSE = new EmotePose();
    private final float bpm;
    private final PoseFunction[] keyPoses;

    private BoneCurve(float bpm, PoseFunction[] keyPoses) {
        this.bpm = bpm;
        this.keyPoses = keyPoses;
    }

    static BoneCurve of(float bpm, PoseFunction... poseFunctions) {
        return new BoneCurve(bpm, poseFunctions);
    }

    static PoseFunction mirrored(PoseFunction poseFunction) {
        return (emotePose, f) -> {
            poseFunction.pose(emotePose, f);
            emotePose.mirror();
        };
    }

    static PoseFunction bouncing(PoseFunction poseFunction, float f) {
        return (emotePose, f2) -> {
            poseFunction.pose(emotePose, f2);
            emotePose.rootUp = emotePose.rootUp + Math.abs(MathHelper.sin((float) Math.PI * f2)) * f;
        };
    }

    static PoseFunction keys(float f, EmotePose... emotePoses) {
        return (emotePose, f2) -> {
            float f3 = f2 * emotePoses.length / 4.0F;
            int i = (int)Math.floor(f3);
            float f4 = f3 - i;
            emotePose.set(emotePoses[Math.floorMod(i, emotePoses.length)]);
            emotePose.blendToward(emotePoses[Math.floorMod(i + 1, emotePoses.length)], smooth(f4 * f - (f - 1.0F)));
        };
    }

    float duration() {
        return this.keyPoses.length * 4.0F * 60.0F / this.bpm;
    }

    void apply(EmotePose emotePose, float f) {
        float f2 = f * this.bpm / 240.0F;
        int i = (int)Math.floor(f2);
        float f3 = (f2 - i) * 4.0F;
        this.keyPoses[Math.floorMod(i, this.keyPoses.length)].pose(emotePose, f3);
        float f4 = (f3 - 3.5F) / CROSSFADE_BEATS;
        if (f4 > 0.0F) {
            NEXT_POSE.reset();
            this.keyPoses[Math.floorMod(i + 1, this.keyPoses.length)].pose(NEXT_POSE, f3 - 4.0F);
            emotePose.blendToward(NEXT_POSE, smooth(f4));
        }
    }

    static float smooth(float value) {
        float f = MathHelper.clamp(value, 0.0F, 1.0F);
        return f * f * (3.0F - 2.0F * f);
    }

    @FunctionalInterface
    @Environment(EnvType.CLIENT)
    interface PoseFunction {
        void pose(EmotePose emotePose, float f);
    }
}
