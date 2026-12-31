package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import zelesta.topka.other.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
final class LightMesh {
    static final BlendFunction ADDITIVE = new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE, SourceFactor.ZERO, DestFactor.ONE);
    static final RenderLayer FILL = createLayer("light_fill", BlendFunction.TRANSLUCENT, DepthTestFunction.LEQUAL_DEPTH_TEST);
    static final RenderLayer GLOW = createLayer("light_glow", ADDITIVE, DepthTestFunction.LEQUAL_DEPTH_TEST);
    static final RenderLayer FILL_XRAY = createLayer("light_fill_xray", BlendFunction.TRANSLUCENT, DepthTestFunction.NO_DEPTH_TEST);
    static final RenderLayer GLOW_XRAY = createLayer("light_glow_xray", ADDITIVE, DepthTestFunction.NO_DEPTH_TEST);
    static final float[] GLOW_OFFSETS = new float[]{-1.0F, -0.62F, -0.3F, 0.0F, 0.3F, 0.62F, 1.0F};
    static final float[] GLOW_ALPHA = new float[]{0.0F, 0.12F, 0.48F, 1.0F, 0.48F, 0.12F, 0.0F};
    static final float[] CORE_OFFSETS = new float[]{-1.0F, -0.55F, 0.55F, 1.0F};
    static final float[] CORE_ALPHA = new float[]{0.0F, 1.0F, 1.0F, 0.0F};
    private static final float GLOW_WIDTH_SCALE = 5.5F;
    private static final float GLOW_OPACITY = 0.42F;
    private static final float CORE_WHITENESS = 0.35F;
    int count;
    float[] x = new float[0];
    float[] y = new float[0];
    float[] z = new float[0];
    float[] width = new float[0];
    float[] alpha = new float[0];
    private float[] offsetXs = new float[0];
    private float[] offsetYs = new float[0];
    private float[] offsetZs = new float[0];

    void begin(int i) {
        this.count = 0;
        if (this.x.length < i) {
            this.x = new float[i];
            this.y = new float[i];
            this.z = new float[i];
            this.width = new float[i];
            this.alpha = new float[i];
            this.offsetXs = new float[i];
            this.offsetYs = new float[i];
            this.offsetZs = new float[i];
        }
    }

    void add(float f, float f2, float f3, float f4, float f5) {
        this.x[this.count] = f;
        this.y[this.count] = f2;
        this.z[this.count] = f3;
        this.width[this.count] = f4;
        this.alpha[this.count++] = f5;
    }

    void draw(VertexConsumer vertexConsumer, Matrix4f matrix4f, float[] floats, float[] floats2, float f, int i, float f2) {
        if (this.count >= 2) {
            this.computeSideVectors();

            for (int j = 0; j < this.count - 1; j++) {
                if (!(this.alpha[j] <= 0.004F) || !(this.alpha[j + 1] <= 0.004F)) {
                    for (int k = 0; k < floats.length - 1; k++) {
                        this.addStripVertex(vertexConsumer, matrix4f, j, floats[k] * f, i, floats2[k] * f2);
                        this.addStripVertex(vertexConsumer, matrix4f, j, floats[k + 1] * f, i, floats2[k + 1] * f2);
                        this.addStripVertex(vertexConsumer, matrix4f, j + 1, floats[k + 1] * f, i, floats2[k + 1] * f2);
                        this.addStripVertex(vertexConsumer, matrix4f, j + 1, floats[k] * f, i, floats2[k] * f2);
                    }
                }
            }
        }
    }

    private void addStripVertex(VertexConsumer vertexConsumer, Matrix4f matrix, int i, float f, int i2, float f2) {
        float f3 = f * this.width[i];
        vertexConsumer.vertex(
                matrix,
                this.x[i] + this.offsetXs[i] * f3,
                this.y[i] + this.offsetYs[i] * f3,
                this.z[i] + this.offsetZs[i] * f3
            )
            .color(ColorUtil.replAlpha(i2, toByte(this.alpha[i] * f2)));
    }

    private void computeSideVectors() {
        float f = 0.0F;
        float f2 = 1.0F;
        float f3 = 0.0F;

        for (int i = 0; i < this.count; i++) {
            int i2 = Math.max(0, i - 1);
            int i3 = Math.min(this.count - 1, i + 1);
            float f4 = this.x[i3] - this.x[i2];
            float f5 = this.y[i3] - this.y[i2];
            float f6 = this.z[i3] - this.z[i2];
            float f7 = f5 * this.z[i] - f6 * this.y[i];
            float f8 = f6 * this.x[i] - f4 * this.z[i];
            float f9 = f4 * this.y[i] - f5 * this.x[i];
            float f10 = MathHelper.sqrt(f7 * f7 + f8 * f8 + f9 * f9);
            if (f10 < 1.0E-5F) {
                f7 = f;
                f8 = f2;
                f9 = f3;
            } else {
                f7 /= f10;
                f8 /= f10;
                f9 /= f10;
                if (f7 * f + f8 * f2 + f9 * f3 < 0.0F && i > 0) {
                    f7 = -f7;
                    f8 = -f8;
                    f9 = -f9;
                }
            }

            f = f7;
            this.offsetXs[i] = f7;
            f2 = f8;
            this.offsetYs[i] = f8;
            f3 = f9;
            this.offsetZs[i] = f9;
        }
    }

    void drawLight(Immediate immediate, Matrix4f matrix4f, int i, float f, boolean flag) {
        this.draw(immediate.getBuffer(flag ? GLOW_XRAY : GLOW), matrix4f, GLOW_OFFSETS, GLOW_ALPHA, GLOW_WIDTH_SCALE, i, GLOW_OPACITY * f);
        this.draw(immediate.getBuffer(flag ? FILL_XRAY : FILL), matrix4f, CORE_OFFSETS, CORE_ALPHA, 1.0F, ColorUtil.overCol(i, -1, CORE_WHITENESS), f);
    }

    static float smoothstep(float value) {
        value = MathHelper.clamp(value, 0.0F, 1.0F);
        return value * value * (3.0F - 2.0F * value);
    }

    static int toByte(float value) {
        return Math.round(MathHelper.clamp(value, 0.0F, 1.0F) * 255.0F);
    }

    private static RenderLayer createLayer(String name, BlendFunction blendFunction, DepthTestFunction depthTestFunction) {
        RenderPipeline renderPipeline = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                .withLocation(Identifier.of("client", "pipeline/" + name))
                .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
                .withCull(false)
                .withDepthTestFunction(depthTestFunction)
                .withDepthWrite(false)
                .withBlend(blendFunction)
                .build()
        );
        return RenderLayer.of(name, RenderSetup.builder(renderPipeline).expectedBufferSize(262144).build());
    }
}
