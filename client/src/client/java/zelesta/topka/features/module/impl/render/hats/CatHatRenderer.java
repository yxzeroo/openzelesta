package zelesta.topka.features.module.impl.render.hats;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;

@Environment(EnvType.CLIENT)
final class CatHatRenderer {
    private static final float[][] EAR_OUTLINE = buildOutline();
    private static final float[] EAR_CENTER = centroid(EAR_OUTLINE);
    private static final float EAR_HALF_THICKNESS = 0.016F;
    private static final float EAR_CUP_DEPTH = 0.03F;
    private static final float INNER_RING_SCALE = 0.8F;
    private static final float CORE_RING_SCALE = 0.5F;
    private static final float EAR_OFFSET_X = 0.16F;
    private static final float EAR_SPLAY = 0.3F;
    private static final float EAR_TILT = 0.16F;
    private static final float[] SIDES = new float[]{1.0F, -1.0F};
    private static final int TUFT_COUNT = 5;
    private static final int MAX_TRACKED_PLAYERS = 128;
    private static final double SMOOTHING_RATE = 8.0;
    private static final Map<Integer, EarState> EAR_STATES = new HashMap<>();

    private CatHatRenderer() {
    }

    static void render(HatMesh hatCanvas, CatHatColor catHatColor, float f, AbstractClientPlayerEntity player) {
        EarState helper = trackedState(player);
        float getId = player.getId();
        float f3 = MathHelper.clamp(helper.speed * 3.0F, 0.0F, 0.45F);
        float f4 = MathHelper.clamp(-helper.headTurn * 0.012F, -0.25F, 0.25F);
        float f5 = twitchAngle(f, getId);
        float f6 = (float)Math.sin(f * 0.9F + getId) * 0.02F;
        float f7 = flickAmount(f, getId);
        float f8 = (long)((f + getId * 1.9F) / flickPeriod(getId)) % 2L == 0L ? 1.0F : -1.0F;

        for (float f9 : SIDES) {
            float f10 = f9 == f8 ? f7 : 0.0F;
            float f11 = -f9 * (EAR_SPLAY + f6 * f9 + f10 * 0.55F) + f4 + f5;
            float f12 = 0.16F - f3 - f10 * 0.25F + (float)Math.sin(f * 1.3F + getId + f9) * 0.012F;
            drawEar(hatCanvas, f9, catHatColor, f11, f12);
        }
    }

    private static EarState trackedState(AbstractClientPlayerEntity player) {
        if (EAR_STATES.size() > MAX_TRACKED_PLAYERS) {
            EAR_STATES.clear();
        }

        EarState ifAbsent = EAR_STATES.computeIfAbsent(player.getId(), i -> new EarState());
        long nanoTime = System.nanoTime();
        double d = MathHelper.clamp((nanoTime - ifAbsent.lastNanos) / 1.0E9, 0.0, 0.5);
        ifAbsent.lastNanos = nanoTime;
        float f = (float)(1.0 - Math.exp(-8.0 * d));
        ifAbsent.speed = ifAbsent.speed + ((float)player.getVelocity().horizontalLength() - ifAbsent.speed) * f;
        ifAbsent.headTurn = ifAbsent.headTurn + (MathHelper.wrapDegrees(player.headYaw - player.lastHeadYaw) - ifAbsent.headTurn) * f;
        return ifAbsent;
    }

    private static float flickPeriod(float f) {
        return 7.0F + Math.abs((int)f) % 5 * 1.3F;
    }

    private static float flickAmount(float f, float f2) {
        float flickPeriod2 = flickPeriod(f2);
        float f4 = (f + f2 * 1.9F) % flickPeriod2;
        float f5 = f4 / 0.28F;
        return f5 < 1.0F ? (float)Math.sin(Math.PI * f5) : 0.0F;
    }

    private static float twitchAngle(float f, float f2) {
        float f3 = 30.0F + Math.abs((int)f2) % 21;
        float f4 = (f + f2 * 5.3F) % f3;
        float f5 = f4 / 1.1F;
        return f5 >= 1.0F ? 0.0F : (float)(Math.sin(f5 * Math.PI * 7.0) * Math.sin(Math.PI * f5) * 0.38);
    }

