package zelesta.hud.render.font;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import zelesta.hud.render.Shaders;
import zelesta.hud.render.gpu.BlendMode;
import zelesta.hud.render.gpu.GuiDraws;
import zelesta.hud.render.gpu.MineeShader;
import zelesta.hud.render.gpu.TextureImage;
import zelesta.hud.util.ArgbUtil;

@Environment(EnvType.CLIENT)
public final class SdfFont {
    static final int TEXT_GLYPH_SIZE = 48;
    static final int ICON_GLYPH_SIZE = 64;
    private static final int ATLAS_WIDTH = 1024;
    private static final int GLYPH_PADDING = 1;
    private final PreparedFont preparedFont;
    private final Long2FloatOpenHashMap long2FloatOpenHashMap = new Long2FloatOpenHashMap();
    private final TextureImage textureImage;
    private final GlyphRun glyphRun = new GlyphRun();

    SdfFont(PreparedFont preparedFont) {
        this.preparedFont = preparedFont;
        this.long2FloatOpenHashMap.defaultReturnValue(Float.NaN);
        NativeImage nativeImage = new NativeImage(1024, preparedFont.atlasHeight, false);

        for (int i = 0; i < preparedFont.atlasHeight; i++) {
            for (int j = 0; j < 1024; j++) {
                int i2 = preparedFont.atlas[i * 1024 + j] & 255;
                nativeImage.setColorArgb(j, i, 0xFF000000 | i2 << 16 | i2 << 8 | i2);
            }
        }

        this.textureImage = new TextureImage("font " + preparedFont.name, nativeImage).filter(true, false);
        MinecraftClient.getInstance().getTextureManager().registerTexture(Identifier.of("zelesta", "font/" + preparedFont.name), this.textureImage);
    }

    static int[] defaultCharset() {
        IntArrayList intArrayList = new IntArrayList();

        for (int i = 32; i < 127; i++) {
            intArrayList.add(i);
        }

        for (int j = 160; j <= 255; j++) {
            intArrayList.add(j);
        }

        for (int k = 256; k <= 383; k++) {
            intArrayList.add(k);
        }

        for (int l = 1024; l <= 1119; l++) {
            intArrayList.add(l);
        }

        intArrayList.addElements(
            intArrayList.size(),
            new int[]{8211, 8212, 8216, 8217, 8220, 8221, 8226, 8230, 8249, 8250, 8470, 8592, 8593, 8594, 8595, 8722, 8734, 10003, 10005}
        );
        return intArrayList.toIntArray();
    }

    public float renderPreparedDraws(DrawContext context, String text, float f, float f2, float f3, int i) {
        return this.renderPreparedDraws(context, text, f, f2, f3, 0.0F, i);
    }

    public float renderPreparedDraws(DrawContext context, String text, float f, float f2, float f3, float f4, int i) {
        return this.drawRun(context, text, f, snapToPixel(f2 + this.getAscent(f3)), f3, f4, i, i, null);
    }

    public float drawAtBaseline(DrawContext context, String text, float f, float f2, float f3, int i) {
        return this.drawRun(context, text, f, f2, f3, 0.0F, i, i, null);
    }

    public float drawGradientAtBaseline(DrawContext context, String text, float f, float f2, float f3, int i, int i2) {
        return this.drawRun(context, text, f, f2, f3, 0.0F, i, i2, null);
    }

    public float drawGradient(DrawContext context, String text, float f, float f2, float f3, int i, int i2) {
        return this.drawRun(context, text, f, snapToPixel(f2 + this.getAscent(f3)), f3, 0.0F, i, i2, null);
    }

    public float drawAnimated(
        DrawContext context, String text, float f, float f2, float f3, float f4, int i, ApplyFunction applyFunction
    ) {
        return this.drawRun(context, text, f, f2 + this.getAscent(f3), f3, f4, i, i, applyFunction);
    }

