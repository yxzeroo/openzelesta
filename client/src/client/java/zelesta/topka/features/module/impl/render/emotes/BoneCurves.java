package zelesta.topka.features.module.impl.render.emotes;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;

@Environment(EnvType.CLIENT)
final class BoneCurves {
    private static final float PI = (float) Math.PI;
    private static final float TWO_PI = (float) (Math.PI * 2);
    private static final EmotePose MIRROR_POSE = new EmotePose();
    static final BoneCurve.PoseFunction SPRINKLER_OUT = BoneCurve.bouncing(
        BoneCurve.keys(
            4.0F,
            newPose().arms(-1.55F, -0.3F, 0.0F, -2.5F, 0.4F, -0.5F).head(0.0F, 0.1F, 0.0F).root(0.0F, 0.0F, 0.1F),
            newPose().arms(-1.55F, 0.1F, 0.0F, -2.5F, 0.4F, -0.5F).head(0.0F, 0.1F, 0.0F).root(0.0F, 0.0F, 0.05F),
            newPose().arms(-1.55F, 0.5F, 0.0F, -2.5F, 0.4F, -0.5F).head(0.0F, 0.1F, 0.0F).root(0.0F, 0.0F, 0.0F),
            newPose().arms(-1.55F, 0.9F, 0.0F, -2.5F, 0.4F, -0.5F).head(0.0F, 0.1F, 0.0F).root(0.0F, 0.0F, -0.05F)
        ),
        0.8F
    );
    static final BoneCurve.PoseFunction SPRINKLER_BACK = BoneCurve.bouncing(
        BoneCurve.keys(
            4.0F,
            newPose().arms(-1.55F, 0.9F, 0.0F, -2.5F, 0.4F, -0.5F).head(0.0F, 0.1F, 0.0F).root(0.0F, 0.0F, -0.05F),
            newPose().arms(-1.55F, 0.5F, 0.0F, -2.5F, 0.4F, -0.5F).head(0.0F, 0.1F, 0.0F).root(0.0F, 0.0F, 0.0F),
            newPose().arms(-1.55F, 0.1F, 0.0F, -2.5F, 0.4F, -0.5F).head(0.0F, 0.1F, 0.0F).root(0.0F, 0.0F, 0.05F),
            newPose().arms(-1.55F, -0.3F, 0.0F, -2.5F, 0.4F, -0.5F).head(0.0F, 0.1F, 0.0F).root(0.0F, 0.0F, 0.1F)
        ),
        0.8F
    );
    static final BoneCurve.PoseFunction TUT_A = BoneCurve.bouncing(
        BoneCurve.keys(
            4.0F,
            newPose().arms(-1.57F, 0.0F, 0.0F, 0.0F, 0.0F, -1.57F).head(0.0F, 0.5F, 0.0F).root(2.0F, 0.0F, 0.0F),
            newPose().arms(0.0F, 0.0F, 1.57F, -1.57F, 0.0F, 0.0F).head(0.0F, -0.5F, 0.0F).root(-2.0F, 0.0F, 0.0F),
            newPose().arms(-3.0F, 0.0F, 0.2F, -1.57F, 0.0F, 0.0F).head(0.0F, 0.5F, 0.0F).root(2.0F, 0.0F, 0.0F),
            newPose().arms(-1.57F, -1.0F, 0.0F, -1.57F, 1.0F, 0.0F).head(0.0F, -0.5F, 0.0F).root(-2.0F, 0.0F, 0.0F)
        ),
        0.6F
    );
    static final BoneCurve.PoseFunction TUT_B = BoneCurve.bouncing(
        BoneCurve.keys(
            4.0F,
            newPose().arms(-1.57F, -1.0F, 0.0F, -1.57F, 1.0F, 0.0F).head(0.0F, -0.5F, 0.0F).root(-2.0F, 0.0F, 0.0F),
            newPose().arms(-3.0F, 0.0F, 0.2F, 0.0F, 0.0F, -1.57F).head(0.0F, 0.5F, 0.0F).root(2.0F, 0.0F, 0.0F),
            newPose().arms(0.0F, 0.0F, 1.57F, 0.0F, 0.0F, -1.57F).head(0.0F, -0.5F, 0.0F).root(-2.0F, 0.0F, 0.0F),
            newPose().arms(-1.57F, 0.0F, 0.0F, -3.0F, 0.0F, -0.2F).head(0.0F, 0.5F, 0.0F).root(2.0F, 0.0F, 0.0F)
        ),
        0.6F
    );
    static final BoneCurve.PoseFunction RENEGADE_A = BoneCurve.bouncing(
        BoneCurve.keys(
            5.0F,
            newPose()
                .arms(-3.1F, 0.0F, 0.2F, 0.1F, 0.0F, -0.2F)
                .head(0.0F, 0.5F, 0.1F)
                .torso(0.0F, 0.3F, 0.0F)
                .root(0.0F, 0.0F, 0.3F),
            newPose()
                .arms(0.1F, 0.0F, 0.2F, -3.1F, 0.0F, -0.2F)
                .head(0.0F, -0.5F, -0.1F)
                .torso(0.0F, -0.3F, 0.0F)
                .root(0.0F, 0.0F, -0.3F),
            newPose()
                .arms(-1.5F, -1.0F, 0.0F, 0.4F, 0.0F, -0.5F)
                .head(0.2F, 0.0F, 0.3F)
                .torso(0.0F, 0.4F, 0.0F)
                .root(1.5F, 0.0F, 0.4F),
            newPose()
                .arms(0.0F, 0.0F, 1.4F, 0.0F, 0.0F, -1.4F)
                .head(-0.2F, 0.0F, 0.0F)
                .torso(0.0F, 0.0F, 0.0F)
                .root(0.0F, 0.0F, 0.0F)
        ),
        0.8F
    );
    static final BoneCurve.PoseFunction RENEGADE_B = BoneCurve.bouncing(
        BoneCurve.keys(
            5.0F,
            newPose().arms(-2.9F, 0.0F, 0.9F, -2.9F, 0.0F, -0.9F).head(-0.3F, 0.0F, 0.0F).root(0.0F, 0.0F, 0.0F),
            newPose()
                .arms(-0.7F, -0.9F, 0.0F, -0.7F, 0.9F, 0.0F)
                .head(0.5F, 0.0F, 0.0F)
                .torso(0.3F, 0.0F, 0.0F)
                .root(0.0F, -1.5F, 0.0F),
            newPose()
                .arms(-2.9F, 0.0F, 0.9F, -2.9F, 0.0F, -0.9F)
                .head(-0.3F, 0.0F, 0.0F)
                .torso(0.0F, 0.0F, 0.0F)
                .root(0.0F, 0.0F, 0.0F),
            newPose()
                .arms(-1.5F, 0.0F, 0.0F, 0.4F, 0.0F, -0.5F)
                .head(0.0F, -0.5F, 0.0F)
                .torso(0.0F, -0.4F, 0.0F)
                .root(-1.5F, 0.0F, -0.4F)
        ),
        0.8F
    );
    static final BoneCurve.PoseFunction MACARENA_ARMS_OUT = BoneCurve.keys(
        3.0F,
        newPose().arms(-1.55F, 0.0F, 0.05F, 0.0F, 0.0F, -0.1F),
        newPose().arms(-1.55F, -0.05F, 0.05F, -1.55F, 0.05F, -0.05F),
        newPose().arms(-1.45F, 0.0F, 0.35F, -1.55F, 0.05F, -0.05F),
        newPose().arms(-1.45F, 0.0F, 0.35F, -1.45F, 0.0F, -0.35F)
    );
    static final BoneCurve.PoseFunction MACARENA_ARMS_UP = BoneCurve.keys(
        3.0F,
        newPose().arms(-0.9F, -1.2F, 0.0F, -1.45F, 0.0F, -0.35F).head(0.0F, 0.2F, 0.0F),
        newPose().arms(-0.9F, -1.2F, 0.0F, -0.9F, 1.2F, 0.0F).head(0.0F, -0.2F, 0.0F),
        newPose().arms(-2.7F, -0.5F, 0.6F, -0.9F, 1.2F, 0.0F).head(0.0F, 0.0F, 0.2F),
        newPose().arms(-2.7F, -0.5F, 0.6F, -2.7F, 0.5F, -0.6F).head(0.0F, 0.0F, -0.2F)
    );
    static final BoneCurve.PoseFunction MACARENA_HIPS = BoneCurve.keys(
        3.0F,
        newPose().arms(0.1F, -0.6F, 0.0F, -2.7F, 0.5F, -0.6F),
        newPose().arms(0.1F, -0.6F, 0.0F, 0.1F, 0.6F, 0.0F),
        newPose().arms(0.2F, 0.0F, 0.55F, 0.1F, 0.6F, 0.0F),
        newPose().arms(0.2F, 0.0F, 0.55F, 0.2F, 0.0F, -0.55F)
    );
    static final BoneCurve.PoseFunction MACARENA_SWAY = BoneCurve.bouncing(
        BoneCurve.keys(
            2.0F,
            newPose().arms(0.2F, 0.0F, 0.6F, 0.2F, 0.0F, -0.6F).torso(0.0F, 0.3F, 0.0F).root(2.0F, 0.0F, 0.3F),
            newPose().arms(0.2F, 0.0F, 0.6F, 0.2F, 0.0F, -0.6F).torso(0.0F, -0.3F, 0.0F).root(-2.0F, 0.0F, -0.3F),
            newPose().arms(0.2F, 0.0F, 0.6F, 0.2F, 0.0F, -0.6F).torso(0.0F, 0.3F, 0.0F).root(2.0F, 0.0F, 0.3F),
            newPose().arms(0.2F, 0.0F, 0.6F, 0.2F, 0.0F, -0.6F).torso(0.0F, -0.3F, 0.0F).root(-2.0F, 0.0F, -0.3F)
        ),
        1.0F
    );
    static final BoneCurve.PoseFunction YMCA_YM = BoneCurve.bouncing(
        BoneCurve.keys(
            3.0F,
            newPose().arms(-0.1F, 0.0F, 2.45F, -0.1F, 0.0F, -2.45F).head(-0.3F, 0.0F, 0.0F),
            newPose().arms(-0.1F, 0.0F, 2.45F, -0.1F, 0.0F, -2.45F).head(-0.3F, 0.0F, 0.0F),
            newPose().arms(-2.7F, -0.5F, 0.45F, -2.7F, 0.5F, -0.45F).head(0.0F, 0.0F, 0.0F),
            newPose().arms(-2.7F, -0.5F, 0.45F, -2.7F, 0.5F, -0.45F).head(0.0F, 0.0F, 0.0F)
        ),
        1.2F
    );
    static final BoneCurve.PoseFunction YMCA_CA = BoneCurve.bouncing(
        BoneCurve.keys(
            3.0F,
            newPose().arms(-2.9F, -0.2F, 0.7F, -1.4F, 0.7F, 0.0F).head(0.0F, 0.0F, -0.3F).torso(0.0F, 0.0F, -0.25F),
            newPose().arms(-2.9F, -0.2F, 0.7F, -1.4F, 0.7F, 0.0F).head(0.0F, 0.0F, -0.3F).torso(0.0F, 0.0F, -0.25F),
            newPose().arms(-3.0F, -0.75F, 0.2F, -3.0F, 0.75F, -0.2F).head(-0.2F, 0.0F, 0.0F),
            newPose().arms(-3.0F, -0.75F, 0.2F, -3.0F, 0.75F, -0.2F).head(-0.2F, 0.0F, 0.0F)
        ),
        1.2F
    );

