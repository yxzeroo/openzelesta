package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.textures.FilterMode;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;
import zelesta.engine.Client;
import zelesta.topka.other.screen.clickgui.GuiGlass;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public final class Draw2D {
    private static final float GLASS_EDGE_WIDTH = 125.0F;
    private static final float GLASS_REFRACTION = 75.0F;

    private Draw2D() {
    }

    private static Render2D render2D() {
        return Client.get().render2D();
    }

    public static void flush() {
        render2D().flushAll();
    }

    public static void blur(float f, float f2, float f3, float f4, float f5, int i) {
        blur(f, f2, f3, f4, f5, 0.0F, 0.0F, 0.0F, 0.0F, i);
    }

    public static void blur(float f, float f2, float f3, float f4, float f5, float f6, int i) {
        blur(f, f2, f3, f4, f5, f6, f6, f6, f6, i);
    }

    public static void blur(
        float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8, float f9, int i
    ) {
        float f10 = ViewportScale.get();
        float[] floats = ViewportScale.of(f6, f7, f8, f9);
        BlurPipeline blurPipeline = render2D().getBlurPipeline();
        if (ThemeProvider.getDistortion()) {
            blurPipeline.drawGlassBlur(
                f * f10, f2 * f10, f3 * f10, f4 * f10, f5, floats, i, GLASS_EDGE_WIDTH * f10, 75.0F * f10, 0.0F, 0.0F
            );
        } else {
            blurPipeline.drawBlur(f * f10, f2 * f10, f3 * f10, f4 * f10, f5, floats, i);
        }
    }

    public static void glass(
        float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8, float f9, int i
    ) {
        float f10 = ViewportScale.get();
        float[] floats = ViewportScale.of(f6, f7, f8, f9);
        render2D()
            .getBlurPipeline()
            .drawGlassBlur(
                f * f10, f2 * f10, f3 * f10, f4 * f10, f5, floats, i, GLASS_EDGE_WIDTH * f10, 75.0F * f10, 0.0F, 0.0F
            );
    }

    public static void tintGlass(float f, float f2, float f3, float f4, float f5, int i, float alpha) {
        float tintAlpha = (i >> 24 & 0xFF) / 255.0F;
        float red = (i >> 16 & 0xFF) / 255.0F;
        float green = (i >> 8 & 0xFF) / 255.0F;
        float blue = (i & 0xFF) / 255.0F;
        float f11 = ViewportScale.get();
        TintGlassPipeline.requestGlass(
            f * f11,
            f2 * f11,
            f3 * f11,
            f4 * f11,
            f5 * f11,
            32.0F * f11,
            alpha,
            26.0F * f11,
            red,
            green,
            blue,
            tintAlpha
        );
        TintGlassPipeline.flush();
    }

    public static void liquidGlass(float f, float f2, float f3, float f4, float f5, int i, float alpha) {
        tintGlass(f, f2, f3, f4, f5, i, alpha);
    }

    public static void liquidGlass(
        float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8, int i, float alpha
    ) {
        float f10 = Math.min(f5, Math.min(f6, Math.min(f7, f8)));
        tintGlass(f, f2, f3, f4, f10, i, alpha);
    }

    public static void rect(float f, float f2, float f3, float f4, int i) {
        rect(f, f2, f3, f4, i, 0.0F);
    }

    public static void rect(float f, float f2, float f3, float f4, int i, float f5) {
        float f6 = ViewportScale.get();
        render2D().getRectPipeline().drawRect(f * f6, f2 * f6, f3 * f6, f4 * f6, i, f5 * f6);
    }

    public static void roundedWidget(float f, float f2, float f3, float f4, float f5, int i, int i2) {
        float f6 = ViewportScale.get();
        render2D().getRoundedWidgetPipeline().draw(f * f6, f2 * f6, f3 * f6, f4 * f6, f5 * f6, i, i2);
    }

    public static void rect(float f, float f2, float f3, float f4, int i, float f5, float f6, float f7, float f8) {
        int[] solid = ColorUtil.solid(i);
        float f9 = ViewportScale.get();
        float[] floats = ViewportScale.of(f5, f6, f7, f8);
        render2D().getRectPipeline().drawRect(f * f9, f2 * f9, f3 * f9, f4 * f9, solid, floats);
    }

    public static void gradientRect(float f, float f2, float f3, float f4, int[] ints, float f5) {
        gradientRect(f, f2, f3, f4, ints, f5, f5, f5, f5);
    }

    public static void gradientRect(
        float f, float f2, float f3, float f4, int[] ints, float f5, float f6, float f7, float f8
    ) {
        float f9 = ViewportScale.get();
        float[] floats = ViewportScale.of(f5, f6, f7, f8);
        render2D().getRectPipeline().drawRect(f * f9, f2 * f9, f3 * f9, f4 * f9, ints, floats);
    }

    public static void gradientLR(float f, float f2, float f3, float f4, int i, int i2) {
        gradientLR(f, f2, f3, f4, i, i2, 0.0F);
    }

    public static void gradientLR(float f, float f2, float f3, float f4, int i, int i2, float f5) {
        int[] ints = new int[]{i, i2, i2, i};
        gradientRect(f, f2, f3, f4, ints, f5);
    }

    public static void gradient(float f, float f2, float f3, float f4, int i, int i2, int i3, int i4) {
        int[] ints = new int[]{i, i2, i3, i4};
        gradientRect(f, f2, f3, f4, ints, 0.0F);
    }

    public static void circle(float f, float f2, float f3, int i) {
        float f4 = ViewportScale.get();
        render2D()
            .getRectPipeline()
            .drawRect((f - f3) * f4, (f2 - f3) * f4, f3 * 2.0F * f4, f3 * 2.0F * f4, i, f3 * f4);
    }

    public static void glow(float f, float f2, float f3, float f4, int i, float f5, float f6, float f7) {
        glow(f, f2, f3, f4, i, f5, f6, f7, 1.0F);
    }

    public static void glow(float f, float f2, float f3, float f4, int i, float f5, float f6, float f7, float f8) {
        float f9 = ViewportScale.get();
        render2D()
            .getRectPipeline()
            .drawGlow(f * f9, f2 * f9, f3 * f9, f4 * f9, i, f5 * f9, f6 * f9, f7, f8);
    }

    public static void glow(
        float f,
        float f2,
        float f3,
        float f4,
        int i,
        float f5,
        float f6,
        float f7,
        float f8,
        float f9,
        float f10,
        float f11
    ) {
        float f12 = ViewportScale.get();
        float[] floats = ViewportScale.of(f5, f6, f7, f8);
        render2D()
            .getRectPipeline()
            .drawGlow(f * f12, f2 * f12, f3 * f12, f4 * f12, i, floats, f9 * f12, f10, f11);
    }

    public static void outline(float f, float f2, float f3, float f4, float f5, int i) {
        if ((i & 0xFF000000) != 0 && !(f5 <= 0.0F)) {
            outline(f, f2, f3, f4, f5, i, 0.0F);
        }
    }

    public static void outline(float f, float f2, float f3, float f4, float f5, int i, float f6) {
        if ((i & 0xFF000000) != 0 && !(f5 <= 0.0F)) {
            float f7 = ViewportScale.get();
            render2D()
                .getOutlinePipeline()
                .drawOutline(f * f7, f2 * f7, f3 * f7, f4 * f7, f5 * f7, i, f6 * f7, 1.0F);
        }
    }

    public static void outline(float f, float f2, float f3, float f4, float f5, int[] ints, float f6) {
        if (!(f5 <= 0.0F)) {
            float f7 = ViewportScale.get();
            float f8 = f5 * f7;
            float f9 = f6 * f7;
            render2D()
                .getOutlinePipeline()
                .drawOutline(
                    f * f7,
                    f2 * f7,
                    f3 * f7,
                    f4 * f7,
                    ints,
                    new float[]{f8, f8, f8, f8, f8, f8, f8, f8},
                    new float[]{f9, f9, f9, f9},
                    1.0F
                );
        }
    }

    public static void outline(
        float f, float f2, float f3, float f4, float f5, int i, float f6, float f7, float f8, float f9
    ) {
        if ((i & 0xFF000000) != 0 && !(f5 <= 0.0F)) {
            float f10 = ViewportScale.get();
            int[] ints = ColorUtil.solid8(i);
            float f11 = f5 * f10;
            float[] floats = new float[]{f11, f11, f11, f11, f11, f11, f11, f11};
            float[] floats2 = ViewportScale.of(f6, f7, f8, f9);
            render2D()
                .getOutlinePipeline()
                .drawOutline(f * f10, f2 * f10, f3 * f10, f4 * f10, ints, floats, floats2, 1.0F);
        }
    }

    public static void glassOutline(float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8) {
        glassOutline(f, f2, f3, f4, f5, f6, f6, f6, f6, f7, f8);
    }

    public static void glassOutline(
        float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8, float f9, float f10, float f11
    ) {
        if (GuiGlass.hasGlassOutline()) {
            float f12 = Math.max(0.0F, f10);
            float f13 = Math.max(0.0F, f11);
            int[] ints = new int[]{
                whiteWithAlpha(f12 * 0.42F),
                whiteWithAlpha(f12 * (0.55F + f13 * 0.3F)),
                whiteWithAlpha(f12 * (0.28F + f13 * 0.1F)),
                whiteWithAlpha(f12 * 0.24F),
                whiteWithAlpha(f12 * (0.34F + f13 * 0.16F)),
                whiteWithAlpha(f12 * (0.48F + f13 * 0.24F)),
                whiteWithAlpha(f12 * 0.3F),
                whiteWithAlpha(f12 * (0.62F + f13 * 0.38F))
            };
            float f14 = ViewportScale.get();
            float f15 = f5 * f14;
            float[] floats = new float[]{
                f15,
                f15 + f13 * 0.18F * f14,
                f15 * 0.86F,
                f15 * 0.78F,
                f15 * 0.9F,
                f15 + f13 * 0.16F * f14,
                f15 * 0.84F,
                f15 + f13 * 0.24F * f14
            };
            float[] floats2 = ViewportScale.of(f6, f7, f8, f9);
            render2D()
                .getOutlinePipeline()
                .drawOutline(f * f14, f2 * f14, f3 * f14, f4 * f14, ints, floats, floats2, 1.35F);
        }
    }

    private static int whiteWithAlpha(float f) {
        return ColorUtil.getColor(255, Math.min(f, 1.0F));
    }

    public static void progress(float f, float f2, float f3, float f4, float f5, float f6, float f7, int i, int i2) {
        float f8 = ViewportScale.get();
        render2D()
            .getRoundedProgressPipeline()
            .draw(f * f8, f2 * f8, f3 * f8, f4 * f8, f5 * f8, f6 * f8, f7, i, i2);
    }

    public static void texture(Identifier identifier, float f, float f2, float f3, float f4, int i) {
        texture(identifier, f, f2, f3, f4, 0.0F, 0.0F, 1.0F, 1.0F, i, 1.0F, 0.0F);
    }

    public static void texture(Identifier identifier, float f, float f2, float f3, float f4, float f5, float f6, int i) {
        texture(identifier, f, f2, f3, f4, 0.0F, 0.0F, 1.0F, 1.0F, i, f5, f6);
    }

    public static void texture(
        Identifier identifier, float f, float f2, float f3, float f4, float f5, float f6, int i, boolean flag
    ) {
        texture(identifier, f, f2, f3, f4, 0.0F, 0.0F, 1.0F, 1.0F, i, f5, f6, FilterMode.LINEAR, flag);
    }

    public static void texture(
        Identifier identifier,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        int i,
        float f9,
        float f10
    ) {
        texture(identifier, f, f2, f3, f4, f5, f6, f7, f8, i, f9, f10, FilterMode.LINEAR, false);
    }

    public static void texture(
        Identifier identifier,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        int i,
        float f9,
        float f10,
        FilterMode filterMode
    ) {
        texture(identifier, f, f2, f3, f4, f5, f6, f7, f8, i, f9, f10, filterMode, false);
    }

    public static void texture(
        Identifier identifier,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        int i,
        float f9,
        float f10,
        FilterMode filterMode,
        boolean flag
    ) {
        int[] ints = new int[]{i, i, i, i};
        float f11 = ViewportScale.get();
        float[] floats = new float[]{f10 * f11, f10 * f11, f10 * f11, f10 * f11};
        render2D()
            .getTexturePipeline()
            .drawTexture(
                identifier,
                f * f11,
                f2 * f11,
                f3 * f11,
                f4 * f11,
                f5,
                f6,
                f7,
                f8,
                ints,
                floats,
                f9,
                0.0F,
                filterMode,
                flag
            );
    }

    public static void glass(float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8, float f9) {
        Render2D.glass(f, f2, f3, f4, f5, f6, f7, f8, f9);
    }

    public static void glass(
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float alpha,
        float f8,
        float red,
        float green,
        float blue,
        float tintAlpha
    ) {
        Render2D.glass(f, f2, f3, f4, f5, f6, alpha, f8, red, green, blue, tintAlpha);
    }
}