    private float drawRun(
        DrawContext context, String text, float f, float f2, float f3, float f4, int getColor, int i2, ApplyFunction applyFunction
    ) {
        MineeShader shader = Shaders.text();
        if (text.isEmpty()) {
            return this.getWidth(text, f3, f4);
        } else {
            float f5 = f3 / this.preparedFont.glyphSize;
            float f6 = getColor == i2 ? 1.0F : Math.max(1.0F, this.getWidth(text, f3, f4));
            int i3 = applyFunction == null ? 0 : text.codePointCount(0, text.length());
            float f7 = f;
            int i4 = -1;
            int i5 = 0;
            Matrix4f matrix = GuiDraws.pose(context);
            BufferBuilder bufferBuilder = GuiDraws.beginPhase(shader);

            for (int j = 0; j < text.length(); i5++) {
                int i6 = text.codePointAt(j);
                j += Character.charCount(i6);
                Glyph data = this.glyphFor(i6);
                if (data != null) {
                    if (i4 != -1) {
                        f7 += this.kerning(i4, i6) * f5 + f4;
                    }

                    if (data.width > 0.0F) {
                        float x = f7 + data.x * f5;
                        float y = f2 + data.y * f5;
                        float x2 = x + data.width * f5;
                        float y2 = y + data.height * f5;
                        if (applyFunction == null) {
                            int argb = getColor == i2 ? getColor : ArgbUtil.lerp(getColor, i2, Math.clamp((x - f) / f6, 0.0F, 1.0F));
                            int argb2 = getColor == i2 ? getColor : ArgbUtil.lerp(getColor, i2, Math.clamp((x2 - f) / f6, 0.0F, 1.0F));
                            bufferBuilder.vertex(matrix, x, y, 0.0F).texture(data.u1, data.v1).color(argb);
                            bufferBuilder.vertex(matrix, x, y2, 0.0F).texture(data.u1, data.v2).color(argb);
                            bufferBuilder.vertex(matrix, x2, y2, 0.0F).texture(data.u2, data.v2).color(argb2);
                            bufferBuilder.vertex(matrix, x2, y, 0.0F).texture(data.u2, data.v1).color(argb2);
                        } else {
                            this.glyphRun.clearCurrent(getColor);
                            applyFunction.apply(i5, i3, this.glyphRun);
                            if (ArgbUtil.getAlpha(this.glyphRun.getColor) > 0 && this.glyphRun.scaleFactor > 0.001F) {
                                this.emitAnimatedQuad(bufferBuilder, matrix, data, x, y, x2, y2);
                            }
                        }
                    }

                    f7 += data.advance * f5;
                    i4 = i6;
                }
            }

            this.submit(context, shader, bufferBuilder);
            return f7 - f;
        }
    }

    private void emitAnimatedQuad(BufferBuilder bufferBuilder, Matrix4f matrix4f, Glyph data, float f, float f2, float f3, float f4) {
        float f5 = (f + f3) / 2.0F + this.glyphRun.x;
        float f6 = (f2 + f4) / 2.0F + this.glyphRun.y;
        float f7 = (f3 - f) / 2.0F * this.glyphRun.scaleFactor;
        float f8 = (f4 - f2) / 2.0F * this.glyphRun.scaleFactor;
        float f9 = (float)Math.cos(this.glyphRun.angle);
        float f10 = (float)Math.sin(this.glyphRun.angle);
        int getColor = this.glyphRun.getColor;
        rotatedVertex(bufferBuilder, matrix4f, f5, f6, -f7, -f8, f9, f10).texture(data.u1, data.v1).color(getColor);
        rotatedVertex(bufferBuilder, matrix4f, f5, f6, -f7, f8, f9, f10).texture(data.u1, data.v2).color(getColor);
        rotatedVertex(bufferBuilder, matrix4f, f5, f6, f7, f8, f9, f10).texture(data.u2, data.v2).color(getColor);
        rotatedVertex(bufferBuilder, matrix4f, f5, f6, f7, -f8, f9, f10).texture(data.u2, data.v1).color(getColor);
    }

    private static VertexConsumer rotatedVertex(
        BufferBuilder bufferBuilder, Matrix4f matrix, float f, float f2, float f3, float f4, float f5, float f6
    ) {
        return bufferBuilder.vertex(matrix, f + f3 * f5 - f4 * f6, f2 + f3 * f6 + f4 * f5, 0.0F);
    }

    public void drawIcon(DrawContext context, int i, float f, float f2, float f3, int argb) {
        this.drawIcon(context, i, f, f2, f3, argb, argb);
    }