    private BoneCurves() {
    }

    private static float wave(float f, float f2) {
        return MathHelper.sin((float) (Math.PI * 2) * f / f2);
    }

    private static float bounce(float f) {
        return Math.abs(MathHelper.sin((float) Math.PI * f));
    }

    private static float smooth(float f) {
        return BoneCurve.smooth(f);
    }

    private static float snapSway(float f) {
        float f2 = (float)Math.floor(f);
        float start = ((int)f2 & 1) == 0 ? -1.0F : 1.0F;
        return MathHelper.lerp(smooth((f - f2) * 2.5F), start, -start);
    }

    private static float barEnvelope(float f) {
        return Math.min(smooth(f), smooth(4.0F - f));
    }

    private static float positivePart(float f) {
        return Math.max(0.0F, f);
    }

    static void greedySway(EmotePose emotePose, float f) {
        float f2 = wave(f, 2.0F);
        float positivePart2 = positivePart(MathHelper.sin((float) Math.PI * f / 4.0F));
        emotePose.root(f2 * 1.8F, bounce(f) * 1.2F, f2 * 0.12F);
        emotePose.torso(0.0F, f2 * 0.3F, -f2 * 0.08F);
        emotePose.head(0.0F, f2 * 0.2F, -f2 * 0.2F);
        emotePose.arms(-0.15F - 2.85F * positivePart2, -0.25F * positivePart2, 0.35F + 0.3F * positivePart2, 0.1F, 0.0F, -0.5F);
        emotePose.legs(-f2 * 0.25F, 0.1F, f2 * 0.25F, -0.1F);
    }

