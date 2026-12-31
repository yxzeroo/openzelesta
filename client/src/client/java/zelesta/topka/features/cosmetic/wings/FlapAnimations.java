package zelesta.topka.features.cosmetic.wings;

import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import zelesta.topka.features.cosmetic.model.GeoBone;
import zelesta.topka.features.cosmetic.model.GeoModel;

@Environment(EnvType.CLIENT)
public final class FlapAnimations {
    private static final float[] DRAGON_FLAP_RATES = new float[]{0.9F, 1.0F, 1.0F};
    private static final Map<Integer, float[]> DRAGON_WEIGHTS = new HashMap<>();

    private FlapAnimations() {
    }

    public static void angel(GeoModel geoModel, AbstractClientPlayerEntity player) {
        float f = animationSeconds(player) * 200.0F;
        geoModel.resetToBasePose();
        scaleRoots(geoModel, 0.6F, 0.6F, 0.6F);
        rotateAndMoveBone(
            geoModel,
            "Left_Wing",
            -18.2468F + cosDegrees(10.0F + f) * 10.0F,
            -36.3088F + sinDegrees(10.0F + f) * 15.0F,
            18.01613F,
            -0.0288F,
            0.20524F,
            1.18197F
        );
        rotateAndMoveBone(
            geoModel,
            "Right_Wing",
            -18.2468F + cosDegrees(10.0F + f) * 10.0F,
            36.3088F - sinDegrees(10.0F + f) * 15.0F,
            -18.01609F,
            -0.0288F,
            0.2052F,
            1.18197F
        );
        rotateAndMoveBone(
            geoModel,
            "bone6",
            1.1552F - cosDegrees(10.0F + f) * 10.0F,
            -0.543F - cosDegrees(f) * 25.0F,
            3.16854F,
            -0.90088F,
            0.04987F,
            -0.43119F
        );
        rotateAndMoveBone(
            geoModel, "bone4", 1.1552F - cosDegrees(10.0F + f) * 10.0F, 0.543F + cosDegrees(f) * 25.0F, -3.1685F, 0.9009F, 0.04987F, -0.43119F
        );
        rotateBone(geoModel, "bone7", cosDegrees(10.0F + f) * 5.0F, -sinDegrees(10.0F + f) * 15.0F, -sinDegrees(10.0F + f) * 15.0F);
        rotateBone(geoModel, "bone5", cosDegrees(10.0F + f) * 5.0F, sinDegrees(10.0F + f) * 15.0F, sinDegrees(10.0F + f) * 15.0F);
        rotateAndMoveBone(geoModel, "bone3", -0.0082F + cosDegrees(f) * 10.0F, 12.49978F, -7.57475F, -0.87628F, 1.75491F, 0.39042F);
        rotateAndMoveBone(geoModel, "bone8", -0.0082F + cosDegrees(f) * 10.0F, -12.4998F, 7.5748F, 0.8763F, 1.75491F, 0.39042F);
        rotateBone(geoModel, "bone2", 6.4724F - cosDegrees(60.0F + f) * 5.0F, 5.1344F + sinDegrees(60.0F + f) * 5.0F, -12.5338F);
        rotateBone(geoModel, "bone9", 6.4724F - cosDegrees(60.0F + f) * 5.0F, -5.1344F - sinDegrees(60.0F + f) * 5.0F, 12.5338F);
        rotateAndMoveBone(
            geoModel,
            "bone10",
            6.4876F + cosDegrees(200.0F + f) * 5.0F,
            -0.97F + sinDegrees(300.0F + f) * 5.0F,
            -6.9044F - sinDegrees(220.0F + f) * 7.0F,
            -0.89933F,
            -0.02767F,
            -0.01524F
        );
        rotateAndMoveBone(
            geoModel,
            "bone11",
            6.4876F + cosDegrees(200.0F + f) * 5.0F,
            0.97F - sinDegrees(300.0F + f) * 5.0F,
            6.9044F + sinDegrees(220.0F + f) * 7.0F,
            0.8993F,
            -0.0277F,
            -0.0152F
        );
    }