    public void drawIcon(DrawContext context, int i, float f, float f2, float f3, int argb, int argb2) {
        MineeShader shader = Shaders.text();
        Glyph data = this.preparedFont.glyphs.get(i);
        if (data != null && !(data.width <= 0.0F)) {
            float f4 = f3 / this.preparedFont.glyphSize;
            float x = f - data.visualCenterX * f4;
            float y = f2 - data.visualCenterY * f4;
            float x2 = x + data.width * f4;
            float y2 = y + data.height * f4;
            Matrix4f matrix = GuiDraws.pose(context);
            BufferBuilder bufferBuilder = GuiDraws.beginPhase(shader);
            int argb3 = argb == argb2 ? argb : ArgbUtil.lerp(argb, argb2, 0.5F);
            bufferBuilder.vertex(matrix, x, y, 0.0F).texture(data.u1, data.v1).color(argb);
            bufferBuilder.vertex(matrix, x, y2, 0.0F).texture(data.u1, data.v2).color(argb3);
            bufferBuilder.vertex(matrix, x2, y2, 0.0F).texture(data.u2, data.v2).color(argb2);
            bufferBuilder.vertex(matrix, x2, y, 0.0F).texture(data.u2, data.v1).color(argb3);
            this.submit(context, shader, bufferBuilder);
        }
    }

    private void submit(DrawContext context, MineeShader shader, BufferBuilder bufferBuilder) {
        shader.safeGetUniform("DistPerTexel").setter(128.0F / this.preparedFont.margin / 255.0F);
        if (this.textureImage.getGlTextureView() == null) {
            this.textureImage.upload();
        }

        shader.setSampler("Sampler0", this.textureImage);
        GuiDraws.add(context, shader, BlendMode.NORMAL, bufferBuilder);
    }

    public float getWidth(String text, float f) {
        return this.getWidth(text, f, 0.0F);
    }

    public float getWidth(String text, float f, float f2) {
        float f3 = f / this.preparedFont.glyphSize;
        float f4 = 0.0F;
        int i = -1;
        int i2 = 0;

        while (i2 < text.length()) {
            int i3 = text.codePointAt(i2);
            i2 += Character.charCount(i3);
            Glyph data = this.glyphFor(i3);
            if (data != null) {
                if (i != -1) {
                    f4 += this.kerning(i, i3) * f3 + f2;
                }

                f4 += data.advance * f3;
                i = i3;
            }
        }

        return f4;
    }

    public float getTextHeight(float f) {
        return (this.preparedFont.getAscent - this.preparedFont.descent + this.preparedFont.lineGap) * f / this.preparedFont.glyphSize;
    }

    public float centeredBaseline(float f, float f2) {
        Glyph data = this.preparedFont.glyphs.get(72);
        float f3 = data != null && data.inkWidth > 0.0F ? data.y + data.visualCenterY : -this.preparedFont.getAscent * 0.35F;
        return f - f3 * (f2 / this.preparedFont.glyphSize);
    }

    public float visibleCenterX(String text, float f) {
        float f2 = 0.0F;
        float positiveInfinity = Float.POSITIVE_INFINITY;
        float negativeInfinity = Float.NEGATIVE_INFINITY;
        int i = -1;
        int i2 = 0;

        while (i2 < text.length()) {
            int i3 = text.codePointAt(i2);
            i2 += Character.charCount(i3);
            Glyph data = this.glyphFor(i3);
            if (data != null) {
                if (i != -1) {
                    f2 += this.kerning(i, i3);
                }

                if (data.inkWidth > 0.0F) {
                    float f3 = f2 + data.x + data.visualCenterX;
                    positiveInfinity = Math.min(positiveInfinity, f3 - data.inkWidth / 2.0F);
                    negativeInfinity = Math.max(negativeInfinity, f3 + data.inkWidth / 2.0F);
                }

                f2 += data.advance;
                i = i3;
            }
        }

        return positiveInfinity <= negativeInfinity ? (positiveInfinity + negativeInfinity) / 2.0F * (f / this.preparedFont.glyphSize) : 0.0F;
    }

