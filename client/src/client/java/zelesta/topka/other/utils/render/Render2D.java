package zelesta.topka.other.utils.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.Sprite;
import zelesta.topka.other.utils.render.font.FontRenderer;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class Render2D {
    private final FontRenderer fontRenderer;
    private final RectPipeline rectPipeline;
    private final RoundedWidgetPipeline roundedWidgetPipeline;
    private final CircleProgressPipeline circleProgressPipeline;
    private final RoundedProgressPipeline roundedProgressPipeline;
    private final OutlinePipeline outlinePipeline;
    private final TexturePipeline texturePipeline;
    private final BlurPipeline blurPipeline;
    private final LiquidGlassPipeline liquidGlassPipeline;
    private boolean fontsLoaded = false;
    public static boolean inOverlayMode = false;

    public Render2D() {
        this.fontRenderer = new FontRenderer();
        this.rectPipeline = new RectPipeline();
        this.roundedWidgetPipeline = new RoundedWidgetPipeline();
        this.circleProgressPipeline = new CircleProgressPipeline();
        this.roundedProgressPipeline = new RoundedProgressPipeline();
        this.outlinePipeline = new OutlinePipeline();
        this.texturePipeline = new TexturePipeline();
        this.blurPipeline = new BlurPipeline();
        this.liquidGlassPipeline = new LiquidGlassPipeline();
    }

    private void loadFontsOnce() {
        if (!this.fontsLoaded) {
            this.fontsLoaded = true;
            this.fontRenderer.loadAllFonts(Fonts.getRegistry());
        }
    }

    public TexturePipeline getTexturePipeline() {
        return this.texturePipeline;
    }

    public BlurPipeline getBlurPipeline() {
        return this.blurPipeline;
    }

    public LiquidGlassPipeline getLiquidGlassPipeline() {
        return this.liquidGlassPipeline;
    }

    public FontRenderer getFontRenderer() {
        this.loadFontsOnce();
        return this.fontRenderer;
    }

    public void separateLayers() {
        if (!this.blurPipeline.hasPending() && !TintGlassPipeline.hasPending() && !MirageGlassPipeline.hasPending()) {
            DrawBatcher.barrier();
        } else {
            this.flushAll();
        }
    }

    public void flushAll() {
        DrawBatcher.flushPending();
        this.blurPipeline.flush();
        this.texturePipeline.flush();
        this.rectPipeline.flush();
        this.roundedWidgetPipeline.flush();
        this.circleProgressPipeline.flush();
        this.roundedProgressPipeline.flush();
        this.fontRenderer.flush();
        TintGlassPipeline.flush();
        MirageGlassPipeline.flush();
    }

    public void close() {
        this.rectPipeline.close();
        this.roundedWidgetPipeline.close();
        this.circleProgressPipeline.close();
        this.roundedProgressPipeline.close();
        this.fontRenderer.close();
        this.texturePipeline.close();
        this.blurPipeline.close();
        this.outlinePipeline.close();
        this.liquidGlassPipeline.close();
        SeparableBlur.close();
        MirageGlassPipeline.close();
        TintGlassPipeline.shutdown();
        SceneSnapshot.close();
    }

    public static void glass(float f, float f2, float f3, float f4, float f5, float f6, float alpha, float f8, float tintAlpha) {
        glass(f, f2, f3, f4, f5, f6, alpha, f8, 0.0F, 0.0F, 0.0F, tintAlpha);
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
        if (!(alpha <= 0.001F) && !(f3 <= 0.0F) && !(f4 <= 0.0F)) {
            float f13 = ViewportScale.get();
            int i = Math.round(f * f13);
            int i2 = Math.round(f2 * f13);
            int width = Math.max(1, Math.round(f3 * f13));
            int height = Math.max(1, Math.round(f4 * f13));
            float f14 = Math.min(f5 * f13, Math.min(width, height) / 2.0F);
            TintGlassPipeline.requestGlass(
                i, i2, width, height, f14, (f6 > 0.0F ? f6 : 40.0F) * f13, alpha, f8 * f13, red, green, blue, tintAlpha
            );
        }
    }

    public static void glass(
        DrawContext context, float f, float f2, float f3, float f4, float f5, float f6, float alpha, float f8, float tintAlpha
    ) {
        glass(f, f2, f3, f4, f5, f6, alpha, f8, 0.0F, 0.0F, 0.0F, tintAlpha);
    }

    public static void glass(
        DrawContext context,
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
        glass(f, f2, f3, f4, f5, f6, alpha, f8, red, green, blue, tintAlpha);
    }

    public OutlinePipeline getOutlinePipeline() {
        return this.outlinePipeline;
    }

    public RectPipeline getRectPipeline() {
        return this.rectPipeline;
    }

    RoundedWidgetPipeline getRoundedWidgetPipeline() {
        return this.roundedWidgetPipeline;
    }

    public CircleProgressPipeline getCircleProgressPipeline() {
        return this.circleProgressPipeline;
    }

    public RoundedProgressPipeline getRoundedProgressPipeline() {
        return this.roundedProgressPipeline;
    }

    public static void beginOverlay() {
        inOverlayMode = true;
        SceneSnapshot.markNewFrame();
        DrawBatcher.setEnabled(true);
    }

    public static void endOverlay() {
        MirageGlassPipeline.flush();
        TintGlassPipeline.flush();
        DrawBatcher.setEnabled(false);
        inOverlayMode = false;
    }

    public static void drawSprite(Sprite sprite, float f, float f2, float f3, float f4, int i, boolean flag2) {
        if (sprite != null && f3 != 0.0F && f4 != 0.0F) {
            float f5 = flag2 ? 1.0F : 0.0F;
            RenderUtil.Textures.texture(
                sprite.getAtlasId(), f, f2, f3, f4, sprite.getMinU(), sprite.getMinV(), sprite.getMaxU(), sprite.getMaxV(), i, f5, 0.0F
            );
        }
    }
}