    public static void demon(GeoModel geoModel, AbstractClientPlayerEntity player) {
        float f = animationSeconds(player) * 200.0F;
        geoModel.resetToBasePose();
        scaleRoots(geoModel, 0.6F, 0.6F, 0.6F);
        rotateBone(geoModel, "Wing3", cosDegrees(f) * 15.0F + 10.0F, 45.0F - cosDegrees(f) * 15.0F, 0.0F);
        rotateBone(geoModel, "Wing2", cosDegrees(f) * 15.0F + 10.0F, -45.0F + cosDegrees(f) * 15.0F, 0.0F);
        rotateBone(geoModel, "bone8", 0.0F, -cosDegrees(50.0F - f) * 20.0F, 0.0F);
        rotateBone(geoModel, "bone2", 0.0F, cosDegrees(50.0F - f) * 20.0F, 0.0F);
        rotateBone(geoModel, "bone9", 0.0F, -cosDegrees(80.0F - f) * 25.0F, 0.0F);
        rotateBone(geoModel, "bone3", 0.0F, cosDegrees(80.0F - f) * 25.0F, 0.0F);
    }

    public static void dragon(GeoModel geoModel, AbstractClientPlayerEntity player) {
        float animationSeconds2 = animationSeconds(player);
        float[] dragonWeights2 = dragonWeights(player);
        float f2 = DRAGON_FLAP_RATES[0] * dragonWeights2[0] + DRAGON_FLAP_RATES[1] * dragonWeights2[1] + DRAGON_FLAP_RATES[2] * dragonWeights2[2];
        geoModel.resetToBasePose();
        scaleRoots(geoModel, f2, f2, f2);
        float[] floats2 = blendByWeights(
            dragonWeights2,
            new float[]{1.2F + cosDegrees(90.0F + animationSeconds2 * 300.0F) * 0.2F, 1.0F, 1.1F},
            new float[]{1.2F + cosDegrees(90.0F + animationSeconds2 * 600.0F) * 0.2F, 1.0F, 1.1F},
            new float[]{1.4F, 1.0F, 1.1F}
        );
        rotateAndScaleBone(
            geoModel,
            "left_wing",
            blendByWeights(
                dragonWeights2,
                new float[]{cosDegrees(-60.0F + animationSeconds2 * 300.0F) * 10.0F, -30.0F + cosDegrees(animationSeconds2 * 300.0F) * 20.0F, 0.0F},
                new float[]{7.8279F + cosDegrees(-60.0F + animationSeconds2 * 600.0F) * 10.0F, -27.5839F + cosDegrees(animationSeconds2 * 600.0F) * 20.0F, -12.46225F},
                new float[]{cosDegrees(animationSeconds2 * 2200.0F) * -2.0F, cosDegrees(animationSeconds2 * 120.0F) * -5.0F, cosDegrees(30.0F + animationSeconds2 * 120.0F) * -5.0F}
            ),
            floats2
        );
        rotateAndScaleBone(
            geoModel,
            "right_wing",
            blendByWeights(
                dragonWeights2,
                new float[]{cosDegrees(-60.0F + animationSeconds2 * 300.0F) * 10.0F, 30.0F + cosDegrees(animationSeconds2 * 300.0F) * -20.0F, 0.0F},
                new float[]{7.8279F + cosDegrees(-60.0F + animationSeconds2 * 600.0F) * 10.0F, 27.5839F + cosDegrees(animationSeconds2 * 600.0F) * -20.0F, 12.46225F},
                new float[]{cosDegrees(30.0F + animationSeconds2 * 2500.0F) * -2.0F, cosDegrees(animationSeconds2 * 120.0F) * 5.0F, cosDegrees(30.0F + animationSeconds2 * 120.0F) * 5.0F}
            ),
            floats2
        );
        rotateAndScaleBone(
            geoModel,
            "left_tip",
            blendByWeights(
                dragonWeights2,
                new float[]{0.0F, cosDegrees(90.0F + animationSeconds2 * 300.0F) * -20.0F, 0.0F},
                new float[]{0.0F, cosDegrees(90.0F + animationSeconds2 * 600.0F) * -20.0F, 0.0F},
                new float[]{0.0F, cosDegrees(-90.0F + animationSeconds2 * 120.0F) * -10.0F, 0.0F}
            ),
            null
        );
        rotateAndScaleBone(
            geoModel,
            "right_tip",
            blendByWeights(
                dragonWeights2,
                new float[]{0.0F, cosDegrees(90.0F + animationSeconds2 * 300.0F) * 20.0F, 0.0F},
                new float[]{0.0F, cosDegrees(90.0F + animationSeconds2 * 600.0F) * 20.0F, 0.0F},
                new float[]{0.0F, cosDegrees(animationSeconds2 * 120.0F) * 10.0F, 0.0F}
            ),
            null
        );
    }