    public float capHeight(float f) {
        Glyph data = this.preparedFont.glyphs.get(72);
        return data == null
            ? this.preparedFont.getAscent * 0.7F * f / this.preparedFont.glyphSize
            : (-data.y - this.preparedFont.margin) * f / this.preparedFont.glyphSize;
    }

    public float getAscent(float f) {
        return this.preparedFont.getAscent * f / this.preparedFont.glyphSize;
    }

    public boolean canDisplay(String text) {
        int i = 0;

        while (i < text.length()) {
            int i2 = text.codePointAt(i);
            i += Character.charCount(i2);
            if (!this.preparedFont.glyphs.containsKey(i2)) {
                return false;
            }
        }

        return true;
    }

    boolean has(int i) {
        return this.preparedFont.glyphs.containsKey(i);
    }

    private Glyph glyphFor(int i) {
        Glyph data = this.preparedFont.glyphs.get(i);
        return data != null ? data : this.preparedFont.glyphs.get(63);
    }

    private float kerning(int i, int i2) {
        long l = (long)i << 32 | i2 & 4294967295L;
        float f = this.long2FloatOpenHashMap.get(l);
        if (Float.isNaN(f)) {
            f = STBTruetype.stbtt_GetCodepointKernAdvance(this.preparedFont.info, i, i2) * this.preparedFont.scaleFactor;
            this.long2FloatOpenHashMap.put(l, f);
        }

        return f;
    }

    private static float snapToPixel(float f) {
        double scaleFactor = MinecraftClient.getInstance().getWindow().getScaleFactor();
        return (float)(Math.round(f * scaleFactor) / scaleFactor);
    }

    @FunctionalInterface
    @Environment(EnvType.CLIENT)
    public interface ApplyFunction {
        void apply(int i, int i2, GlyphRun helper);
    }

    @Environment(EnvType.CLIENT)
    private record Glyph(
        float u1,
        float v1,
        float u2,
        float v2,
        float x,
        float y,
        float width,
        float height,
        float advance,
        float visualCenterX,
        float visualCenterY,
        float inkWidth
    ) {
    }

    @Environment(EnvType.CLIENT)
    static final class PreparedFont {
        final String name;
        final int glyphSize;
        final int margin;
        final ByteBuffer getData;
        final STBTTFontinfo info = STBTTFontinfo.create();
        final float scaleFactor;
        final float getAscent;
        final float descent;
        final float lineGap;
        final Int2ObjectOpenHashMap<Glyph> glyphs = new Int2ObjectOpenHashMap<>();
        final byte[] atlas;
        final int atlasHeight;

