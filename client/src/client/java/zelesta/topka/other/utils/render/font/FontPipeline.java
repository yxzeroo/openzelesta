package zelesta.topka.other.utils.render.font;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.ShapeIndexBuffer;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryUtil;
import zelesta.topka.other.utils.colors.ColorFormatter;
import zelesta.topka.other.utils.render.DrawBatcher;

@Environment(EnvType.CLIENT)
public class FontPipeline implements DrawBatcher.Owner {
    private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/msdf");
    private static final Identifier SHADER_ID = Identifier.of("client", "core/msdf");
    private static final float GUI_SCALE = 2.0F;
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(PIPELINE_ID)
            .withVertexShader(SHADER_ID)
            .withFragmentShader(SHADER_ID)
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .withUniform("FontData", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final int[] COLOR_CODE_COLORS = new int[32];
    private static final String FORMAT_CODES;
    private static final int MAX_GLYPHS = 4096;
    private static final int MIN_VERTEX_BUFFER_BYTES = 131072;
    private static final int TEXT_CACHE_SIZE = 256;
    private static final Map<String, String> TEXT_CACHE;
    private static final int UNIFORM_BUFFER_COUNT = 128;
    private GpuBuffer[] uniformBuffers;
    private int nextUniformIndex = 0;
    private GpuBuffer vertexBuffer;
    private int vertexBufferBytes = MIN_VERTEX_BUFFER_BYTES;
    private ByteBuffer vertexData;
    private ByteBuffer uniformData;
    private boolean initialized = false;
    private int glyphCount = 0;
    private int vertexCount = 0;
    private int drawCount = 0;
    private int drawnSegments = 0;
    private int takenSegments = 0;
    private Font batchFont = null;
    private float outlineWidth = 0.0F;
    private int outlineColor = 0;
    private int gradientEnd = 0;
    private final ArrayList<DrawCall> arrayList = new ArrayList<>();
    private static final Map<Integer, Integer> CODE_POINT_REPLACEMENTS;
    private static final int STRIPPED_CODE_POINT;

    public void setGradientEnd(int gradientEnd) {
        this.gradientEnd = gradientEnd;
    }

    private static int toAbgr(int i) {
        return i & -16711936 | i >>> 16 & 0xFF | (i & 0xFF) << 16;
    }

    private static int averageColor(int i, int i2) {
        int i3 = 0;

        for (int b = 0; b < 32; b += 8) {
            i3 |= ((i >>> b & 0xFF) + (i2 >>> b & 0xFF)) / 2 << b;
        }

        return i3;
    }

    private void ensureVertexDataCapacity(int i) {
        if (this.vertexData.position() + i > this.vertexData.capacity()) {
            int i2 = Math.max(this.vertexData.capacity() * 2, this.vertexData.position() + i);
            ByteBuffer byteBuffer = MemoryUtil.memAlloc(i2);
            this.vertexData.flip();
            byteBuffer.put(this.vertexData);
            MemoryUtil.memFree(this.vertexData);
            this.vertexData = byteBuffer;
        }
    }

    private void ensureGpuBufferCapacity(int i) {
        if (this.vertexBuffer == null || this.vertexBufferBytes < i) {
            if (this.vertexBuffer != null) {
                this.vertexBuffer.close();
            }

            this.vertexBufferBytes = Math.max(MIN_VERTEX_BUFFER_BYTES, Integer.highestOneBit(i - 1) << 1);
            this.vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:font_quad_vertex", 40, this.vertexBufferBytes);
        }
    }

    private void putVertex(float f, float f2, float f3, float f4, int i) {
        this.vertexData.putFloat(f);
        this.vertexData.putFloat(f2);
        this.vertexData.putFloat(0.0F);
        this.vertexData.putFloat(f3);
        this.vertexData.putFloat(f4);
        this.vertexData.putInt(i);
    }

    private void putRotatedVertex(float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8, int i) {
        float f9 = f - f3;
        float f10 = f2 - f4;
        float f11 = f3 + f9 * f5 - f10 * f6;
        float f12 = f4 + f9 * f6 + f10 * f5;
        this.putVertex(f11, f12, f7, f8, i);
    }

    private void addGlyph(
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
        float f11,
        float f12
    ) {
        if (this.glyphCount == 0 && DrawBatcher.isEnabled()) {
            DrawBatcher.register(this);
        }

        this.ensureVertexDataCapacity(96);
        int abgr = toAbgr(i);
        if (f9 == 0.0F) {
            float f13 = f + f3;
            float f14 = f2 + f4;
            int i3 = this.gradientEnd == 0 ? abgr : toAbgr(this.gradientEnd & 16777215 | i & 0xFF000000);
            int i4 = i3 == abgr ? abgr : averageColor(abgr, i3);
            this.putVertex(f, f2, f5, f6, abgr);
            this.putVertex(f, f14, f5, f8, i4);
            this.putVertex(f13, f14, f7, f8, i3);
            this.putVertex(f13, f2, f7, f6, i4);
        } else {
            float f15 = (float)Math.cos(f9);
            float f16 = (float)Math.sin(f9);
            float f17 = f + f3;
            float f18 = f2 + f4;
            this.putRotatedVertex(f, f2, f10, f11, f15, f16, f5, f6, abgr);
            this.putRotatedVertex(f, f18, f10, f11, f15, f16, f5, f8, abgr);
            this.putRotatedVertex(f17, f18, f10, f11, f15, f16, f7, f8, abgr);
            this.putRotatedVertex(f17, f2, f10, f11, f15, f16, f7, f6, abgr);
        }

        this.glyphCount++;
    }

    private int guiWidth() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client != null && client.getWindow() != null ? (int)Math.ceil(client.getWindow().getFramebufferWidth() / 2.0) : 960;
    }