    private static float[] dragonWeights(AbstractClientPlayerEntity player) {
        if (player == null) {
            return new float[]{1.0F, 0.0F, 0.0F};
        } else {
            if (DRAGON_WEIGHTS.size() > 128) {
                DRAGON_WEIGHTS.clear();
            }

            float[] ifAbsent = DRAGON_WEIGHTS.computeIfAbsent(player.getId(), i -> new float[]{1.0F, 0.0F, 0.0F});
            int i2 = player.isGliding() ? 2 : (player.getAbilities().flying ? 1 : 0);
            float f = 0.0F;

            for (int j = 0; j < ifAbsent.length; j++) {
                ifAbsent[j] += ((j == i2 ? 1.0F : 0.0F) - ifAbsent[j]) * 0.1F;
                f += ifAbsent[j];
            }

            float[] floats = new float[ifAbsent.length];

            for (int k = 0; k < ifAbsent.length; k++) {
                floats[k] = ifAbsent[k] / f;
            }

            return floats;
        }
    }

    private static float[] blendByWeights(float[] floats, float[] floats2, float[] floats3, float[] floats4) {
        return new float[]{
            floats2[0] * floats[0] + floats3[0] * floats[1] + floats4[0] * floats[2],
            floats2[1] * floats[0] + floats3[1] * floats[1] + floats4[1] * floats[2],
            floats2[2] * floats[0] + floats3[2] * floats[1] + floats4[2] * floats[2]
        };
    }

    private static float animationSeconds(AbstractClientPlayerEntity player) {
        if (player == null) {
            return (float)(System.currentTimeMillis() % 360000L) / 1000.0F;
        } else {
            float tickProgress = MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(false);
            return (player.age + tickProgress) / 20.0F % 360.0F;
        }
    }

    private static void scaleRoots(GeoModel geoModel, float f, float f2, float f3) {
        for (GeoBone root : geoModel.roots) {
            float[] basePose = geoModel.basePose(root);
            root.scaleX = basePose[6] * f;
            root.scaleY = basePose[7] * f2;
            root.scaleZ = basePose[8] * f3;
        }
    }

    private static void rotateBone(GeoModel geoModel, String text, float f, float f2, float f3) {
        GeoBone geoBone = geoModel.bone(text);
        if (geoBone != null) {
            float[] basePose = geoModel.basePose(geoBone);
            geoBone.rotX = basePose[0] + (float)Math.toRadians(-f);
            geoBone.rotY = basePose[1] + (float)Math.toRadians(-f2);
            geoBone.rotZ = basePose[2] + (float)Math.toRadians(f3);
        }
    }

    private static void rotateAndMoveBone(
        GeoModel geoModel, String text, float f, float f2, float f3, float f4, float f5, float f6
    ) {
        rotateBone(geoModel, text, f, f2, f3);
        GeoBone geoBone = geoModel.bone(text);
        if (geoBone != null) {
            float[] basePose = geoModel.basePose(geoBone);
            geoBone.offsetX = basePose[3] + f4;
            geoBone.offsetY = basePose[4] + f5;
            geoBone.offsetZ = basePose[5] + f6;
        }
    }

    private static void rotateAndScaleBone(GeoModel geoModel, String text, float[] floats, float[] floats2) {
        rotateBone(geoModel, text, floats[0], floats[1], floats[2]);
        GeoBone geoBone = geoModel.bone(text);
        if (geoBone != null && floats2 != null) {
            float[] basePose = geoModel.basePose(geoBone);
            geoBone.scaleX = basePose[6] * floats2[0];
            geoBone.scaleY = basePose[7] * floats2[1];
            geoBone.scaleZ = basePose[8] * floats2[2];
        }
    }

    private static float cosDegrees(float f) {
        return (float)Math.cos(Math.toRadians(f));
    }

    private static float sinDegrees(float f) {
        return (float)Math.sin(Math.toRadians(f));
    }
}
