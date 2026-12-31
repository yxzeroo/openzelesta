package zelesta.hud.render;

import com.mojang.blaze3d.textures.GpuTextureView;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.util.Window;
import org.joml.Matrix4f;
import zelesta.hud.module.impl.PerformanceModule;
import zelesta.hud.render.gpu.BlendMode;
import zelesta.hud.render.gpu.ColorTarget;
import zelesta.hud.render.gpu.GuiDraws;
import zelesta.hud.render.gpu.MineeShader;
import zelesta.hud.render.style.Corners;
import zelesta.hud.render.style.GlassStyle;
import zelesta.hud.util.ArgbUtil;

@Environment(EnvType.CLIENT)
public final class LiquidGlass {
    public static final int MAX_SHAPES = 8;
    private static final Shapes SHAPES = new Shapes();
    private static final float[] RIPPLE_DATA = new float[16];
    private static RotationTable useRipples;

    private LiquidGlass() {
    }

    public static void renderPreparedDraws(
        DrawContext context, float f, float f2, float f3, float f4, Corners corners, GlassStyle glassStyle, float f5
    ) {
        shapes().add(f, f2, f3, f4, corners).renderPreparedDraws(context, glassStyle, 0.0F, f5);
    }

    public static void renderPreparedDraws(
        DrawContext context, float f, float f2, float f3, float f4, float f5, GlassStyle glassStyle, float f6
    ) {
        renderPreparedDraws(context, f, f2, f3, f4, Corners.themed(f5), glassStyle, f6);
    }

    public static Shapes shapes() {
        return SHAPES.reset();
    }

    public static void useRipples(RotationTable rotationTable) {
        useRipples = rotationTable;
    }

    @Environment(EnvType.CLIENT)
    public static final class Shapes {
        private final float[] rects = new float[32];
        private final float[] cornerRadii = new float[32];
        private final float[] cornerShapes = new float[32];
        private final float[] innerRects = new float[32];
        private final float[] innerRadii = new float[32];
        private final Corners[] shapeCorners = new Corners[8];
        private int count;
        private float minX;
        private float minY;
        private float maxX;
        private float maxY;
        private float minHalfSize;

        private Shapes reset() {
            this.count = 0;
            this.minX = this.minY = this.minHalfSize = Float.MAX_VALUE;
            this.maxX = this.maxY = -Float.MAX_VALUE;
            return this;
        }

        public Shapes add(float f, float f2, float f3, float f4, Corners corners) {
            if (this.count < 8 && !(f3 <= 0.0F) && !(f4 <= 0.0F)) {
                int i = this.count * 4;
                this.rects[i] = f + f3 / 2.0F;
                this.rects[i + 1] = f2 + f4 / 2.0F;
                this.rects[i + 2] = f3 / 2.0F;
                this.rects[i + 3] = f4 / 2.0F;
                corners.writeRadii(this.cornerRadii, i);
                corners.writeShapes(this.cornerShapes, i);
                this.shapeCorners[this.count] = corners;
                this.minHalfSize = Math.min(this.minHalfSize, Math.min(f3, f4) / 2.0F);
                this.minX = Math.min(this.minX, f);
                this.minY = Math.min(this.minY, f2);
                this.maxX = Math.max(this.maxX, f + f3);
                this.maxY = Math.max(this.maxY, f2 + f4);
                this.count++;
                return this;
            } else {
                return this;
            }
        }

        public Shapes add(float f, float f2, float f3, float f4, float f5) {
            return this.add(f, f2, f3, f4, Corners.themed(f5));
        }

        public Shapes refreshBackdrop() {
            return this;
        }

