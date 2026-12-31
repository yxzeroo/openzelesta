package zelesta.topka.features.module.impl.render.hats;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class CrownRenderer {
    private static final int RING_SEGMENTS = 72;
    private static final int SPIKE_COUNT = 8;
    private static final float INNER_RADIUS = 0.3F;
    private static final float OUTER_RADIUS = 0.335F;
    private static final float SPIKE_THICKNESS = 0.014F;
    private static final float BAND_HEIGHT = 0.09F;
    private static final float TALL_SPIKE_HEIGHT = 0.18F;
    private static final float SHORT_SPIKE_HEIGHT = 0.105F;
    private static final float SPIKE_HALF_ANGLE = 0.25F;
    private static final float[] CAP_RADII = new float[]{0.321F, 0.22F, 0.11F, 0.0F};
    private static final float[] CAP_HEIGHTS = new float[]{0.080000006F, 0.120000005F, 0.14500001F, 0.155F};

    private CrownRenderer() {
    }

    static void render(HatMesh hatCanvas, int i, int color) {
        int i3 = HatMesh.shade(i, 0.6F);
        int color2 = HatMesh.mix(i, -1, 0.4F);
        int i5 = HatMesh.shade(color, 0.5F);
        drawBand(hatCanvas, i, i3, color2);
        drawCap(hatCanvas, i5);

        for (int j = 0; j < 8; j++) {
            boolean flag = j % 2 == 0;
            float f = (float)((Math.PI * 2) * j / 8.0);
            drawSpike(hatCanvas, f, flag ? TALL_SPIKE_HEIGHT : SHORT_SPIKE_HEIGHT, i, i3, color2);
            float f2 = 0.3149F;
            float f3 = (float)Math.cos(f) * f2;
            float f4 = (float)Math.sin(f) * f2;
            if (flag) {
                hatCanvas.sphere(f3, 0.292F, f4, 0.026F, 5, 8, color);
                float f5 = 0.347F;
                hatCanvas.diamond(
                    (float)Math.cos(f) * f5,
                    0.045F,
                    (float)Math.sin(f) * f5,
                    0.022F,
                    0.032F,
                    color,
                    HatMesh.mix(color, -1, 0.55F)
                );
            } else {
                hatCanvas.sphere(f3, 0.21F, f4, 0.017F, 4, 6, color2);
            }
        }
    }

    private static void drawBand(HatMesh hatCanvas, int i, int color2, int color) {
        float f = 0.016F;

        for (int j = 0; j < RING_SEGMENTS; j++) {
            float f2 = (float)((Math.PI * 2) * j / 72.0);
            float f3 = (float)((Math.PI * 2) * (j + 1) / 72.0);
            drawArcQuad(hatCanvas, f2, f3, 0.3F, 0.0F, 0.335F, 0.09F, color2, i);
            drawArcQuad(hatCanvas, f2, f3, 0.30600002F, 0.0F, 0.30600002F + 0.034999996F * f / 0.09F, f, color, color);
            float f4 = 0.09F - f;
            float f5 = 0.3F + 0.034999996F * f4 / 0.09F + 0.006F;
            drawArcQuad(hatCanvas, f2, f3, f5, f4, 0.34100002F, 0.09F, color, color);
            drawArcQuad(hatCanvas, f2, f3, 0.286F, 0.0F, 0.321F, 0.09F, HatMesh.shade(color2, 0.8F), color2);
            float f6 = (float)Math.cos(f2);
            float f7 = (float)Math.sin(f2);
            float f8 = (float)Math.cos(f3);
            float f9 = (float)Math.sin(f3);
            hatCanvas.quad(
                HatMesh.p(f6 * 0.335F, 0.09F, f7 * 0.335F, color),
                HatMesh.p(f8 * 0.335F, 0.09F, f9 * 0.335F, color),
                HatMesh.p(f8 * 0.321F, 0.09F, f9 * 0.321F, color),
                HatMesh.p(f6 * 0.321F, 0.09F, f7 * 0.321F, color)
            );
        }
    }

    private static void drawArcQuad(HatMesh hatCanvas, float f, float f2, float f3, float f4, float f5, float f6, int color, int color2) {
        float f7 = (float)Math.cos(f);
        float f8 = (float)Math.sin(f);
        float f9 = (float)Math.cos(f2);
        float f10 = (float)Math.sin(f2);
        hatCanvas.quad(
            HatMesh.p(f7 * f3, f4, f8 * f3, color),
            HatMesh.p(f9 * f3, f4, f10 * f3, color),
            HatMesh.p(f9 * f5, f6, f10 * f5, color2),
            HatMesh.p(f7 * f5, f6, f8 * f5, color2)
        );
    }

    private static void drawCap(HatMesh hatCanvas, int i) {
        for (int j = 0; j < CAP_RADII.length - 1; j++) {
            int color = HatMesh.shade(i, 0.75F + 0.2F * j);
            int i3 = HatMesh.shade(i, 0.75F + 0.2F * (j + 1));

            for (int k = 0; k < 36; k++) {
                float f = (float)((Math.PI * 4) * k / 72.0);
                float f2 = (float)((Math.PI * 4) * (k + 1) / 72.0);
                drawArcQuad(hatCanvas, f, f2, CAP_RADII[j], CAP_HEIGHTS[j], CAP_RADII[j + 1], CAP_HEIGHTS[j + 1], color, i3);
            }
        }
    }

    private static void drawSpike(HatMesh hatCanvas, float f, float f2, int color, int color2, int color3) {
        float f3 = 0.09F;
        float f4 = 0.3149F;
        float f5 = 0.349F;
        HatMesh.P spot = ringPoint(f - 0.25F, 0.335F, f3, color);
        HatMesh.P spot2 = ringPoint(f + 0.25F, 0.335F, f3, color);
        HatMesh.P spot3 = ringPoint(f, f5, f3 + f2 * 0.34F, color3);
        HatMesh.P spot4 = ringPoint(f, f4, f3 + f2, color3);
        float f6 = SPIKE_THICKNESS;
        HatMesh.P spot5 = ringPoint(f - 0.25F, 0.335F - f6, f3, color2);
        HatMesh.P spot6 = ringPoint(f + 0.25F, 0.335F - f6, f3, color2);
        HatMesh.P spot7 = ringPoint(f, f4 - f6, f3 + f2, color2);
        hatCanvas.tri(spot, spot3, spot2);
        hatCanvas.tri(spot, spot4, spot3);
        hatCanvas.tri(spot3, spot4, spot2);
        hatCanvas.tri(spot5, spot6, spot7);
        hatCanvas.quad(spot, spot5, spot7, spot4);
        hatCanvas.quad(spot2, spot4, spot7, spot6);
    }

    private static HatMesh.P ringPoint(float f, float f2, float f3, int color) {
        return HatMesh.p((float)Math.cos(f) * f2, f3, (float)Math.sin(f) * f2, color);
    }
}