    static void greedyPop(EmotePose emotePose, float f) {
        float snapSway2 = snapSway(f);
        emotePose.root(snapSway2 * 2.0F, bounce(f) * 1.5F, 0.0F);
        emotePose.torso(0.0F, snapSway2 * 0.45F, 0.0F);
        emotePose.head(0.0F, -snapSway2 * 0.3F, snapSway2 * 0.12F);
        emotePose.arms(-1.3F + snapSway2 * 0.5F, -0.3F, 0.7F, -1.3F - snapSway2 * 0.5F, 0.3F, -0.7F);
        emotePose.legs(-positivePart(snapSway2) * 0.3F, positivePart(snapSway2) * 0.35F, -positivePart(-snapSway2) * 0.3F, -positivePart(-snapSway2) * 0.35F);
    }

    static void greedyFlip(EmotePose emotePose, float f) {
        float barEnvelope2 = barEnvelope(f);
        float f3 = wave(f, 1.0F);
        emotePose.root(f3 * 1.2F * barEnvelope2, bounce(f * 2.0F) * barEnvelope2, 0.0F);
        emotePose.torso(-0.2F * barEnvelope2, f3 * 0.2F * barEnvelope2, 0.0F);
        emotePose.head(-0.2F * barEnvelope2, 0.0F, 0.3F * barEnvelope2);
        emotePose.arms(-2.9F * barEnvelope2, -0.7F * barEnvelope2, (0.3F + f3 * 0.2F) * barEnvelope2, -2.9F * barEnvelope2, 0.7F * barEnvelope2, -(0.3F - f3 * 0.2F) * barEnvelope2);
        emotePose.legs(0.0F, 0.15F * barEnvelope2, 0.0F, -0.15F * barEnvelope2);
    }

