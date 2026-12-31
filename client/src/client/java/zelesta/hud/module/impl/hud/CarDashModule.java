package zelesta.hud.module.impl.hud;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.CollisionSolver;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.PieceSize;
import zelesta.hud.hud.ZelestaHud;
import zelesta.hud.module.HudModule;
import zelesta.hud.module.HudModules;
import zelesta.topka.features.module.impl.render.RealisticCars;
import zelesta.topka.features.module.impl.render.cars.SpecHelper;

@Environment(EnvType.CLIENT)
public final class CarDashModule extends HudElement {
    private static final float PANEL_WIDTH = 116.0F;
    private static final float DASH_HEIGHT = 38.0F;
    private static final RealisticCars.HudData PREVIEW_DASH = new RealisticCars.HudData(96.0F, 0.62F, "3", null);
    private RealisticCars.HudData hudData;
    private float displayedSpeed;
    private float displayedRpm;
    private long lastFrameNanos;
    private String trackName;
    private String clippedTrackName;
    private float clippedForWidth;

    public CarDashModule() {
        super("car_dash", false, Anchor.BOTTOM_RIGHT, -8.0F, -8.0F);
    }

    public static void sync(boolean state) {
        HudModule hudModule = HudModules.byId("car_dash");
        if (hudModule != null) {
            hudModule.setState(state);
        }
    }

    @Override
    public int icon() {
        return 57791;
    }

    @Override
    protected boolean drawsBackground() {
        return false;
    }

    public static float[] freeCorner(float f, float f2, List<float[]> floats, float f3, float f4) {
        float f5 = Math.max(0.0F, f3 - f - 8.0F);
        float f6 = Math.max(0.0F, f4 - f2 - 8.0F);
        float f7 = Math.min(f5, 8.0F);
        float f8 = Math.min(f6, 8.0F);
        float f9 = 6.0F;
        if (CollisionSolver.free(f5 - f9, f6 - f9, f + f9 * 2.0F, f2 + f9 * 2.0F, floats)) {
            return new float[]{f5, f6};
        } else if (CollisionSolver.free(f5 - f9, f8 - f9, f + f9 * 2.0F, f2 + f9 * 2.0F, floats)) {
            return new float[]{f5, f8};
        } else {
            return CollisionSolver.free(f7 - f9, f8 - f9, f + f9 * 2.0F, f2 + f9 * 2.0F, floats)
                ? new float[]{f7, f8}
                : CollisionSolver.nearestFree(f5, f6, f, f2, floats, f9, f3, f4, CollisionSolver.MoveCost.UPWARD, 0);
        }
    }

    @Override
    protected float popScale(float f) {
        return 0.92F + 0.08F * f;
    }

    @Override
    protected boolean hasEnoughInfo(HudContext hudContext) {
        return SpecHelper.driving() && !SpecHelper.entering();
    }

    @Override
    protected PieceSize measure(HudContext hudContext) {
        RealisticCars.HudData hudData = hudContext.preview ? PREVIEW_DASH : (this.hasEnoughInfo(hudContext) ? RealisticCars.dash(hudContext.partialTick) : null);
        if (hudData != null) {
            this.hudData = hudData;
            long nanoTime = System.nanoTime();
            float f = (float)(nanoTime - this.lastFrameNanos) * 1.0E-9F;
            this.lastFrameNanos = nanoTime;
            boolean flag = hudContext.preview || f > 0.25F || this.presence.getFloat() < 0.01F || !HudModules.hud().animations();
            this.displayedSpeed = this.displayedSpeed + (hudData.kmh() - this.displayedSpeed) * (flag ? 1.0F : 1.0F - (float)Math.exp(-f * 15.0F));
            this.displayedRpm = this.displayedRpm + (hudData.rpm() - this.displayedRpm) * (flag ? 1.0F : 1.0F - (float)Math.exp(-f * 22.0F));
        }

        return new PieceSize(PANEL_WIDTH, 38.0F + (this.hudData != null && this.hudData.track() != null ? 24 : 0));
    }

    @Override
    protected void render(HudContext hudContext, float w, float f) {
        if (this.hudData != null) {
            DrawContext penalizedPathLength = hudContext.penalizedPathLength;
            float h = Math.min(f, 38.0F);
            ZelestaHud.Cell helper = new ZelestaHud.Cell();
            helper.width = w;
            helper.height = h;
            helper.fill = -16777216;
            ZelestaHud.el(penalizedPathLength, hudContext, helper);
            float f2 = (h - 10.0F) / 2.0F;
            int i = Math.round(this.displayedSpeed * 10.0F);
            String text3 = i < 1000 ? i / 10 + "." + i % 10 : Integer.toString(Math.round(this.displayedSpeed));
            ZelestaHud.txt(penalizedPathLength, hudContext, text3, 8.0F, f2, 21.0F, -1250062, true, 0);
            ZelestaHud.txt(penalizedPathLength, hudContext, "km/h", w - 39.0F, f2 + 1.0F, 11.0F, -7631975, false, 1);
            int accent = hudContext.accent();
            hudContext.fill(w - 29.0F, f2 - 9.0F, 22.0F, 18.0F, 6.0F, 805306368 | accent & 16777215);
            ZelestaHud.txt(penalizedPathLength, hudContext, this.hudData.gear(), w - 18.0F, f2, 15.0F, accent, true, 2);
            float f3 = (w - 14.0F) / 18.0F;

            for (int j = 0; j < 18; j++) {
                float f4 = 8.0F + j * f3;
                float f5 = Math.clamp(18.0F * this.displayedRpm - j, 0.0F, 1.0F);
                int i2 = j >= 16 ? -36760 : accent;
                hudContext.fill(f4, h - 10.0F, f3 - 2.0F, 4.0F, 1.2F, i2 & 16777215 | 905969664);
                hudContext.fill(f4, h - 10.0F, (f3 - 2.0F) * f5, 4.0F, 1.2F, i2);
            }

            float height = f - 38.0F - 4.0F;
            if (this.hudData.track() != null && height > 1.0F) {
                float getAlpha = hudContext.getAlpha;

                try {
                    hudContext.getAlpha = hudContext.getAlpha * Math.clamp(height / 20.0F, 0.0F, 1.0F);
                    ZelestaHud.Cell helper52 = new ZelestaHud.Cell();
                    helper52.y = 42.0F;
                    helper52.width = w;
                    helper52.height = height;
                    helper52.fill = -16777216;
                    helper52.fontSize = 12.0F;
                    helper52.color = -7631975;
                    if (!this.hudData.track().equals(this.trackName) || this.clippedForWidth != w) {
                        this.trackName = this.hudData.track();
                        this.clippedForWidth = w;
                        int i3 = Math.min(30, this.trackName.length());

                        do {
                            this.clippedTrackName = ZelestaHud.clip(this.trackName, i3--);
                        } while (i3 > 1 && ZelestaHud.measureText(hudContext, this.clippedTrackName, 12.0F, false) > w - 16.0F);
                    }

                    helper52.text = this.clippedTrackName;
                    ZelestaHud.el(penalizedPathLength, hudContext, helper52);
                } finally {
                    hudContext.getAlpha = getAlpha;
                }
            }
        }
    }
}
