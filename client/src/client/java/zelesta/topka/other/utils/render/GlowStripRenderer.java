package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import org.joml.Vector3f;

@Environment(EnvType.CLIENT)
public final class GlowStripRenderer {
    public static final Identifier TEXTURE = Identifier.of("client", "textures/visuals/glow_soft.png");
    private static final RenderPipeline DEPTH_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/glow_strip"))
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderPipeline THROUGH_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/glow_strip_through"))
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    public static final RenderLayer DEPTH_LAYER = RenderLayer.of(
        "client_glow_strip", RenderSetup.builder(DEPTH_PIPELINE).texture("Sampler0", TEXTURE).expectedBufferSize(131072).build()
    );
    public static final RenderLayer THROUGH_LAYER = RenderLayer.of(
        "client_glow_strip_through", RenderSetup.builder(THROUGH_PIPELINE).texture("Sampler0", TEXTURE).expectedBufferSize(131072).build()
    );
    public static final float CORE_WHITEN = 0.45F;
    private static final float MIN_PEAK_BRIGHTNESS = 204.0F;
    private static final int MAX_POINTS = 256;
    private static final int MAX_COMET_STEPS = 420;
    private static final float COMET_SPACING = 0.25F;
    private static final float HALO_ALPHA = 0.025F;
    private static final float GLOW_ALPHA = 0.22F;
    private static final float CORE_ALPHA = 0.5F;
    private final float[] pointXs = new float[256];
    private final float[] pointYs = new float[256];
    private final float[] pointZs = new float[256];
    private final float[] pointDistances = new float[256];
    private final int[] pointColors = new int[256];
    private final float[] sideXs = new float[256];
    private final float[] sideYs = new float[256];
    private final float[] sideZs = new float[256];
    private final Vector3f cameraRight = new Vector3f();
    private final Vector3f cameraUp = new Vector3f();
    private int size;
    private boolean sidesComputed;
    private boolean sidesClosed;

    public static RenderLayer layer(boolean flag3) {
        return flag3 ? THROUGH_LAYER : DEPTH_LAYER;
    }

    public void camera(Camera camera) {
        camera.getRotation().transform(1.0F, 0.0F, 0.0F, this.cameraRight);
        camera.getRotation().transform(0.0F, 1.0F, 0.0F, this.cameraUp);
    }

    public GlowStripRenderer clear() {
        this.size = 0;
        this.sidesComputed = false;
        return this;
    }

    public int size() {
        return this.size;
    }

    public void add(float f, float f2, float f3, float f4, int i) {
        if (this.size < 256) {
            this.pointXs[this.size] = f;
            this.pointYs[this.size] = f2;
            this.pointZs[this.size] = f3;
            this.pointDistances[this.size] = f4;
            this.pointColors[this.size] = i;
            this.size++;
            this.sidesComputed = false;
        }
    }

    public void comet(
        VertexConsumer vertexConsumer, Matrix4f matrix4f, GlowTrail glowTrail, double d, double d2, double d3, float f, int i, float f2
    ) {
        int i2 = glowTrail.size();
        float f3 = (i >>> 24) / 255.0F;
        if (i2 != 0 && !(f3 <= 0.004F)) {
            this.clear();

            for (int j = i2 - 1; j >= 0 && this.size < 256; j--) {
                this.pointXs[this.size] = (float)(glowTrail.x(j) - d);
                this.pointYs[this.size] = (float)(glowTrail.y(j) - d2);
                this.pointZs[this.size] = (float)(glowTrail.z(j) - d3);
                this.pointDistances[this.size] = this.size == 0
                    ? 0.0F
                    : this.pointDistances[this.size - 1] + this.distance(this.size - 1, this.size);
                this.size++;
            }

            float f4 = this.pointDistances[this.size - 1];
            float f5 = Math.max(f * COMET_SPACING, 0.003F);
            int i3 = Math.min(MAX_COMET_STEPS, (int)(f4 / f5));
            if (i3 > 0) {
                f5 = f4 / i3;
            }

            int i4 = shade(i, HALO_ALPHA * f2, 0.0F);
            int i5 = shade(i, GLOW_ALPHA, 0.1F);
            int i6 = shade(i, 0.5F, 0.45F);
            int i7 = 0;

            for (int k = 0; k <= i3; k++) {
                float f6 = k * f5;
                float f7 = this.pointXs[0];
                float f8 = this.pointYs[0];
                float f9 = this.pointZs[0];
                if (this.size > 1) {
                    while (i7 < this.size - 2 && this.pointDistances[i7 + 1] < f6) {
                        i7++;
                    }

                    float f10 = this.pointDistances[i7 + 1] - this.pointDistances[i7];
                    float f11 = f10 > 1.0E-6F ? MathHelper.clamp((f6 - this.pointDistances[i7]) / f10, 0.0F, 1.0F) : 0.0F;
                    int i8 = Math.max(0, i7 - 1);
                    int i9 = Math.min(this.size - 1, i7 + 2);
                    f7 = catmullRom(
                        this.pointXs[i8], this.pointXs[i7], this.pointXs[i7 + 1], this.pointXs[i9], f11
                    );
                    f8 = catmullRom(
                        this.pointYs[i8], this.pointYs[i7], this.pointYs[i7 + 1], this.pointYs[i9], f11
                    );
                    f9 = catmullRom(
                        this.pointZs[i8], this.pointZs[i7], this.pointZs[i7 + 1], this.pointZs[i9], f11
                    );
                }

                float f12 = f4 > 1.0E-6F ? 1.0F - f6 / f4 : 1.0F;
                float f13 = f * (0.3F + 0.7F * (float)Math.pow(f12, 1.3));
                float f14 = f12 * (float)Math.sqrt(f12);
                if (!(f14 < 0.004F)) {
                    if (f2 > 0.0F) {
                        this.sprite(vertexConsumer, matrix4f, f7, f8, f9, f13 * 2.2F, scaleAlpha(i4, f14));
                    }

                    this.sprite(vertexConsumer, matrix4f, f7, f8, f9, f13, scaleAlpha(i5, f14));
                    this.sprite(vertexConsumer, matrix4f, f7, f8, f9, f13 * 0.45F, scaleAlpha(i6, f14));
                }
            }

            this.clear();
        }
    }