    static void lForehead(EmotePose emotePose, float f) {
        float f2 = wave(f, 2.0F);
        float f3 = wave(f, 0.25F);
        emotePose.root(f2 * 2.2F, bounce(f), 0.0F);
        emotePose.torso(0.05F, f2 * 0.35F, f2 * 0.05F);
        emotePose.head(0.1F, f2 * 0.15F, f2 * 0.25F);
        emotePose.arms(-2.75F, -0.5F, 0.25F + f3 * 0.1F, 0.2F, 0.0F, -0.7F - f2 * 0.2F);
        emotePose.legs(-f2 * 0.2F, 0.2F, f2 * 0.2F, -0.2F);
    }

    static void lShake(EmotePose emotePose, float f) {
        float snapSway2 = snapSway(f);
        emotePose.root(0.0F, -0.8F + bounce(f * 2.0F) * 1.2F, 0.0F);
        emotePose.torso(0.15F, snapSway2 * 0.3F, 0.0F);
        emotePose.head(0.2F, 0.0F, snapSway2 * 0.2F);
        emotePose.arms(-1.5F + snapSway2 * 0.4F, -0.5F, 0.2F, -1.5F - snapSway2 * 0.4F, 0.5F, -0.2F);
        emotePose.legs(-0.25F, 0.25F, -0.25F, -0.25F);
    }

    static void lSwing(EmotePose emotePose, float f) {
        float f2 = wave(f, 4.0F);
        float f3 = wave(f, 2.0F);
        emotePose.root(f3 * 1.5F, bounce(f) * 1.5F, 0.0F);
        emotePose.torso(0.0F, f3 * 0.4F, -f3 * 0.1F);
        emotePose.head(0.1F, -f3 * 0.3F, f3 * 0.3F);
        emotePose.arms(-2.2F - f2 * 0.4F, -0.3F, 0.9F + f3 * 0.5F, -0.3F, 0.0F, -0.3F - f3 * 0.3F);
        emotePose.legs(-0.15F, 0.2F, 0.15F, -0.2F);
    }