    private static void drawEar(HatMesh hatCanvas, float f, CatHatColor catHatColor, float f2, float f3) {
        Matrix4f matrix4f = new Matrix4f(hatCanvas.matrix()).translate(f * 0.16F, -0.015F, -0.02F).rotateZ(f2).rotateX(f3);
        HatMesh hatCanvas2 = hatCanvas.with(matrix4f);
        int color2 = HatMesh.mix(catHatColor.fur, catHatColor.pink, 0.25F);
        int color3 = HatMesh.mix(catHatColor.fur, catHatColor.pink, 0.6F);
        int color = HatMesh.mix(catHatColor.fur, catHatColor.pink, 0.9F);
        HatMesh.P spot = HatMesh.p(f * EAR_CENTER[0], EAR_CENTER[1], cupDepth(0.0F), color);
        HatMesh.P spot2 = HatMesh.p(f * EAR_CENTER[0], EAR_CENTER[1], -0.048F, HatMesh.shade(catHatColor.furDark, 0.9F));
        int length = EAR_OUTLINE.length;

        for (int j = 0; j < length; j++) {
            int i4 = (j + 1) % length;
            HatMesh.P spot3 = outlinePoint(j, f, 1.0F, 0.016F, catHatColor.fur);
            HatMesh.P spot4 = outlinePoint(i4, f, 1.0F, 0.016F, catHatColor.fur);
            HatMesh.P spot5 = outlinePoint(j, f, 1.0F, -0.016F, catHatColor.furDark);
            HatMesh.P spot6 = outlinePoint(i4, f, 1.0F, -0.016F, catHatColor.furDark);
            hatCanvas2.quad(spot5, spot6, spot4, spot3);
            hatCanvas2.tri(spot6, spot5, spot2);
            HatMesh.P spot7 = outlinePoint(j, f, 0.8F, cupDepth(0.8F), color2);
            HatMesh.P spot8 = outlinePoint(i4, f, 0.8F, cupDepth(0.8F), color2);
            HatMesh.P spot9 = outlinePoint(j, f, 0.5F, cupDepth(0.5F), color3);
            HatMesh.P spot10 = outlinePoint(i4, f, 0.5F, cupDepth(0.5F), color3);
            hatCanvas2.quad(spot3, spot4, spot8, spot7);
            hatCanvas2.quad(spot7, spot8, spot10, spot9);
            hatCanvas2.tri(spot9, spot10, spot);
        }

        drawTufts(hatCanvas2, f, catHatColor);
    }

    private static void drawTufts(HatMesh hatCanvas, float f, CatHatColor catHatColor) {
        float f2 = cupDepth(0.45F) + 0.004F;

        for (int i = 0; i < 5; i++) {
            float delta = (i + 0.5F) / 5.0F;
            float f3 = MathHelper.lerp(delta, -0.055F, 0.06F);
            float f4 = 0.08F + 0.05F * (1.0F - Math.abs(delta - 0.5F) * 2.0F);
            hatCanvas.line(
                HatMesh.p(f * f3, 0.012F, f2, HatMesh.alpha(catHatColor.tuft, 0.0F)),
                HatMesh.p(f * (f3 * 0.7F + 0.01F), f4, f2 - 0.002F, HatMesh.alpha(catHatColor.tuft, 0.85F))
            );
        }
    }

    private static float cupDepth(float f) {
        return 0.016F - EAR_CUP_DEPTH * (1.0F - f * f);
    }

    private static HatMesh.P outlinePoint(int i, float f, float f2, float f3, int color) {
        float f4 = EAR_CENTER[0] + (EAR_OUTLINE[i][0] - EAR_CENTER[0]) * f2;
        float f5 = EAR_CENTER[1] + (EAR_OUTLINE[i][1] - EAR_CENTER[1]) * f2;
        return HatMesh.p(f * f4, f5, f3, color);
    }

    private static float[] centroid(float[][] floats) {
        float f = 0.0F;
        float f2 = 0.0F;

        for (float[] floats2 : floats) {
            f += floats2[0];
            f2 += floats2[1];
        }

        return new float[]{f / floats.length, f2 / floats.length};
    }

    private static float[][] buildOutline() {
        List<float[]> floats = new ArrayList<>();
        addCurve(floats, -0.095F, 0.0F, -0.025F, 0.1F, 0.012F, 0.235F);
        addCurve(floats, 0.012F, 0.235F, 0.095F, 0.15F, 0.115F, 0.0F);
        addCurve(floats, 0.115F, 0.0F, 0.01F, -0.025F, -0.095F, 0.0F);
        float[][] floats2 = new float[floats.size() * 2][];

        for (int i = 0; i < floats.size(); i++) {
            float[] floats3 = floats.get(i);
            float[] floats4 = floats.get((i + 1) % floats.size());
            floats2[i * 2] = new float[]{floats3[0] * 0.75F + floats4[0] * 0.25F, floats3[1] * 0.75F + floats4[1] * 0.25F};
            floats2[i * 2 + 1] = new float[]{floats3[0] * 0.25F + floats4[0] * 0.75F, floats3[1] * 0.25F + floats4[1] * 0.75F};
        }

        return floats2;
    }

    private static void addCurve(List<float[]> floats, float f, float f2, float f3, float f4, float f5, float f6) {
        int b = 10;

        for (int i = 0; i < b; i++) {
            float f7 = (float)i / b;
            float f8 = 1.0F - f7;
            floats.add(
                new float[]{
                    f8 * f8 * f + 2.0F * f8 * f7 * f3 + f7 * f7 * f5,
                    f8 * f8 * f2 + 2.0F * f8 * f7 * f4 + f7 * f7 * f6
                }
            );
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class EarState {
        float speed;
        float headTurn;
        long lastNanos = System.nanoTime();
    }
}
