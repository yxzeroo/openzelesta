package zelesta.hud.module.impl.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.Attachable;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.PieceLayout;
import zelesta.hud.hud.PieceSize;
import zelesta.hud.setting.BooleanSetting;
import zelesta.hud.util.ArgbUtil;

@Environment(EnvType.CLIENT)
public abstract class InfoModule extends HudElement implements Attachable {
    private static final float PANEL_HEIGHT = 16.0F;
    private static final float PADDING = 7.0F;
    private static final float VALUE_FONT_SIZE = 7.4F;
    private static final float UNIT_FONT_SIZE = 6.2F;
    private static final float GRAPH_WIDTH = 30.0F;
    private static final int HISTORY_SIZE = 30;
    private final BooleanSetting showIcon = this.add(new BooleanSetting("show_icon", true)).translatedAs("zelesta.hud.info");
    private final BooleanSetting graph;
    private final float[] valueHistory = new float[30];
    private int historyIndex;
    private int historyCount;
    private final PieceLayout pieceLayout;

    protected InfoModule(String text, Anchor anchor, float f, float f2, boolean flag) {
        super(text, false, anchor, f, f2);
        this.graph = flag ? this.add(new BooleanSetting("graph", true)).translatedAs("zelesta.hud.info") : null;
        this.pieceLayout = this.pieces().icon(PieceLayout.Side.LEFT).build();
    }

    protected abstract String value(HudContext hudContext);

    protected String unit(HudContext hudContext) {
        return "";
    }

    protected abstract int valueIcon();

    @Override
    public int dockIcon() {
        return this.valueIcon();
    }

    @Override
    public String dockText(HudContext hudContext) {
        String unit = this.unit(hudContext);
        return unit.isEmpty() ? this.value(hudContext) : this.value(hudContext) + " " + unit;
    }

    protected int tint(HudContext hudContext) {
        return hudContext.accent();
    }

    protected final void values(float f) {
        this.valueHistory[this.historyIndex] = f;
        this.historyIndex = (this.historyIndex + 1) % 30;
        this.historyCount = Math.min(30, this.historyCount + 1);
    }

    private boolean isGraphEnabled() {
        return this.graph != null && this.graph.isOn();
    }

    @Override
    protected PieceSize measure(HudContext hudContext) {
        String text = this.value(hudContext);
        String unit = this.unit(hudContext);
        float f = 7.0F + (this.showIcon.isOn() ? 12 : 0) + hudContext.textWidth(hudContext.semibold, text, 7.4F);
        if (!unit.isEmpty()) {
            f += 3.0F + hudContext.textWidth(hudContext.regular, unit, 6.2F);
        }

        if (this.isGraphEnabled()) {
            f += 36.0F;
        }

        return new PieceSize(f + 7.0F, PANEL_HEIGHT);
    }

    @Override
    protected void render(HudContext hudContext, float f, float f2) {
        int tint = this.tint(hudContext);
        boolean flag = this.showIcon.isOn() && this.pieceLayout.iconRight();
        float f3 = hudContext.animate("info:iconX", flag ? f - 19.0F : 7.0F, 0.34, 0.9);
        float f4 = this.showIcon.isOn() && !flag ? 19.0F : 7.0F;
        if (this.showIcon.isOn()) {
            hudContext.icon(this.valueIcon(), f3 + 6.0F, f2 / 2.0F, 8.5F, tint);
            this.pieceLayout.piece(hudContext, "icon", f3, f2 / 2.0F - 6.0F, 12.0F, 12.0F);
        }

        String text = this.value(hudContext);
        String unit = this.unit(hudContext);
        float start = f4;
        float f5 = hudContext.semibold.centeredBaseline(f2 / 2.0F, 6.993F);
        f4 += hudContext.textAtBaseline(hudContext.semibold, text, f4, f5, 7.4F, hudContext.getName);
        if (!unit.isEmpty()) {
            f4 += 3.0F;
            f4 += hudContext.textAtBaseline(hudContext.regular, unit, f4, f5, 6.2F, hudContext.secondary);
        }

        this.pieceLayout.piece(hudContext, "col0", start, 2.0F, Math.max(1.0F, f4 - start), f2 - 4.0F);
        if (this.isGraphEnabled()) {
            this.drawGraph(hudContext, f4 + 6.0F, 4.0F, GRAPH_WIDTH, f2 - 8.0F, tint);
        }
    }

    private void drawGraph(HudContext hudContext, float f, float f2, float f3, float f4, int i) {
        int i2 = hudContext.preview && this.historyCount == 0 ? 30 : this.historyCount;
        if (i2 >= 2) {
            float maxValue = Float.MAX_VALUE;
            float f5 = -Float.MAX_VALUE;

            for (int j = 0; j < i2; j++) {
                float f6 = this.sampleAt(hudContext, j, i2);
                maxValue = Math.min(maxValue, f6);
                f5 = Math.max(f5, f6);
            }

            boolean flag = f5 - maxValue <= Math.max(0.001F, Math.abs(f5) * 0.04F);
            float f7 = f3 / 29.0F;
            float f8 = 0.0F;

            for (int k = 0; k < i2; k++) {
                float f9 = this.sampleAt(hudContext, k, i2);
                float f10 = flag ? (f5 > 0.0F ? 0.5F : 0.0F) : (f9 - maxValue) / (f5 - maxValue);
                float f11 = f2 + f4 - (0.1F + 0.8F * f10) * f4;
                float f12 = f + f3 - (i2 - 1 - k) * f7;
                float f13 = 0.3F + 0.7F * (k + 1) / i2;
                hudContext.quad(f12 - f7 / 2.0F, f11, f12 + f7 / 2.0F, f2 + f4, ArgbUtil.fade(i, 0.16F * f13));
                if (k > 0) {
                    hudContext.quad(
                        f12 - f7, Math.min(f8, f11) - 0.45F, f12, Math.max(f8, f11) + 0.45F, ArgbUtil.fade(i, f13)
                    );
                }

                f8 = f11;
            }
        }
    }

    private float sampleAt(HudContext hudContext, int i, int i2) {
        if (hudContext.preview && this.historyCount == 0) {
            return 0.55F + 0.3F * (float)Math.sin(i * 0.5F) + 0.15F * (float)Math.sin(i * 1.7F);
        } else {
            int i3 = Math.floorMod(this.historyIndex - i2 + i, 30);
            return this.valueHistory[i3];
        }
    }
}