    static void orangeArms(EmotePose emotePose, float f) {
        float f2 = wave(f, 1.0F);
        emotePose.root(0.0F, bounce(f * 2.0F), f2 * 0.35F);
        emotePose.torso(0.0F, -f2 * 0.3F, 0.0F);
        emotePose.head(0.0F, f2 * 0.2F, 0.0F);
        emotePose.arms(-1.5F, -0.5F + f2 * 0.9F, 0.1F, -1.5F, 0.5F + f2 * 0.9F, -0.1F);
        emotePose.legs(0.0F, 0.1F, 0.0F, -0.1F);
    }

    static void orangeKick(EmotePose emotePose, float f) {
        float rootX = snapSway(f);
        emotePose.root(rootX, bounce(f) * 2.0F, 0.0F);
        emotePose.torso(0.05F, 0.0F, 0.0F);
        emotePose.arms(-1.3F - rootX * 0.9F, -0.3F, 0.3F, -1.3F + rootX * 0.9F, 0.3F, -0.3F);
        emotePose.legs(-positivePart(rootX) * 0.9F, 0.1F, -positivePart(-rootX) * 0.9F, -0.1F);
    }

    static void orangeTwist(EmotePose emotePose, float f) {
        float f2 = wave(f, 2.0F);
        emotePose.root(f2 * 1.5F, bounce(f * 2.0F) * 1.2F, f2 * 0.7F);
        emotePose.torso(0.0F, -f2 * 0.5F, 0.0F);
        emotePose.head(0.0F, -f2 * 0.2F, 0.0F);
        emotePose.arms(-0.3F - f2 * 0.6F, 0.0F, 1.5F + f2 * 0.3F, -0.3F + f2 * 0.6F, 0.0F, -1.5F + f2 * 0.3F);
        emotePose.legs(0.0F, 0.12F, 0.0F, -0.12F);
    }

    static void defaultPump(EmotePose emotePose, float f) {
        float rootX = snapSway(f);
        float delta = (rootX + 1.0F) * 0.5F;
        emotePose.root(rootX, bounce(f) * 1.5F, 0.0F);
        emotePose.torso(0.0F, rootX * 0.25F, 0.0F);
        emotePose.head(-0.1F, -rootX * 0.2F, 0.0F);
        emotePose.arms(MathHelper.lerp(delta, -0.4F, -3.0F), -0.1F, 0.35F, MathHelper.lerp(delta, -3.0F, -0.4F), 0.1F, -0.35F);
        emotePose.legs(-positivePart(rootX) * 0.3F, 0.12F, -positivePart(-rootX) * 0.3F, -0.12F);
    }

    static void defaultSnake(EmotePose emotePose, float f) {
        float f2 = wave(f, 2.0F);
        emotePose.root(f2 * 1.5F, bounce(f), 0.0F);
        emotePose.torso(0.0F, f2 * 0.2F, f2 * 0.1F);
        emotePose.head(0.0F, 0.0F, f2 * 0.2F);
        emotePose.arms(-0.2F, 0.0F, 1.7F + wave(f, 1.0F) * 0.4F, -0.2F, 0.0F, -1.7F - wave(f - 0.25F, 1.0F) * 0.4F);
        emotePose.legs(0.0F, 0.1F, 0.0F, -0.1F);
    }

    static void defaultBump(EmotePose emotePose, float f) {
        float snapSway2 = snapSway(f);
        emotePose.root(snapSway2 * 2.5F, bounce(f * 2.0F) * 0.8F, snapSway2 * 0.45F);
        emotePose.torso(0.0F, -snapSway2 * 0.35F, snapSway2 * 0.05F);
        emotePose.head(0.0F, -snapSway2 * 0.1F, 0.0F);
        emotePose.arms(0.2F, 0.0F, 0.75F, 0.2F, 0.0F, -0.75F);
        emotePose.legs(-positivePart(snapSway2) * 0.35F, 0.1F, -positivePart(-snapSway2) * 0.35F, -0.1F);
    }

    private static void dabSide(EmotePose emotePose, float f) {
        float f2 = smooth(f * 3.0F);
        emotePose.root(0.0F, -0.5F * f2, 0.0F);
        emotePose.torso(0.12F * f2, 0.3F * f2, 0.0F);
        emotePose.head(0.7F * f2, -0.55F * f2, 0.15F * f2);
        emotePose.arms(0.0F, 0.0F, 2.3F * f2, -2.0F * f2, 1.1F * f2, 0.0F);
        emotePose.legs(0.0F, 0.12F * f2, 0.0F, -0.12F * f2);
    }