    private int guiHeight() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client != null && client.getWindow() != null ? (int)Math.ceil(client.getWindow().getFramebufferHeight() / 2.0) : 540;
    }

    private void ensureInitialized() {
        if (!this.initialized) {
            this.vertexData = MemoryUtil.memAlloc(MIN_VERTEX_BUFFER_BYTES);
            this.uniformData = MemoryUtil.memAlloc(6144);
            this.vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:font_quad_vertex", 40, this.vertexBufferBytes);
            this.uniformBuffers = new GpuBuffer[128];
            this.initialized = true;
        }
    }

    private GpuBuffer nextUniformBuffer() {
        GpuBuffer buffer = this.uniformBuffers[this.nextUniformIndex];
        if (buffer == null) {
            int nextUniformIndex = this.nextUniformIndex;
            buffer = RenderSystem.getDevice().createBuffer(() -> "client:font_uniform_" + nextUniformIndex, 136, 64L);
            this.uniformBuffers[this.nextUniformIndex] = buffer;
        }

        this.nextUniformIndex = (this.nextUniformIndex + 1) % 128;
        return buffer;
    }

    public void drawText(Font font, String text, float f, float f2, float f3, int i) {
        this.drawText(font, text, f, f2, f3, i, 0.0F, 0, 0.0F);
    }

    public void drawText(Font font, String text, float f, float f2, float f3, int color, float outlineWidth, int outlineColor, float f5) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() != null) {
            if (text != null && !text.isEmpty()) {
                text = this.replaceCodePoints(text);
                text = ColorFormatter.get(text);
                font.ensureLoaded();
                if (font.getGlyphCount() != 0) {
                    this.ensureInitialized();
                    if (this.batchFont != null && (this.batchFont != font || this.outlineWidth != outlineWidth || this.outlineColor != outlineColor)) {
                        this.flush();
                    }

                    this.batchFont = font;
                    this.outlineWidth = outlineWidth;
                    this.outlineColor = outlineColor;
                    float f6 = f3 / font.getFontSize();
                    float f7 = f;
                    float f8 = f2;
                    float radians = (float)Math.toRadians(f5);
                    float f9 = 0.0F;
                    float f10 = 0.0F;
                    if (f5 != 0.0F) {
                        f9 = f + this.getTextWidth(font, text, f3) / 2.0F;
                        f10 = f2 + this.getTextHeight(font, text, f3) / 2.0F;
                    }

                    int i3 = color;
                    int i4 = 0;

                    while (i4 < text.length()) {
                        long l = this.parseColorCode(text, i4, color, i3);
                        if (l != -1L) {
                            i3 = (int)l;
                            i4 += (int)(l >>> 32);
                        } else {
                            int i5 = text.codePointAt(i4);
                            int i6 = Character.charCount(i5);
                            if (i5 == 10) {
                                f7 = f;
                                f8 += font.getLineHeight() * f6;
                                i4 += i6;
                            } else {
                                Glyph glyph = font.getGlyph(i5);
                                if (glyph == null) {
                                    Glyph glyph2 = font.getGlyph(63);
                                    if (glyph2 != null) {
                                        f7 += glyph2.xAdvance * f6;
                                    } else {
                                        f7 += f3 * 0.5F;
                                    }

                                    i4 += i6;
                                } else {
                                    float f11 = f7 + glyph.xOffset * f6;
                                    float f12 = f8 + glyph.yOffset * f6;
                                    float f13 = glyph.width * f6;
                                    float f14 = glyph.height * f6;
                                    if (glyph.width > 0.0F && glyph.height > 0.0F) {
                                        this.addGlyph(
                                            f11,
                                            f12,
                                            f13,
                                            f14,
                                            glyph.u0,
                                            glyph.v0,
                                            glyph.u1,
                                            glyph.v1,
                                            i3,
                                            radians,
                                            f9,
                                            f10,
                                            f6
                                        );
                                    }

                                    f7 += glyph.xAdvance * f6;
                                    if (this.glyphCount >= MAX_GLYPHS) {
                                        this.flush();
                                        this.batchFont = font;
                                    }

                                    i4 += i6;
                                }
                            }
                        }
                    }

                    if (!DrawBatcher.isEnabled()) {
                        this.flush();
                    }
                }
            }
        }
    }

    public void drawTextFading(Font font, String text, float f, float f2, float f3, float f4, int i) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() != null) {
            if (text != null && !text.isEmpty()) {
                if (this.getTextWidth(font, text, f3) <= f4) {
                    this.drawText(font, text, f, f2, f3, i, 0.0F, 0, 0.0F);
                } else {
                    int i2 = i >> 24 & 0xFF;
                    if (i2 != 0) {
                        int i3 = i & 16777215;
                        float f5 = f4 - 40.0F;
                        text = this.replaceCodePoints(text);
                        text = ColorFormatter.get(text);
                        font.ensureLoaded();
                        if (font.getGlyphCount() != 0) {
                            this.ensureInitialized();
                            if (this.batchFont != null && (this.batchFont != font || this.outlineWidth != 0.0F || this.outlineColor != 0)) {
                                this.flush();
                            }

                            this.batchFont = font;
                            this.outlineWidth = 0.0F;
                            this.outlineColor = 0;
                            float f6 = f3 / font.getFontSize();
                            float f7 = 0.0F;
                            int i4 = 0;

                            while (i4 < text.length()) {
                                int i5 = this.colorCodeLength(text, i4);
                                if (i5 > 0) {
                                    i4 += i5;
                                } else {
                                    int i6 = text.codePointAt(i4);
                                    int i7 = Character.charCount(i6);
                                    Glyph glyph = font.getGlyph(i6);
                                    float f8;
                                    if (glyph != null) {
                                        f8 = glyph.xAdvance * f6;
                                    } else {
                                        Glyph glyph2 = font.getGlyph(63);
                                        f8 = glyph2 != null ? glyph2.xAdvance * f6 : f3 * 0.5F;
                                    }

                                    if (f7 + f8 > f4) {
                                        break;
                                    }

                                    int i8 = i2;
                                    if (f7 > f5) {
                                        float f9 = (f7 - f5) / (f4 - f5);
                                        i8 = (int)(i2 * (1.0F - f9));
                                    }

                                    if (i8 > 0 && glyph != null && glyph.width > 0.0F && glyph.height > 0.0F) {
                                        this.addGlyph(
                                            f + f7 + glyph.xOffset * f6,
                                            f2 + glyph.yOffset * f6,
                                            glyph.width * f6,
                                            glyph.height * f6,
                                            glyph.u0,
                                            glyph.v0,
                                            glyph.u1,
                                            glyph.v1,
                                            i8 << 24 | i3,
                                            0.0F,
                                            0.0F,
                                            0.0F,
                                            f6
                                        );
                                        if (this.glyphCount >= MAX_GLYPHS) {
                                            this.flush();
                                            this.batchFont = font;
                                        }
                                    }

                                    f7 += f8;
                                    i4 += i7;
                                }
                            }

                            if (!DrawBatcher.isEnabled()) {
                                this.flush();
                            }
                        }
                    }
                }
            }
        }
    }

    public void drawTextFadingReverse(Font font, String text, float f, float f2, float f3, float f4, int i) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() != null) {
            if (text != null && !text.isEmpty()) {
                if (this.getTextWidth(font, text, f3) <= f4) {
                    this.drawText(font, text, f, f2, f3, i, 0.0F, 0, 0.0F);
                } else {
                    int i2 = i >> 24 & 0xFF;
                    if (i2 != 0) {
                        int i3 = i & 16777215;
                        float f5 = 40.0F;
                        text = this.replaceCodePoints(text);
                        text = ColorFormatter.get(text);
                        font.ensureLoaded();
                        if (font.getGlyphCount() != 0) {
                            this.ensureInitialized();
                            if (this.batchFont != null && (this.batchFont != font || this.outlineWidth != 0.0F || this.outlineColor != 0)) {
                                this.flush();
                            }

                            this.batchFont = font;
                            this.outlineWidth = 0.0F;
                            this.outlineColor = 0;
                            float f6 = f3 / font.getFontSize();
                            float textWidth = this.getTextWidth(font, text, f3);
                            float f7 = textWidth - f4;
                            float f8 = 0.0F;
                            float f9 = 0.0F;
                            int i4 = 0;

                            while (i4 < text.length()) {
                                int i5 = this.colorCodeLength(text, i4);
                                if (i5 > 0) {
                                    i4 += i5;
                                } else {
                                    int i6 = text.codePointAt(i4);
                                    int i7 = Character.charCount(i6);
                                    Glyph glyph = font.getGlyph(i6);
                                    float f10;
                                    if (glyph != null) {
                                        f10 = glyph.xAdvance * f6;
                                    } else {
                                        Glyph glyph2 = font.getGlyph(63);
                                        f10 = glyph2 != null ? glyph2.xAdvance * f6 : f3 * 0.5F;
                                    }

                                    if (f8 < f7) {
                                        f8 += f10;
                                        i4 += i7;
                                    } else {
                                        if (f9 + f10 > f4) {
                                            break;
                                        }

                                        int i8 = i2;
                                        if (f9 < f5) {
                                            i8 = (int)(i2 * (f9 / f5));
                                        }

                                        if (i8 > 0 && glyph != null && glyph.width > 0.0F && glyph.height > 0.0F) {
                                            this.addGlyph(
                                                f + f9 + glyph.xOffset * f6,
                                                f2 + glyph.yOffset * f6,
                                                glyph.width * f6,
                                                glyph.height * f6,
                                                glyph.u0,
                                                glyph.v0,
                                                glyph.u1,
                                                glyph.v1,
                                                i8 << 24 | i3,
                                                0.0F,
                                                0.0F,
                                                0.0F,
                                                f6
                                            );
                                            if (this.glyphCount >= MAX_GLYPHS) {
                                                this.flush();
                                                this.batchFont = font;
                                            }
                                        }

                                        f9 += f10;
                                        i4 += i7;
                                    }
                                }
                            }

                            if (!DrawBatcher.isEnabled()) {
                                this.flush();
                            }
                        }
                    }
                }
            }
        }
    }

    public void drawTextRightAlignFadeLeft(Font font, String text, float f, float f2, float f3, float f4, int i) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() != null) {
            if (text != null && !text.isEmpty()) {
                float textWidth = this.getTextWidth(font, text, f3);
                float f5 = f - textWidth;
                if (f5 >= f4) {
                    this.drawText(font, text, f5, f2, f3, i, 0.0F, 0, 0.0F);
                } else {
                    int i2 = i >> 24 & 0xFF;
                    if (i2 != 0) {
                        int i3 = i & 16777215;
                        float f6 = Math.min(32.0F, textWidth * 0.45F);
                        if (f6 < 1.0F) {
                            f6 = 1.0F;
                        }

                        text = this.replaceCodePoints(text);
                        text = ColorFormatter.get(text);
                        font.ensureLoaded();
                        if (font.getGlyphCount() != 0) {
                            this.ensureInitialized();
                            if (this.batchFont != null && (this.batchFont != font || this.outlineWidth != 0.0F || this.outlineColor != 0)) {
                                this.flush();
                            }

                            this.batchFont = font;
                            this.outlineWidth = 0.0F;
                            this.outlineColor = 0;
                            float f7 = f3 / font.getFontSize();
                            float f8 = 0.0F;
                            int i4 = 0;

                            while (i4 < text.length()) {
                                int i5 = this.colorCodeLength(text, i4);
                                if (i5 > 0) {
                                    i4 += i5;
                                } else {
                                    int i6 = text.codePointAt(i4);
                                    int i7 = Character.charCount(i6);
                                    Glyph glyph = font.getGlyph(i6);
                                    float f9;
                                    if (glyph != null) {
                                        f9 = glyph.xAdvance * f7;
                                    } else {
                                        Glyph glyph2 = font.getGlyph(63);
                                        f9 = glyph2 != null ? glyph2.xAdvance * f7 : f3 * 0.5F;
                                    }

                                    float f10 = f5 + f8;
                                    float f11 = f10 + f9;
                                    int i8 = i2;
                                    if (f11 <= f4) {
                                        i8 = 0;
                                    } else if (f10 < f4 + f6) {
                                        float f12 = (f11 - f4) / f6;
                                        if (f12 < 0.0F) {
                                            f12 = 0.0F;
                                        }

                                        if (f12 > 1.0F) {
                                            f12 = 1.0F;
                                        }

                                        i8 = (int)(i2 * f12);
                                    }

                                    if (i8 > 0 && glyph != null && glyph.width > 0.0F && glyph.height > 0.0F) {
                                        this.addGlyph(
                                            f10 + glyph.xOffset * f7,
                                            f2 + glyph.yOffset * f7,
                                            glyph.width * f7,
                                            glyph.height * f7,
                                            glyph.u0,
                                            glyph.v0,
                                            glyph.u1,
                                            glyph.v1,
                                            i8 << 24 | i3,
                                            0.0F,
                                            0.0F,
                                            0.0F,
                                            f7
                                        );
                                        if (this.glyphCount >= MAX_GLYPHS) {
                                            this.flush();
                                            this.batchFont = font;
                                        }
                                    }

                                    f8 += f9;
                                    i4 += i7;
                                }
                            }

                            if (!DrawBatcher.isEnabled()) {
                                this.flush();
                            }
                        }
                    }
                }
            }
        }
    }

    public void drawTextRotatedAroundPoint(
        Font font, String text, float f, float f2, float f3, int color, float outlineWidth, int outlineColor, float f5, float f6, float f7
    ) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() != null) {
            if (text != null && !text.isEmpty()) {
                text = this.replaceCodePoints(text);
                text = ColorFormatter.get(text);
                font.ensureLoaded();
                if (font.getGlyphCount() != 0) {
                    this.ensureInitialized();
                    if (this.batchFont != null && (this.batchFont != font || this.outlineWidth != outlineWidth || this.outlineColor != outlineColor)) {
                        this.flush();
                    }

                    this.batchFont = font;
                    this.outlineWidth = outlineWidth;
                    this.outlineColor = outlineColor;
                    float f8 = f3 / font.getFontSize();
                    float f9 = f;
                    float f10 = f2;
                    float radians = (float)Math.toRadians(f5);
                    int i3 = color;
                    int i4 = 0;

                    while (i4 < text.length()) {
                        long l = this.parseColorCode(text, i4, color, i3);
                        if (l != -1L) {
                            i3 = (int)l;
                            i4 += (int)(l >>> 32);
                        } else {
                            int i5 = text.codePointAt(i4);
                            int i6 = Character.charCount(i5);
                            if (i5 == 10) {
                                f9 = f;
                                f10 += font.getLineHeight() * f8;
                                i4 += i6;
                            } else {
                                Glyph glyph = font.getGlyph(i5);
                                if (glyph == null) {
                                    Glyph glyph2 = font.getGlyph(63);
                                    if (glyph2 != null) {
                                        f9 += glyph2.xAdvance * f8;
                                    } else {
                                        f9 += f3 * 0.5F;
                                    }

                                    i4 += i6;
                                } else {
                                    float f11 = f9 + glyph.xOffset * f8;
                                    float f12 = f10 + glyph.yOffset * f8;
                                    float f13 = glyph.width * f8;
                                    float f14 = glyph.height * f8;
                                    if (glyph.width > 0.0F && glyph.height > 0.0F) {
                                        this.addGlyph(
                                            f11,
                                            f12,
                                            f13,
                                            f14,
                                            glyph.u0,
                                            glyph.v0,
                                            glyph.u1,
                                            glyph.v1,
                                            i3,
                                            radians,
                                            f6,
                                            f7,
                                            f8
                                        );
                                    }

                                    f9 += glyph.xAdvance * f8;
                                    if (this.glyphCount >= MAX_GLYPHS) {
                                        this.flush();
                                        this.batchFont = font;
                                    }

                                    i4 += i6;
                                }
                            }
                        }
                    }

                    if (!DrawBatcher.isEnabled()) {
                        this.flush();
                    }
                }
            }
        }
    }

    @Override
    public int batchLayer() {
        return 3;
    }

    private void sealBatch() {
        if (this.glyphCount != 0 && this.batchFont != null) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.getFramebuffer() == null) {
                this.glyphCount = 0;
                this.batchFont = null;
            } else {
                GpuTextureView textureView = this.batchFont.getTextureView();
                if (textureView != null && !textureView.isClosed()) {
                    int glyphCount = this.glyphCount;
                    int uniformOffset = this.drawCount++ * 48;
                    this.uniformData.position(uniformOffset);
                    this.uniformData.putFloat(this.guiWidth());
                    this.uniformData.putFloat(this.guiHeight());
                    this.uniformData.putFloat(2.0F);
                    this.uniformData.putFloat(this.outlineWidth);
                    this.uniformData.putFloat((this.outlineColor >> 16 & 0xFF) / 255.0F);
                    this.uniformData.putFloat((this.outlineColor >> 8 & 0xFF) / 255.0F);
                    this.uniformData.putFloat((this.outlineColor & 0xFF) / 255.0F);
                    this.uniformData.putFloat((this.outlineColor >> 24 & 0xFF) / 255.0F);
                    this.uniformData.putFloat(this.batchFont.getAtlasWidth());
                    this.uniformData.putFloat(this.batchFont.getAtlasHeight());
                    this.uniformData.putFloat(this.batchFont.getDistanceRange());
                    this.uniformData.putFloat(this.batchFont.getFontSize());
                    GpuBuffer buffer = this.nextUniformBuffer();
                    int baseVertex = this.vertexCount;
                    int indexCount = glyphCount * 6;
                    this.vertexCount += glyphCount * 4;
                    this.arrayList.add(new DrawCall(buffer, textureView, baseVertex, indexCount, uniformOffset));
                    this.glyphCount = 0;
                    this.batchFont = null;
                } else {
                    this.glyphCount = 0;
                    this.batchFont = null;
                }
            }
        } else {
            this.glyphCount = 0;
            this.batchFont = null;
        }
    }

    @Override
    public void uploadBatch(CommandEncoder commandEncoder) {
        this.sealBatch();

        for (int i = 0; i < this.arrayList.size(); i++) {
            DrawCall drawCall = this.arrayList.get(i);
            this.uniformData.position(drawCall.uniformOffset()).limit(drawCall.uniformOffset() + 48);
            commandEncoder.writeToBuffer(drawCall.buffer().slice(0L, 48L), this.uniformData);
        }

        this.uniformData.clear();
        int position = this.vertexData.position();
        if (position > 0) {
            this.vertexData.flip();
            this.ensureGpuBufferCapacity(position);
            commandEncoder.writeToBuffer(this.vertexBuffer.slice(0L, position), this.vertexData);
            this.vertexData.limit(this.vertexData.capacity()).position(position);
        }
    }

    @Override
    public void drawBatch(RenderPass renderPass) {
        this.drawSegment(renderPass, this.arrayList.size() - this.drawnSegments);
        this.discardBatch();
    }

    @Override
    public boolean segmented() {
        return true;
    }

    @Override
    public int takeSegment() {
        this.sealBatch();
        int i = this.arrayList.size() - this.takenSegments;
        this.takenSegments = this.arrayList.size();
        return i;
    }

    @Override
    public boolean segmentsFull() {
        return this.drawCount >= 127;
    }

    @Override
    public void dropDrawn() {
        this.arrayList.subList(0, this.drawnSegments).clear();
        this.takenSegments = this.takenSegments - this.drawnSegments;
        this.drawnSegments = 0;
        if (this.arrayList.isEmpty() && this.glyphCount == 0) {
            this.discardBatch();
        }
    }

    @Override
    public void drawSegment(RenderPass renderPass, int i) {
        if (i > 0 && this.vertexBuffer != null) {
            GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
            renderPass.setPipeline(PIPELINE);
            renderPass.setVertexBuffer(0, this.vertexBuffer);
            ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);

            for (int j = this.drawnSegments + i; this.drawnSegments < j; this.drawnSegments++) {
                DrawCall drawCall = this.arrayList.get(this.drawnSegments);
                if (!drawCall.view().isClosed()) {
                    renderPass.bindTexture("Sampler0", drawCall.view(), sampler);
                    renderPass.setUniform("FontData", drawCall.buffer());
                    renderPass.setIndexBuffer(sequentialBuffer.getIndexBuffer(drawCall.indexCount()), sequentialBuffer.getIndexType());
                    renderPass.drawIndexed(drawCall.baseVertex(), 0, drawCall.indexCount(), 1);
                }
            }
        }
    }

    @Override
    public void discardBatch() {
        this.arrayList.clear();
        this.glyphCount = 0;
        this.vertexCount = 0;
        this.drawCount = 0;
        this.drawnSegments = 0;
        this.takenSegments = 0;
        this.batchFont = null;
        if (this.uniformData != null) {
            this.uniformData.clear();
        }

        if (this.vertexData != null) {
            this.vertexData.clear();
        }
    }

    public void flush() {
        this.sealBatch();
        if (DrawBatcher.isEnabled()) {
            if (this.drawCount == 128) {
                DrawBatcher.flushPending();
            }
        } else if (!this.arrayList.isEmpty()) {
            DrawBatcher.drawImmediate(this, true);
        }
    }

    public float getTextWidth(Font font, String text, float f) {
        font.ensureLoaded();
        float f2 = f / font.getFontSize();
        text = this.replaceCodePoints(text);
        Float f3 = font.widthCache.get(text);
        if (f3 != null) {
            return f3 * f2;
        } else {
            String stripForWidth = ColorFormatter.stripForWidth(text);
            Float width = stripForWidth.equals(text) ? null : font.widthCache.get(stripForWidth);
            if (width == null) {
                width = this.measureWidth(font, stripForWidth);
                font.widthCache.put(stripForWidth, width);
            }

            font.widthCache.put(text, width);
            return width * f2;
        }
    }

    private float measureWidth(Font font, String text) {
        float f = 0.0F;
        float f2 = 0.0F;
        int i = 0;

        while (i < text.length()) {
            int i2 = this.colorCodeLength(text, i);
            if (i2 > 0) {
                i += i2;
            } else {
                int i3 = text.codePointAt(i);
                int i4 = Character.charCount(i3);
                if (i3 == 10) {
                    f2 = Math.max(f2, f);
                    f = 0.0F;
                    i += i4;
                } else {
                    Glyph glyph = font.getGlyph(i3);
                    if (glyph != null) {
                        f += glyph.xAdvance;
                    } else {
                        Glyph glyph2 = font.getGlyph(63);
                        if (glyph2 != null) {
                            f += glyph2.xAdvance;
                        } else {
                            f += font.getFontSize() * 0.5F;
                        }
                    }

                    i += i4;
                }
            }
        }

        return Math.max(f2, f);
    }

    public float getTextHeight(Font font, String text, float f) {
        font.ensureLoaded();
        float f2 = f / font.getFontSize();
        int i = 1;

        for (int j = 0; j < text.length(); j++) {
            if (text.charAt(j) == '\n') {
                i++;
            }
        }

        return i * font.getLineHeight() * f2;
    }

    static int displayCodePoint(int i) {
        return CODE_POINT_REPLACEMENTS.getOrDefault(i, i);
    }

    static boolean displays(Font font, int i) {
        return i != STRIPPED_CODE_POINT && font.hasGlyph(displayCodePoint(i));
    }

    private String replaceCodePoints(String text) {
        String text2 = TEXT_CACHE.get(text);
        if (text2 != null) {
            return text2;
        } else {
            StringBuilder builder = null;
            int i = 0;

            while (i < text.length()) {
                int i2 = text.codePointAt(i);
                int i3 = Character.charCount(i2);
                if (i2 == STRIPPED_CODE_POINT) {
                    if (builder == null) {
                        builder = new StringBuilder(text.substring(0, i));
                    }
                } else {
                    Integer i4 = CODE_POINT_REPLACEMENTS.get(i2);
                    if (i4 != null) {
                        if (builder == null) {
                            builder = new StringBuilder(text.substring(0, i));
                        }

                        builder.appendCodePoint(i4);
                    } else if (builder != null) {
                        builder.appendCodePoint(i2);
                    }
                }

                i += i3;
            }

            String text3 = builder != null ? builder.toString() : text;
            TEXT_CACHE.put(text, text3);
            return text3;
        }
    }

    private long parseColorCode(String text, int i, int color, int i3) {
        char c = text.charAt(i);
        if (c != '$' && c != 167 && c != '&') {
            return -1L;
        } else {
            ColorFormatter.ColorMatch tag = ColorFormatter.parseTag(text, i, color);
            if (tag != null) {
                return (long)tag.length() << 32 | tag.color() & 4294967295L;
            } else {
                int i4 = text.codePointAt(i);
                int i5 = Character.charCount(i4);
                if ((i4 == 167 || i4 == 38) && i + i5 < text.length()) {
                    int i6 = text.codePointAt(i + i5);
                    if (i6 == 35 && i + i5 + 6 < text.length()) {
                        int i7 = 0;
                        boolean flag2 = true;

                        for (int j = 0; j < 6; j++) {
                            int i8 = Character.digit(text.charAt(i + i5 + 1 + j), 16);
                            if (i8 < 0) {
                                flag2 = false;
                                break;
                            }

                            i7 = i7 << 4 | i8;
                        }

                        if (flag2) {
                            int i9 = 0xFF000000 | i7;
                            return (long)(i5 + 7) << 32 | i9 & 4294967295L;
                        }
                    }

                    int i10 = FORMAT_CODES.indexOf(Character.toLowerCase((char)i6));
                    if (i10 >= 0) {
                        int i11 = i10 < 16 ? COLOR_CODE_COLORS[i10] : (i10 == 21 ? color : i3);
                        return (long)(i5 + Character.charCount(i6)) << 32 | i11 & 4294967295L;
                    }
                }

                return -1L;
            }
        }
    }

    private int colorCodeLength(String text, int i) {
        long l = this.parseColorCode(text, i, 0, 0);
        return l == -1L ? 0 : (int)(l >>> 32);
    }

    public void close() {
        this.discardBatch();
        if (this.uniformBuffers != null) {
            for (GpuBuffer gpuBuffer : this.uniformBuffers) {
                if (gpuBuffer != null) {
                    gpuBuffer.close();
                }
            }

            this.uniformBuffers = null;
        }

        this.nextUniformIndex = 0;
        if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
            this.vertexBuffer = null;
        }

        if (this.vertexData != null) {
            MemoryUtil.memFree(this.vertexData);
            this.vertexData = null;
        }

        if (this.uniformData != null) {
            MemoryUtil.memFree(this.uniformData);
            this.uniformData = null;
        }

        this.initialized = false;
    }

    static {
        for (int i = 0; i < 16; i++) {
            int i2 = (i >> 3 & 1) * 85;
            int i3 = (i >> 2 & 1) * 170 + i2;
            int i4 = (i >> 1 & 1) * 170 + i2;
            int i5 = (i & 1) * 170 + i2;
            if (i == 6) {
                i3 += 85;
            }

            COLOR_CODE_COLORS[i] = 0xFF000000 | i3 << 16 | i4 << 8 | i5;
            COLOR_CODE_COLORS[i + 16] = (i3 & 16579836) >> 2 << 24 | i3 << 16 | i4 << 8 | i5;
        }

        FORMAT_CODES = new String(
            new char[]{'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f', 'k', 'l', 'm', 'n', 'o', 'r'}
        );
        TEXT_CACHE = new LinkedHashMap<String, String>(257, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(Entry<String, String> entry) {
                return this.size() > TEXT_CACHE_SIZE;
            }
        };
        CODE_POINT_REPLACEMENTS = new HashMap<>();
        CODE_POINT_REPLACEMENTS.put(7424, 97);
        CODE_POINT_REPLACEMENTS.put(665, 98);
        CODE_POINT_REPLACEMENTS.put(7428, 99);
        CODE_POINT_REPLACEMENTS.put(7429, 100);
        CODE_POINT_REPLACEMENTS.put(7431, 101);
        CODE_POINT_REPLACEMENTS.put(1171, 102);
        CODE_POINT_REPLACEMENTS.put(610, 103);
        CODE_POINT_REPLACEMENTS.put(668, 104);
        CODE_POINT_REPLACEMENTS.put(618, 105);
        CODE_POINT_REPLACEMENTS.put(7434, 106);
        CODE_POINT_REPLACEMENTS.put(7435, 107);
        CODE_POINT_REPLACEMENTS.put(671, 108);
        CODE_POINT_REPLACEMENTS.put(7437, 109);
        CODE_POINT_REPLACEMENTS.put(628, 110);
        CODE_POINT_REPLACEMENTS.put(7439, 111);
        CODE_POINT_REPLACEMENTS.put(7448, 112);
        CODE_POINT_REPLACEMENTS.put(491, 113);
        CODE_POINT_REPLACEMENTS.put(640, 114);
        CODE_POINT_REPLACEMENTS.put(42801, 115);
        CODE_POINT_REPLACEMENTS.put(7451, 116);
        CODE_POINT_REPLACEMENTS.put(7452, 117);
        CODE_POINT_REPLACEMENTS.put(7456, 118);
        CODE_POINT_REPLACEMENTS.put(7457, 119);
        CODE_POINT_REPLACEMENTS.put(655, 121);
        CODE_POINT_REPLACEMENTS.put(7458, 122);
        STRIPPED_CODE_POINT = "⚡".codePointAt(0);
    }

    @Environment(EnvType.CLIENT)
    private record DrawCall(GpuBuffer buffer, GpuTextureView view, int baseVertex, int indexCount, int uniformOffset) {
    }
}