        public void renderPreparedDraws(DrawContext context, GlassStyle glassStyle, float f, float f2) {
            if (this.count != 0 && !(f2 <= 0.001F)) {
                if (PerformanceModule.lite()) {
                    this.drawLite(context, glassStyle, f2);
                } else {
                    MineeShader liquidGlass = Shaders.liquidGlass();
                    if (liquidGlass.ready(BlendMode.NORMAL) && Backdrop.profiles()) {
                        float f3 = Math.clamp(glassStyle.blur, 0.0F, 1.0F) * 3.0F;
                        float f4 = this.count > 1 ? f : 0.0F;
                        float f5 = f4 * 0.25F;

                        for (int b = 0; b < this.count * 4; b += 4) {
                            this.innerRects[b] = this.rects[b];
                            this.innerRects[b + 1] = this.rects[b + 1];
                            this.innerRects[b + 2] = Math.max(0.5F, this.rects[b + 2] - f5);
                            this.innerRects[b + 3] = Math.max(0.5F, this.rects[b + 3] - f5);

                            for (int j = 0; j < 4; j++) {
                                this.innerRadii[b + j] = Math.max(0.0F, this.cornerRadii[b + j] - f5);
                            }
                        }

                        MinecraftClient client = MinecraftClient.getInstance();
                        Framebuffer framebuffer = client.getFramebuffer();
                        Matrix4f matrix = GuiDraws.pose(context);
                        float f6 = (float)Math.hypot(matrix.m00(), matrix.m01());
                        float f7 = this.maxX - this.minX;
                        float f8 = this.maxY - this.minY;
                        liquidGlass.safeGetUniform("OutSize").setter((float)framebuffer.textureWidth, (float)framebuffer.textureHeight);
                        liquidGlass.safeGetUniform("PixelScale").setter(client.getWindow().getScaleFactor() * f6);
                        liquidGlass.safeGetUniform("Time").setter(Theme.startTime());
                        liquidGlass.safeGetUniform("Shapes").setter(this.innerRects);
                        liquidGlass.safeGetUniform("Radii").setter(this.innerRadii);
                        liquidGlass.safeGetUniform("Corners").setter(this.cornerShapes);
                        liquidGlass.safeGetUniform("ShapeCount").setter(this.count);
                        liquidGlass.safeGetUniform("Merge").setter(f4);
                        liquidGlass.safeGetUniform("Bounds").setter(this.minX, this.minY, f7, f8);
                        liquidGlass.safeGetUniform("Blur").setter(glassStyle.blur);
                        liquidGlass.safeGetUniform("Refraction").setter(glassStyle.refraction);
                        liquidGlass.safeGetUniform("Bevel").setter(Math.max(0.5F, Math.min(glassStyle.bevel, this.minHalfSize - f5)));
                        liquidGlass.safeGetUniform("Curve").setter(glassStyle.curve);
                        liquidGlass.safeGetUniform("Magnify").setter(glassStyle.magnify);
                        liquidGlass.safeGetUniform("Dispersion").setter(glassStyle.dispersion);
                        liquidGlass.safeGetUniform("Specular").setter(glassStyle.specular);
                        liquidGlass.safeGetUniform("Sharpness").setter(glassStyle.sharpness);
                        liquidGlass.safeGetUniform("SpecularColor")
                            .setter(
                                ArgbUtil.getRed(glassStyle.specularColor) / 255.0F,
                                ArgbUtil.getGreen(glassStyle.specularColor) / 255.0F,
                                ArgbUtil.getBlue(glassStyle.specularColor) / 255.0F
                            );
                        setLightDirection(liquidGlass, glassStyle, client, this.minX + f7 / 2.0F, this.minY + f8 / 2.0F);
                        liquidGlass.safeGetUniform("Rim").setter(glassStyle.rim);
                        liquidGlass.safeGetUniform("RimWidth").setter(glassStyle.rimWidth);
                        liquidGlass.safeGetUniform("Fresnel").setter(glassStyle.fresnel);
                        liquidGlass.safeGetUniform("Saturation").setter(glassStyle.saturation);
                        liquidGlass.safeGetUniform("Brightness").setter(glassStyle.brightness);
                        liquidGlass.safeGetUniform("Contrast").setter(glassStyle.contrast);
                        liquidGlass.safeGetUniform("Grain").setter(glassStyle.grain);
                        liquidGlass.safeGetUniform("Wobble").setter(glassStyle.wobble);
                        liquidGlass.safeGetUniform("WobbleScale").setter(glassStyle.wobbleScale);
                        liquidGlass.safeGetUniform("WobbleSpeed").setter(glassStyle.wobbleSpeed);
                        liquidGlass.safeGetUniform("Depth").setter(glassStyle.depth);
                        QuadUniforms.upload(liquidGlass, "Tint", glassStyle.tint);
                        liquidGlass.safeGetUniform("RippleCount")
                            .setter(LiquidGlass.useRipples == null ? 0 : LiquidGlass.useRipples.write(LiquidGlass.RIPPLE_DATA));
                        if (LiquidGlass.useRipples != null) {
                            liquidGlass.safeGetUniform("Ripples").setter(LiquidGlass.RIPPLE_DATA);
                        }

                        float f9 = f4 + 2.0F;
                        float u = this.minX - f9;
                        float v = this.minY - f9;
                        float u2 = this.maxX + f9;
                        float v2 = this.maxY + f9;
                        int argb = ArgbUtil.fade(-1, f2);
                        BufferBuilder bufferBuilder = GuiDraws.beginPhase(liquidGlass);
                        bufferBuilder.vertex(matrix, u, v, 0.0F).texture(u, v).color(argb);
                        bufferBuilder.vertex(matrix, u, v2, 0.0F).texture(u, v2).color(argb);
                        bufferBuilder.vertex(matrix, u2, v2, 0.0F).texture(u2, v2).color(argb);
                        bufferBuilder.vertex(matrix, u2, v, 0.0F).texture(u2, v).color(argb);
                        GuiDraws.add(
                            context,
                            liquidGlass,
                            BlendMode.NORMAL,
                            bufferBuilder,
                            helper -> {
                                if (Backdrop.handleEvents()) {
                                    GpuTextureView sharpTexture = Backdrop.sharpTexture();
                                    GpuTextureView gpuTextureView = f3 > 0.0F && f3 < 2.0F
                                        ? orFallback(Backdrop.blurTexture(Backdrop.Level.LIGHT), sharpTexture)
                                        : sharpTexture;
                                    GpuTextureView view = f3 >= 1.0F
                                        ? orFallback(Backdrop.blurTexture(Backdrop.Level.MEDIUM), sharpTexture)
                                        : sharpTexture;
                                    GpuTextureView gpuTextureView3 = f3 >= 2.0F
                                        ? orFallback(Backdrop.blurTexture(Backdrop.Level.STRONG), sharpTexture)
                                        : sharpTexture;
                                    helper.texture("Sampler0", sharpTexture, ColorTarget.linear());
                                    helper.texture("Sampler1", gpuTextureView, ColorTarget.linear());
                                    helper.texture("Sampler2", view, ColorTarget.linear());
                                    helper.texture("Sampler3", gpuTextureView3, ColorTarget.linear());
                                } else {
                                    helper.skip();
                                }
                            }
                        );
                    } else {
                        this.drawFallback(context, glassStyle, f2);
                    }
                }
            }
        }