        PreparedFont(String name, byte[] bytes, int[] ints, int glyphSize) {
            this.name = name;
            this.glyphSize = glyphSize;
            this.margin = glyphSize / 8;
            this.getData = BufferUtils.createByteBuffer(bytes.length).put(bytes).flip();
            if (!STBTruetype.stbtt_InitFont(this.info, this.getData)) {
                throw new IllegalStateException("Cannot read font " + name);
            } else {
                this.scaleFactor = STBTruetype.stbtt_ScaleForPixelHeight(this.info, glyphSize);
                int[] ints2 = new int[1];
                int[] ints3 = new int[1];
                int[] ints4 = new int[1];
                STBTruetype.stbtt_GetFontVMetrics(this.info, ints2, ints3, ints4);
                this.getAscent = ints2[0] * this.scaleFactor;
                this.descent = ints3[0] * this.scaleFactor;
                this.lineGap = ints4[0] * this.scaleFactor;

                @Environment(EnvType.CLIENT)
                record RawGlyph(
                    int codepoint,
                    byte[] pixels,
                    int width,
                    int height,
                    int x,
                    int y,
                    float advance,
                    float visualCenterX,
                    float visualCenterY,
                    float inkWidth
                ) {
                }

                List<RawGlyph> value2 = new ArrayList<>();
                int[] ints5 = new int[1];
                int[] ints6 = new int[1];
                int[] ints7 = new int[1];
                int[] ints8 = new int[1];
                int[] ints9 = new int[1];
                int[] ints10 = new int[1];

                for (int codepoint2 : ints) {
                    if (codepoint2 == 32 || STBTruetype.stbtt_FindGlyphIndex(this.info, codepoint2) != 0) {
                        STBTruetype.stbtt_GetCodepointHMetrics(this.info, codepoint2, ints9, ints10);
                        ByteBuffer byteBuffer = STBTruetype.stbtt_GetCodepointSDF(
                            this.info, this.scaleFactor, codepoint2, this.margin, (byte)-128, 128.0F / this.margin, ints5, ints6, ints7, ints8
                        );
                        if (byteBuffer == null) {
                            value2.add(new RawGlyph(codepoint2, new byte[0], 0, 0, 0, 0, ints9[0] * this.scaleFactor, 0.0F, 0.0F, 0.0F));
                        } else {
                            byte[] pixels2 = new byte[ints5[0] * ints6[0]];
                            byteBuffer.get(0, pixels2);
                            STBTruetype.stbtt_FreeSDF(byteBuffer);
                            int width2 = ints5[0];
                            int height2 = ints6[0];
                            int i = width2;
                            int i2 = -1;
                            int i3 = height2;
                            int i4 = -1;

                            for (int j = 0; j < height2; j++) {
                                int i5 = j * width2;

                                for (int k = 0; k < width2; k++) {
                                    int i6 = pixels2[i5 + k] & 255;
                                    if (i6 >= 128) {
                                        if (k < i) {
                                            i = k;
                                        }

                                        if (k > i2) {
                                            i2 = k;
                                        }

                                        if (j < i3) {
                                            i3 = j;
                                        }

                                        if (j > i4) {
                                            i4 = j;
                                        }
                                    }
                                }
                            }

                            float visualCenterX2 = i <= i2 ? (i + i2 + 1) / 2.0F : width2 / 2.0F;
                            float visualCenterY2 = i3 <= i4 ? (i3 + i4 + 1) / 2.0F : height2 / 2.0F;
                            value2.add(
                                new RawGlyph(
                                    codepoint2,
                                    pixels2,
                                    width2,
                                    height2,
                                    ints7[0],
                                    ints8[0],
                                    ints9[0] * this.scaleFactor,
                                    visualCenterX2,
                                    visualCenterY2,
                                    Math.max(0, i2 - i + 1)
                                )
                            );
                        }
                    }
                }

                int[][] ints11 = new int[value2.size()][];
                int i7 = 1;
                int i8 = 1;
                int i9 = 0;

                for (int l = 0; l < value2.size(); l++) {
                    RawGlyph value3 = value2.get(l);
                    if (i7 + value3.width + 1 > 1024) {
                        i7 = 1;
                        i8 += i9 + 1;
                        i9 = 0;
                    }

                    ints11[l] = new int[]{i7, i8};
                    i7 += value3.width + 1;
                    i9 = Math.max(i9, value3.height);
                }

                int atlasHeight = 1;

                while (atlasHeight < i8 + i9 + 1) {
                    atlasHeight <<= 1;
                }

                this.atlasHeight = atlasHeight;
                this.atlas = new byte[1024 * this.atlasHeight];

                for (int m = 0; m < value2.size(); m++) {
                    RawGlyph value4 = value2.get(m);
                    int i10 = ints11[m][0];
                    int i11 = ints11[m][1];

                    for (int n = 0; n < value4.height; n++) {
                        System.arraycopy(value4.pixels, n * value4.width, this.atlas, (i11 + n) * 1024 + i10, value4.width);
                    }

                    this.glyphs
                        .put(
                            value4.codepoint,
                            new Glyph(
                                i10 / 1024.0F,
                                (float)i11 / this.atlasHeight,
                                (i10 + value4.width) / 1024.0F,
                                (float)(i11 + value4.height) / this.atlasHeight,
                                (float)value4.x,
                                (float)value4.y,
                                (float)value4.width,
                                (float)value4.height,
                                value4.advance,
                                value4.visualCenterX,
                                value4.visualCenterY,
                                value4.inkWidth
                            )
                        );
                }
            }
        }
    }

    @Environment(EnvType.CLIENT)
    public static final class GlyphRun {
        public float x;
        public float y;
        public float scaleFactor;
        public float angle;
        public int getColor;

        void clearCurrent(int getColor) {
            this.x = this.y = this.angle = 0.0F;
            this.scaleFactor = 1.0F;
            this.getColor = getColor;
        }
    }
}