    static void dab(EmotePose emotePose, float f) {
        dabSide(emotePose, f);
        MIRROR_POSE.reset();
        dabSide(MIRROR_POSE, f - 2.0F);
        MIRROR_POSE.mirror();
        emotePose.blendToward(MIRROR_POSE, smooth((f - 2.0F) * 2.0F));
    }

    static void celebrate(EmotePose emotePose, float f) {
        float rightArmRoll = 2.4F + wave(f, 1.0F) * 0.15F;
        emotePose.root(0.0F, bounce(f * 2.0F) * 2.0F, 0.0F);
        emotePose.torso(-0.1F, 0.0F, 0.0F);
        emotePose.head(-0.3F, 0.0F, 0.0F);
        emotePose.arms(-0.2F, 0.0F, rightArmRoll, -0.2F, 0.0F, -rightArmRoll);
        emotePose.legs(0.0F, 0.3F, 0.0F, -0.3F);
    }

    static void griddyStep(EmotePose emotePose, float f) {
        float snapSway2 = snapSway(f);
        emotePose.root(snapSway2 * 1.4F, bounce(f * 2.0F) * 1.6F, 0.0F);
        emotePose.torso(0.3F, snapSway2 * 0.25F, 0.0F);
        emotePose.head(0.25F, 0.0F, snapSway2 * 0.1F);
        emotePose.arms(-0.3F, 0.0F, 1.45F + snapSway2 * 0.2F, -0.3F, 0.0F, -1.45F + snapSway2 * 0.2F);
        emotePose.legs(-positivePart(snapSway2) * 0.7F, positivePart(snapSway2) * 0.3F, -positivePart(-snapSway2) * 0.7F, -positivePart(-snapSway2) * 0.3F);
    }

    static void griddyWide(EmotePose emotePose, float f) {
        float rightArmRoll = 1.5F + wave(f, 1.0F) * 0.7F;
        emotePose.root(0.0F, -0.8F + bounce(f * 2.0F) * 1.8F, 0.0F);
        emotePose.torso(0.2F, 0.0F, 0.0F);
        emotePose.head(0.25F, 0.0F, 0.0F);
        emotePose.arms(-0.2F, 0.0F, rightArmRoll, -0.2F, 0.0F, -rightArmRoll);
        emotePose.legs(0.0F, 0.38F, 0.0F, -0.38F);
    }

    static void griddyLean(EmotePose emotePose, float f) {
        float f2 = wave(f, 2.0F);
        emotePose.root(f2 * 1.8F, bounce(f) * 1.5F, f2 * 0.15F);
        emotePose.torso(0.4F, f2 * 0.4F, -f2 * 0.1F);
        emotePose.head(0.3F, -f2 * 0.3F, 0.0F);
        emotePose.arms(0.5F, 0.0F, 0.5F, 0.5F, 0.0F, -0.5F);
        emotePose.legs(-f2 * 0.4F, 0.2F, f2 * 0.4F, -0.2F);
    }

    static void shuffleRun(EmotePose emotePose, float f) {
        float f2 = wave(f, 1.0F);
        emotePose.root(0.0F, bounce(f * 2.0F), 0.0F);
        emotePose.torso(0.12F, 0.0F, 0.0F);
        emotePose.arms(-1.2F - f2 * 0.8F, 0.0F, 0.2F, -1.2F + f2 * 0.8F, 0.0F, -0.2F);
        emotePose.legs(f2 * 0.9F, 0.05F, -f2 * 0.9F, -0.05F);
    }

    static void shuffleSlide(EmotePose emotePose, float f) {
        float f2 = wave(f, 2.0F);
        emotePose.root(f2 * 3.0F, bounce(f * 2.0F) * 0.6F, 0.0F);
        emotePose.torso(0.1F, 0.0F, f2 * 0.05F);
        emotePose.arms(-0.6F, 0.0F, 0.4F + f2 * 0.25F, -0.6F, 0.0F, -0.4F + f2 * 0.25F);
        emotePose.legs(-positivePart(f2) * 0.5F, 0.1F + positivePart(f2) * 0.3F, -positivePart(-f2) * 0.5F, -0.1F - positivePart(-f2) * 0.3F);
    }

