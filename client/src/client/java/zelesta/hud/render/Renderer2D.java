package zelesta.hud.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import zelesta.hud.render.gpu.TexturedQuadState;
import zelesta.hud.render.style.Corners;
import zelesta.hud.render.style.Shadow;

@Environment(EnvType.CLIENT)
public final class Renderer2D {
    private Renderer2D() {
    }

    public static void rect(DrawContext context, float f, float f2, float f3, float f4, float f5, int i) {
        ShapeBatch.fill(context, f, f2, f3, f4, Corners.themed(f5), i, i, i, i, 1.0F);
    }

    public static void gradientH(DrawContext context, float f, float f2, float f3, float f4, float f5, int i, int i2) {
        ShapeBatch.fill(context, f, f2, f3, f4, Corners.themed(f5), i, i2, i2, i, 1.0F);
    }

    public static void gradientV(DrawContext context, float f, float f2, float f3, float f4, float f5, int i, int i2) {
        ShapeBatch.fill(context, f, f2, f3, f4, Corners.themed(f5), i, i, i2, i2, 1.0F);
    }

    public static void getAffectedOutline(
        DrawContext context, float f, float f2, float f3, float f4, float f5, float f6, int i
    ) {
        ShapeBatch.border(context, f, f2, f3, f4, Corners.themed(f5), f6, i, 1.0F);
    }

    public static void shadow(DrawContext context, float f, float f2, float f3, float f4, float f5, float f6, int getColor) {
        ShapeBatch.shadow(context, f, f2, f3, f4, Corners.themed(f5), new Shadow(getColor, f6 * 0.5F, 0.0F, 0.0F, 0.0F), 1.0F);
    }

    public static void quad(DrawContext context, float f, float f2, float f3, float f4, int getColor) {
        if (!(f3 <= f) && !(f4 <= f2) && getColor >>> 24 != 0) {
            TexturedQuadState.add(context, f, f2, f3, f4, getColor);
        }
    }

    public static void circle(DrawContext context, float f, float f2, float f3, int i) {
        ShapeBatch.fill(context, f - f3, f2 - f3, f3 * 2.0F, f3 * 2.0F, Corners.round(f3), i, i, i, i, 1.0F);
    }
}