    public void glow(VertexConsumer vertexConsumer, Matrix4f matrix4f, boolean flag3, float f, float f2) {
        if (f > 0.0F) {
            this.draw(vertexConsumer, matrix4f, flag3, 4.6F, 0.17F * f, 0.0F);
        }

        this.draw(vertexConsumer, matrix4f, flag3, 1.9F, 0.55F, 0.08F);
        if (f2 > 0.0F) {
            this.draw(vertexConsumer, matrix4f, flag3, 0.72F, f2, 0.45F);
        }
    }

    public void draw(VertexConsumer vertexConsumer, Matrix4f matrix, boolean sidesClosed, float f, float f2, float f3) {
        if (this.size >= 2) {
            if (!this.sidesComputed || this.sidesClosed != sidesClosed) {
                this.computeSideVectors(sidesClosed);
            }

            int i = sidesClosed ? this.size : this.size - 1;

            for (int j = 0; j < i; j++) {
                int i2 = j + 1 == this.size ? 0 : j + 1;
                int argb = shade(this.pointColors[j], f2, f3);
                int argb2 = shade(this.pointColors[i2], f2, f3);
                if ((argb | argb2) >>> 24 != 0) {
                    float f4 = this.pointDistances[j] * f;
                    float f5 = this.pointDistances[i2] * f;
                    vertexConsumer.vertex(
                            matrix,
                            this.pointXs[j] - this.sideXs[j] * f4,
                            this.pointYs[j] - this.sideYs[j] * f4,
                            this.pointZs[j] - this.sideZs[j] * f4
                        )
                        .texture(0.5F, 0.0F)
                        .color(argb);
                    vertexConsumer.vertex(
                            matrix,
                            this.pointXs[i2] - this.sideXs[i2] * f5,
                            this.pointYs[i2] - this.sideYs[i2] * f5,
                            this.pointZs[i2] - this.sideZs[i2] * f5
                        )
                        .texture(0.5F, 0.0F)
                        .color(argb2);
                    vertexConsumer.vertex(
                            matrix,
                            this.pointXs[i2] + this.sideXs[i2] * f5,
                            this.pointYs[i2] + this.sideYs[i2] * f5,
                            this.pointZs[i2] + this.sideZs[i2] * f5
                        )
                        .texture(0.5F, 1.0F)
                        .color(argb2);
                    vertexConsumer.vertex(
                            matrix,
                            this.pointXs[j] + this.sideXs[j] * f4,
                            this.pointYs[j] + this.sideYs[j] * f4,
                            this.pointZs[j] + this.sideZs[j] * f4
                        )
                        .texture(0.5F, 1.0F)
                        .color(argb);
                }
            }
        }
    }

    public void orb(VertexConsumer vertexConsumer, Matrix4f matrix4f, float f, float f2, float f3, float f4, int i, float f5) {
        if (f5 > 0.0F) {
            this.sprite(vertexConsumer, matrix4f, f, f2, f3, f4 * 5.5F, shade(i, 0.28F * f5, 0.0F));
        }

        this.sprite(vertexConsumer, matrix4f, f, f2, f3, f4 * 2.2F, shade(i, 0.85F, 0.15F));
        this.sprite(vertexConsumer, matrix4f, f, f2, f3, f4, shade(i, 1.0F, 0.45F));
    }

    public void sprite(VertexConsumer vertexConsumer, Matrix4f matrix, float f, float f2, float f3, float f4, int argb) {
        if (argb >>> 24 != 0) {
            argb = vivid(argb);
            float f5 = this.cameraRight.x * f4;
            float f6 = this.cameraRight.y * f4;
            float f7 = this.cameraRight.z * f4;
            float f8 = this.cameraUp.x * f4;
            float f9 = this.cameraUp.y * f4;
            float f10 = this.cameraUp.z * f4;
            vertexConsumer.vertex(matrix, f - f5 - f8, f2 - f6 - f9, f3 - f7 - f10).texture(0.0F, 1.0F).color(argb);
            vertexConsumer.vertex(matrix, f + f5 - f8, f2 + f6 - f9, f3 + f7 - f10).texture(1.0F, 1.0F).color(argb);
            vertexConsumer.vertex(matrix, f + f5 + f8, f2 + f6 + f9, f3 + f7 + f10).texture(1.0F, 0.0F).color(argb);
            vertexConsumer.vertex(matrix, f - f5 + f8, f2 - f6 + f9, f3 - f7 + f10).texture(0.0F, 0.0F).color(argb);
        }
    }

