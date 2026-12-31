package zelesta.hud.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import org.joml.Matrix4f;
import zelesta.hud.render.gpu.BlendMode;
import zelesta.hud.render.gpu.GuiDraws;
import zelesta.hud.render.gpu.MineeShader;
import zelesta.hud.render.style.Corners;
import zelesta.hud.render.style.Paint;
import zelesta.hud.render.style.Shadow;
import zelesta.hud.util.ArgbUtil;

@Environment(EnvType.CLIENT)
public final class ShapeBatch {
    private static final int MODE_FILL = 0;
    private static final int MODE_BORDER = 1;
    private static final int MODE_SHADOW = 2;
    private static final int MODE_INNER_SHADOW = 3;
    private static final int MODE_OUTSIDE = 4;
    private static final int PAINT_VERTEX_COLOR = 4;
    private static final float[] RADII = new float[4];
    private static final float[] CORNER_SHAPES = new float[4];

    private ShapeBatch() {
    }

    public static void fill(DrawContext context, float f, float f2, float f3, float f4, Corners corners, Paint paint, float f5) {
        drawShape(context, f, f2, f3, f4, corners, 0, 0.0F, Shadow.NONE, paint, 0, 0, 0, 0, f5, false);
    }

    public static void fill(
        DrawContext context, float f, float f2, float f3, float f4, Corners corners, int i, int i2, int i3, int i4, float f5
    ) {
        drawShape(context, f, f2, f3, f4, corners, 0, 0.0F, Shadow.NONE, null, i, i2, i3, i4, f5, false);
    }

    public static void border(
        DrawContext context, float f, float f2, float f3, float f4, Corners corners, float f5, Paint paint, float f6
    ) {
        drawShape(context, f, f2, f3, f4, corners, 1, f5, Shadow.NONE, paint, 0, 0, 0, 0, f6, false);
    }

    public static void border(
        DrawContext context, float f, float f2, float f3, float f4, Corners corners, float f5, int i, float f6
    ) {
        drawShape(context, f, f2, f3, f4, corners, 1, f5, Shadow.NONE, null, i, i, i, i, f6, false);
    }

    public static void shadow(DrawContext context, float f, float f2, float f3, float f4, Corners corners, Shadow shadow, float f5) {
        int color = shadow.getColor();
        drawShape(context, f, f2, f3, f4, corners, 2, 0.0F, shadow, null, color, color, color, color, f5, false);
    }

    public static void glow(DrawContext context, float f, float f2, float f3, float f4, Corners corners, Shadow shadow, float f5) {
        int color = shadow.getColor();
        drawShape(context, f, f2, f3, f4, corners, 2, 0.0F, shadow, null, color, color, color, color, f5, true);
    }

    public static void fillOutside(
        DrawContext context,
        float x,
        float y,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        Corners corners,
        int i,
        float f7
    ) {
        MineeShader surface = Shaders.surface();
        if (!(f5 <= 0.0F) && !(f6 <= 0.0F) && !(f7 <= 0.001F)) {
            corners.writeRadii(RADII, 0);
            corners.writeShapes(CORNER_SHAPES, 0);
            surface.safeGetUniform("Size").setter(f5, f6);
            surface.safeGetUniform("Radius").setter(RADII[0], RADII[1], RADII[2], RADII[3]);
            surface.safeGetUniform("Corner").setter(CORNER_SHAPES[0], CORNER_SHAPES[1], CORNER_SHAPES[2], CORNER_SHAPES[3]);
            surface.safeGetUniform("Mode").setter(4);
            surface.safeGetUniform("PaintType").setter(4);
            int argb = ArgbUtil.fade(i, f7);
            Matrix4f matrix = GuiDraws.pose(context);
            float x2 = x + f;
            float y2 = y + f2;
            BufferBuilder bufferBuilder = GuiDraws.beginPhase(surface);
            bufferBuilder.vertex(matrix, x, y, 0.0F).texture(x - f3, y - f4).color(argb);
            bufferBuilder.vertex(matrix, x, y2, 0.0F).texture(x - f3, y2 - f4).color(argb);
            bufferBuilder.vertex(matrix, x2, y2, 0.0F).texture(x2 - f3, y2 - f4).color(argb);
            bufferBuilder.vertex(matrix, x2, y, 0.0F).texture(x2 - f3, y - f4).color(argb);
            GuiDraws.add(context, surface, BlendMode.NORMAL, bufferBuilder);
        }
    }

