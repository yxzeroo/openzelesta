package zelesta.hud.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class PanelFlow {
    public final float totalW;
    public final float totalH;
    public final float rowsH;
    public final float rowGap;
    public final float join;
    public final float headerGap;
    public final float headerY;
    public final float rowsY;
    public final float iconX;
    public final float titleX;
    public final float titleW;

    private PanelFlow(
        float totalW,
        float totalH,
        float rowsH,
        float rowGap,
        float join,
        float headerGap,
        float headerY,
        float rowsY,
        float iconX,
        float titleX,
        float titleW
    ) {
        this.totalW = totalW;
        this.totalH = totalH;
        this.rowsH = rowsH;
        this.rowGap = rowGap;
        this.join = join;
        this.headerGap = headerGap;
        this.headerY = headerY;
        this.rowsY = rowsY;
        this.iconX = iconX;
        this.titleX = titleX;
        this.titleW = titleW;
    }

    public static PanelFlow of(
        Metrics data,
        float f,
        float f2,
        float[] floats,
        float f3,
        float f4,
        boolean flag,
        boolean flag2,
        boolean flag3,
        boolean flag4,
        boolean flag5,
        boolean flag6,
        float f5
    ) {
        float join = flag ? (f5 > 0.0F ? f5 + data.spacing() : data.spacing()) : data.split();
        float rowGap = flag2 ? 0.0F : data.split();
        float headerGap = flag3 ? 0.0F : data.split();
        float f9 = flag2 ? 0.0F : data.split();
        float f10 = 0.0F;

        for (float f11 : floats) {
            f10 = Math.max(f10, f11);
        }

        float f12 = flag4 ? 0.0F : data.row() + headerGap + f3 + data.pad() * 2.0F;
        float totalW = Math.max(Math.max(f4, f12), f10);
        int length = floats.length;
        float rowsH = length > 0 ? length * data.row() + (length - 1) * rowGap : 0.0F;
        float totalH = flag4 ? rowsH : rowsH + (length > 0 ? f9 : 0.0F) + data.row();
        float headerY = flag5 ? f2 + rowsH + (length > 0 ? f9 : 0.0F) : f2;
        float rowsY = !flag4 && !flag5 ? f2 + data.row() + f9 : f2;
        float iconX = flag6 ? f + totalW - data.row() : f;
        float titleX = flag6 ? f : f + data.row() + headerGap;
        float titleW = totalW - data.row() - headerGap;
        return new PanelFlow(totalW, totalH, rowsH, rowGap, join, headerGap, headerY, rowsY, iconX, titleX, titleW);
    }

    public static float rowWidth(float[] floats, float f) {
        float f2 = floats.length > 1 ? (floats.length - 1) * f : 0.0F;

        for (float f3 : floats) {
            f2 += f3;
        }

        return f2;
    }

    @Environment(EnvType.CLIENT)
    public record Metrics(float row, float pad, float spacing, float split) {
    }
}