    static void gangnamRide(EmotePose emotePose, float f) {
        float snapSway2 = snapSway(f);
        emotePose.root(0.0F, bounce(f * 2.0F) * 2.2F, 0.0F);
        emotePose.torso(0.15F, 0.0F, 0.0F);
        emotePose.arms(-1.1F, -0.5F, 0.1F + snapSway2 * 0.15F, -1.4F, 0.5F, -0.1F + snapSway2 * 0.15F);
        emotePose.legs(-0.5F - positivePart(snapSway2) * 0.5F, 0.35F, -0.5F - positivePart(-snapSway2) * 0.5F, -0.35F);
    }

    static void gangnamLasso(EmotePose emotePose, float f) {
        float snapSway2 = snapSway(f);
        float value = (float) (Math.PI * 2) * f * 2.0F;
        emotePose.root(0.0F, bounce(f * 2.0F) * 2.2F, 0.0F);
        emotePose.torso(0.1F, 0.0F, 0.0F);
        emotePose.head(0.0F, 0.0F, 0.1F);
        emotePose.arms(-2.9F, MathHelper.sin(value) * 0.5F, 0.3F + MathHelper.cos(value) * 0.3F, -0.2F, 0.0F, -0.6F);
        emotePose.legs(-0.5F - positivePart(snapSway2) * 0.5F, 0.35F, -0.5F - positivePart(-snapSway2) * 0.5F, -0.35F);
    }

    static void gangnamCross(EmotePose emotePose, float f) {
        float f2 = wave(f, 1.0F);
        emotePose.root(0.0F, bounce(f * 2.0F) * 2.0F, 0.0F);
        emotePose.torso(0.1F, 0.0F, 0.0F);
        emotePose.head(0.0F, 0.0F, f2 * 0.15F);
        emotePose.arms(-1.5F, -1.0F + f2 * 0.2F, 0.0F, -1.5F, 1.0F - f2 * 0.2F, 0.0F);
        emotePose.legs(-0.2F - f2 * 0.3F, 0.2F, -0.2F + f2 * 0.3F, -0.2F);
    }

    static void thrillerShamble(EmotePose emotePose, float f) {
        float snapSway2 = snapSway(f);
        emotePose.root(snapSway2 * 0.8F, bounce(f) * 0.8F, 0.0F);
        emotePose.torso(0.2F, snapSway2 * 0.2F, snapSway2 * 0.08F);
        emotePose.head(0.35F, snapSway2 * 0.2F, snapSway2 * 0.35F);
        emotePose.arms(-1.5F + snapSway2 * 0.12F, 0.05F, 0.1F, -1.5F - snapSway2 * 0.12F, -0.05F, -0.1F);
        emotePose.legs(-positivePart(snapSway2) * 0.7F, 0.08F, -positivePart(-snapSway2) * 0.7F, -0.08F);
    }

    static void thrillerClaw(EmotePose emotePose, float f) {
        float barEnvelope2 = barEnvelope(f);
        float f3 = wave(f, 0.25F) * 0.05F;
        emotePose.root(0.0F, -barEnvelope2 + bounce(f) * 0.4F, 0.0F);
        emotePose.torso(0.35F * barEnvelope2, 0.0F, 0.0F);
        emotePose.head(0.5F * barEnvelope2, wave(f, 4.0F) * 0.6F * barEnvelope2, 0.3F * barEnvelope2);
        emotePose.arms((-2.0F + f3) * barEnvelope2, -0.2F * barEnvelope2, 0.5F * barEnvelope2, (-2.0F - f3) * barEnvelope2, 0.2F * barEnvelope2, -0.5F * barEnvelope2);
        emotePose.legs(-0.35F * barEnvelope2, 0.3F * barEnvelope2, -0.35F * barEnvelope2, -0.3F * barEnvelope2);
    }

    static void twirlSpin(EmotePose emotePose, float f) {
        float rootYaw = f < 2.0F ? (float) (Math.PI * 2) * smooth(f / 2.0F) : 0.0F;
        emotePose.root(0.0F, bounce(f) * 1.5F, rootYaw);
        emotePose.torso(0.0F, 0.0F, 0.0F);
        emotePose.head(-0.15F, 0.0F, 0.0F);
        emotePose.arms(-3.0F, -0.6F, 0.3F, -3.0F, 0.6F, -0.3F);
        emotePose.legs(0.0F, 0.08F, 0.0F, -0.08F);
    }

    private static EmotePose newPose() {
        return new EmotePose();
    }
}