    public static void innerShadow(DrawContext context, float f, float f2, float f3, float f4, Corners corners, Shadow shadow, float f5) {
        int color = shadow.getColor();
        drawShape(context, f, f2, f3, f4, corners, 3, 0.0F, shadow, null, color, color, color, color, f5, false);
    }

    private static void drawShape(
        DrawContext context,
        float f,
        float f2,
        float f3,
        float f4,
        Corners corners,
        int i,
        float f5,
        Shadow shadow,
        Paint paint,
        int i2,
        int i3,
        int i4,
        int i5,
        float f6,
        boolean flag
    ) {
        MineeShader surface = Shaders.surface();
        if (!(f3 <= 0.0F) && !(f4 <= 0.0F) && !(f6 <= 0.001F)) {
            float f7 = 1.0F;
            if (i == 2) {
                f7 += shadow.blur() * 3.0F + Math.max(0.0F, shadow.getSpread()) + Math.max(Math.abs(shadow.x()), Math.abs(shadow.y()));
            }

            corners.writeRadii(RADII, 0);
            corners.writeShapes(CORNER_SHAPES, 0);
            surface.safeGetUniform("Size").setter(f3, f4);
            surface.safeGetUniform("Radius").setter(RADII[0], RADII[1], RADII[2], RADII[3]);
            surface.safeGetUniform("Corner").setter(CORNER_SHAPES[0], CORNER_SHAPES[1], CORNER_SHAPES[2], CORNER_SHAPES[3]);
            surface.safeGetUniform("Mode").setter(i);
            surface.safeGetUniform("Thickness").setter(f5);
            surface.safeGetUniform("Blur").setter(shadow.blur());
            surface.safeGetUniform("Spread").setter(shadow.getSpread());
            surface.safeGetUniform("Offset").setter(shadow.x(), shadow.y());
            int argb;
            int argb2;
            int argb3;
            int argb4;
            if (paint != null) {
                QuadUniforms.upload(surface, "Paint", paint);
                argb = argb2 = argb3 = argb4 = ArgbUtil.fade(-1, f6);
            } else {
                surface.safeGetUniform("PaintType").setter(4);
                argb = ArgbUtil.fade(i2, f6);
                argb2 = ArgbUtil.fade(i3, f6);
                argb3 = ArgbUtil.fade(i4, f6);
                argb4 = ArgbUtil.fade(i5, f6);
            }

            float x = f - f7;
            float y = f2 - f7;
            float x2 = f + f3 + f7;
            float y2 = f2 + f4 + f7;
            Matrix4f matrix = GuiDraws.pose(context);
            BufferBuilder bufferBuilder = GuiDraws.beginPhase(surface);
            bufferBuilder.vertex(matrix, x, y, 0.0F).texture(-f7, -f7).color(argb);
            bufferBuilder.vertex(matrix, x, y2, 0.0F).texture(-f7, f4 + f7).color(argb4);
            bufferBuilder.vertex(matrix, x2, y2, 0.0F).texture(f3 + f7, f4 + f7).color(argb3);
            bufferBuilder.vertex(matrix, x2, y, 0.0F).texture(f3 + f7, -f7).color(argb2);
            GuiDraws.add(context, surface, flag ? BlendMode.ADDITIVE : BlendMode.NORMAL, bufferBuilder);
        }
    }
}