        private static void setLightDirection(MineeShader shader, GlassStyle glassStyle, MinecraftClient client, float f, float f2) {
            float lightX = Theme.lightX();
            float lightY = Theme.lightY();
            if (glassStyle.lightFollowsMouse) {
                Window window = client.getWindow();
                float f3 = (float)(client.mouse.getX() * window.getScaledWidth() / Math.max(1, window.getWidth()));
                float f4 = (float)(client.mouse.getY() * window.getScaledHeight() / Math.max(1, window.getHeight()));
                float f5 = f3 - f;
                float f6 = f4 - f2;
                float f7 = (float)Math.hypot(f5, f6);
                if (f7 > 1.0F) {
                    lightX = f5 / f7;
                    lightY = f6 / f7;
                }
            }

            shader.safeGetUniform("LightDir").setter(lightX, lightY);
        }

        private static GpuTextureView orFallback(GpuTextureView gpuTextureView, GpuTextureView gpuTextureView2) {
            return gpuTextureView == null ? gpuTextureView2 : gpuTextureView;
        }

        private void drawLite(DrawContext context, GlassStyle glassStyle, float f) {
            int color = glassStyle.tint.getColor(0);
            int i = ArgbUtil.withAlpha(color, Math.max(ArgbUtil.getAlpha(color), 200));
            int i2 = ArgbUtil.lerp(i, ArgbUtil.withAlpha(-1, ArgbUtil.getAlpha(i)), 0.07F);
            int i3 = ArgbUtil.withAlpha(-1, Math.round(56.0F * Math.min(1.0F, glassStyle.rim * 2.5F + 0.2F)));

            for (int j = 0; j < this.count; j++) {
                int i4 = j * 4;
                float f2 = this.rects[i4] - this.rects[i4 + 2];
                float f3 = this.rects[i4 + 1] - this.rects[i4 + 3];
                float f4 = this.rects[i4 + 2] * 2.0F;
                float f5 = this.rects[i4 + 3] * 2.0F;
                ShapeBatch.fill(context, f2, f3, f4, f5, this.shapeCorners[j], i2, i2, i, i, f);
                ShapeBatch.border(context, f2, f3, f4, f5, this.shapeCorners[j], 0.8F, i3, f);
            }
        }

        private void drawFallback(DrawContext context, GlassStyle glassStyle, float f) {
            int color = glassStyle.tint.getColor(0);
            int i = ArgbUtil.withAlpha(color, Math.max(ArgbUtil.getAlpha(color), 176));

            for (int j = 0; j < this.count; j++) {
                int i2 = j * 4;
                ShapeBatch.fill(
                    context,
                    this.rects[i2] - this.rects[i2 + 2],
                    this.rects[i2 + 1] - this.rects[i2 + 3],
                    this.rects[i2 + 2] * 2.0F,
                    this.rects[i2 + 3] * 2.0F,
                    this.shapeCorners[j],
                    i,
                    i,
                    i,
                    i,
                    f
                );
            }
        }
    }
}