    public static int withAlpha(int i, float value) {
        return i & 16777215 | (int)(MathHelper.clamp(value, 0.0F, 1.0F) * 255.0F) << 24;
    }

    public static int mix(int i, int i2, float value) {
        float delta = MathHelper.clamp(value, 0.0F, 1.0F);
        int i3 = MathHelper.lerp(delta, i >>> 24, i2 >>> 24);
        int i4 = MathHelper.lerp(delta, i >> 16 & 0xFF, i2 >> 16 & 0xFF);
        int i5 = MathHelper.lerp(delta, i >> 8 & 0xFF, i2 >> 8 & 0xFF);
        int i6 = MathHelper.lerp(delta, i & 0xFF, i2 & 0xFF);
        return i3 << 24 | i4 << 16 | i5 << 8 | i6;
    }

    public static int vivid(int i) {
        int i2 = i >> 16 & 0xFF;
        int i3 = i >> 8 & 0xFF;
        int i4 = i & 0xFF;
        int i5 = Math.max(i2, Math.max(i3, i4));
        if (i5 != 0 && !(i5 >= MIN_PEAK_BRIGHTNESS)) {
            float f = MathHelper.clamp((i5 - 8) / 32.0F, 0.0F, 1.0F);
            float f2 = 1.0F + (MIN_PEAK_BRIGHTNESS / i5 - 1.0F) * f;
            return i & 0xFF000000 | (int)(i2 * f2) << 16 | (int)(i3 * f2) << 8 | (int)(i4 * f2);
        } else {
            return i;
        }
    }

    private static int shade(int vivid2, float f, float f2) {
        vivid2 = vivid(vivid2);
        float value = (vivid2 >>> 24) / 255.0F * f;
        int i2 = vivid2 >> 16 & 0xFF;
        int i3 = vivid2 >> 8 & 0xFF;
        int i4 = vivid2 & 0xFF;
        if (f2 > 0.0F) {
            i2 += (int)((255 - i2) * f2);
            i3 += (int)((255 - i3) * f2);
            i4 += (int)((255 - i4) * f2);
        }

        return (int)(MathHelper.clamp(value, 0.0F, 1.0F) * 255.0F) << 24 | i2 << 16 | i3 << 8 | i4;
    }

    private static int scaleAlpha(int i, float f) {
        return (int)((i >>> 24) * f) << 24 | i & 16777215;
    }

    private float distance(int i, int i2) {
        float f = this.pointXs[i2] - this.pointXs[i];
        float f2 = this.pointYs[i2] - this.pointYs[i];
        float f3 = this.pointZs[i2] - this.pointZs[i];
        return MathHelper.sqrt(f * f + f2 * f2 + f3 * f3);
    }

    private static float catmullRom(float f, float f2, float f3, float f4, float f5) {
        float f6 = f5 * f5;
        float f7 = f6 * f5;
        return 0.5F
            * (
                2.0F * f2
                    + (f3 - f) * f5
                    + (2.0F * f - 5.0F * f2 + 4.0F * f3 - f4) * f6
                    + (3.0F * f2 - f - 3.0F * f3 + f4) * f7
            );
    }

    private void computeSideVectors(boolean sidesClosed) {
        float f = 0.0F;
        float f2 = 1.0F;
        float f3 = 0.0F;

        for (int i = 0; i < this.size; i++) {
            int i2 = sidesClosed ? (i == 0 ? this.size - 1 : i - 1) : Math.max(0, i - 1);
            int i3 = sidesClosed ? (i + 1 == this.size ? 0 : i + 1) : Math.min(this.size - 1, i + 1);
            float f4 = this.pointXs[i3] - this.pointXs[i2];
            float f5 = this.pointYs[i3] - this.pointYs[i2];
            float f6 = this.pointZs[i3] - this.pointZs[i2];
            float f7 = this.pointXs[i];
            float f8 = this.pointYs[i];
            float f9 = this.pointZs[i];
            float f10 = f5 * f9 - f6 * f8;
            float f11 = f6 * f7 - f4 * f9;
            float f12 = f4 * f8 - f5 * f7;
            float f13 = MathHelper.sqrt(f10 * f10 + f11 * f11 + f12 * f12);
            if (f13 > 1.0E-7F) {
                f = f10 / f13;
                f2 = f11 / f13;
                f3 = f12 / f13;
            }

            this.sideXs[i] = f;
            this.sideYs[i] = f2;
            this.sideZs[i] = f3;
        }

        this.sidesComputed = true;
        this.sidesClosed = sidesClosed;
    }
}
