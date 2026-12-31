package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public class GlassOutlineRenderer {
    private static final int BLUR_LEVELS = 3;
    private static final Identifier DOWN_PIPELINE_ID = Identifier.of("client", "pipeline/glass_outline_down");
    private static final Identifier DOWN_VERTEX_SHADER_ID = Identifier.of("client", "core/glass_outline");
    private static final Identifier DOWN_FRAGMENT_SHADER_ID = Identifier.of("client", "core/glass_outline_down");
    private static final Identifier UP_PIPELINE_ID = Identifier.of("client", "pipeline/glass_outline_up");
    private static final Identifier UP_VERTEX_SHADER_ID = Identifier.of("client", "core/glass_outline");
    private static final Identifier UP_FRAGMENT_SHADER_ID = Identifier.of("client", "core/glass_outline_up");
    private static final Identifier COMBINE_PIPELINE_ID = Identifier.of("client", "pipeline/glass_outline_combine");
    private static final Identifier COMBINE_VERTEX_SHADER_ID = Identifier.of("client", "core/glass_outline");
    private static final Identifier COMBINE_FRAGMENT_SHADER_ID = Identifier.of("client", "core/glass_outline_combine");
    private static final RenderPipeline DOWN_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(DOWN_PIPELINE_ID)
            .withVertexShader(DOWN_VERTEX_SHADER_ID)
            .withFragmentShader(DOWN_FRAGMENT_SHADER_ID)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("KawaseOutlineData", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withBlend(BlendFunction.LIGHTNING)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final RenderPipeline UP_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(UP_PIPELINE_ID)
            .withVertexShader(UP_VERTEX_SHADER_ID)
            .withFragmentShader(UP_FRAGMENT_SHADER_ID)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("KawaseOutlineData", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withBlend(BlendFunction.LIGHTNING)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final RenderPipeline COMBINE_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(COMBINE_PIPELINE_ID)
            .withVertexShader(COMBINE_VERTEX_SHADER_ID)
            .withFragmentShader(COMBINE_FRAGMENT_SHADER_ID)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("OutlineData", UniformType.UNIFORM_BUFFER)
            .withSampler("maskTexture")
            .withSampler("glowTexture")
            .withSampler("sceneTexture")
            .withBlend(BlendFunction.LIGHTNING)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private final GpuTexture[] mipTextures = new GpuTexture[3];
    private final GpuTextureView[] mipTextureViews = new GpuTextureView[3];
    private final int[] mipWidths = new int[3];
    private final int[] mipHeights = new int[3];
    private static final int MAX_RECTS = 8;
    private GpuBuffer kawaseUniformBuffer;
    private GpuBuffer combineUniformBuffer;
    private GpuBuffer vertexBuffer;
    private ByteBuffer kawaseData;
    private ByteBuffer combineData;
    private boolean initialized = false;
    private int textureWidth = 0;
    private int textureHeight = 0;
    private boolean shimmerEnabled = true;
    private float shimmerWidth = 0.04F;
    private float shimmerPeriodSec = 5.0F;
    private final float[] rectData = new float[32];
    private int rectCount = 0;

    public void setShimmerEnabled(boolean shimmerEnabled) {
        this.shimmerEnabled = shimmerEnabled;
    }

    public void setShimmerWidth(float shimmerWidth) {
        this.shimmerWidth = Math.max(0.005F, shimmerWidth);
    }

    public void setShimmerPeriodSec(float shimmerPeriodSec) {
        this.shimmerPeriodSec = Math.max(0.5F, shimmerPeriodSec);
    }

    public void setFriendRects(float[] floats, int i) {
        this.rectCount = Math.min(i, 8);
        System.arraycopy(floats, 0, this.rectData, 0, this.rectCount * 4);
    }

    private void ensureInitialized() {
        if (!this.initialized) {
            this.kawaseData = MemoryUtil.memAlloc(16);
            this.combineData = MemoryUtil.memAlloc(208);
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0);
            data.flip();
            this.vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "minecraft:glass_outline_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);
            this.kawaseUniformBuffer = RenderSystem.getDevice().createBuffer(() -> "minecraft:glass_outline_kawase_ubo", 136, 16L);
            this.combineUniformBuffer = RenderSystem.getDevice().createBuffer(() -> "minecraft:glass_outline_combine_ubo", 136, 208L);
            this.initialized = true;
        }
    }

    private void ensureMips(int textureWidth, int textureHeight) {
        if (textureWidth != this.textureWidth || textureHeight != this.textureHeight || this.mipTextures[0] == null) {
            this.closeTextures();
            int width = textureWidth;
            int height = textureHeight;

            for (int j = 0; j < 3; j++) {
                width = Math.max(1, width / 2);
                height = Math.max(1, height / 2);
                this.mipWidths[j] = width;
                this.mipHeights[j] = height;
                int i3 = j;
                this.mipTextures[j] = RenderSystem.getDevice()
                    .createTexture(() -> "minecraft:glass_outline_mip_" + i3, 12, TextureFormat.RGBA8, width, height, 1, 1);
                this.mipTextureViews[j] = RenderSystem.getDevice().createTextureView(this.mipTextures[j]);
            }

            this.textureWidth = textureWidth;
            this.textureHeight = textureHeight;
        }
    }

    private void closeTextures() {
        for (int i = 0; i < 3; i++) {
            if (this.mipTextureViews[i] != null) {
                this.mipTextureViews[i].close();
                this.mipTextureViews[i] = null;
            }

            if (this.mipTextures[i] != null) {
                this.mipTextures[i].close();
                this.mipTextures[i] = null;
            }
        }
    }

    private void writeBlurUniforms(CommandEncoder commandEncoder, float f, float f2, float f3) {
        this.kawaseData.clear();
        this.kawaseData.putFloat(f);
        this.kawaseData.putFloat(f2);
        this.kawaseData.putFloat(f3);
        this.kawaseData.putFloat(0.0F);
        this.kawaseData.flip();
        commandEncoder.writeToBuffer(this.kawaseUniformBuffer.slice(), this.kawaseData);
    }

    private void writeCombineUniforms(
        CommandEncoder commandEncoder, int i, int i2, int i3, int i4, int i5, int i6, float f, boolean flag2, float f2
    ) {
        this.combineData.clear();
        this.putColor(i3);
        this.putColor(i4);
        this.combineData.putFloat(1.0F / i);
        this.combineData.putFloat(1.0F / i2);
        this.combineData.putFloat(i5);
        this.combineData.putFloat(this.rectCount);
        this.combineData.putFloat(i6);
        this.combineData.putFloat(0.0F);
        this.combineData.putFloat(f);
        this.combineData.putFloat(this.shimmerEnabled ? 1.0F : 0.0F);
        this.combineData.putFloat(this.shimmerWidth);
        this.combineData.putFloat(flag2 ? 1.0F : 0.0F);
        this.combineData.putFloat(f2);
        this.combineData.putFloat(0.0F);

        for (int j = 0; j < 8; j++) {
            int i7 = j * 4;
            if (j < this.rectCount) {
                this.combineData.putFloat(this.rectData[i7]);
                this.combineData.putFloat(this.rectData[i7 + 1]);
                this.combineData.putFloat(this.rectData[i7 + 2]);
                this.combineData.putFloat(this.rectData[i7 + 3]);
            } else {
                this.combineData.putFloat(0.0F);
                this.combineData.putFloat(0.0F);
                this.combineData.putFloat(0.0F);
                this.combineData.putFloat(0.0F);
            }
        }

        this.combineData.flip();
        commandEncoder.writeToBuffer(this.combineUniformBuffer.slice(), this.combineData);
    }

    private void putColor(int i) {
        this.combineData.putFloat((i >> 16 & 0xFF) / 255.0F);
        this.combineData.putFloat((i >> 8 & 0xFF) / 255.0F);
        this.combineData.putFloat((i & 0xFF) / 255.0F);
        this.combineData.putFloat((i >> 24 & 0xFF) / 255.0F);
    }

    public void renderOutline(
        GpuTextureView gpuTextureView, GpuTextureView colorAttachment, int i, int i2, float f, int i3, int i4, int i5, int i6
    ) {
        this.renderOutline(gpuTextureView, colorAttachment, i, i2, f, i3, i4, i5, i6, gpuTextureView, false);
    }

    public void renderOutline(
        GpuTextureView gpuTextureView,
        GpuTextureView colorAttachment,
        int textureWidth,
        int textureHeight,
        float f,
        int i3,
        int i4,
        int i5,
        int i6,
        GpuTextureView gpuTextureView2,
        boolean flag2
    ) {
        this.ensureInitialized();
        this.ensureMips(textureWidth, textureHeight);
        CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
        GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        GpuTextureView gpuTextureView3 = gpuTextureView;
        int i7 = textureWidth;
        int i8 = textureHeight;

        for (int j = 0; j < 3; j++) {
            this.writeBlurUniforms(commandEncoder, 0.5F / i7, 0.5F / i8, 1.0F);
            GpuBufferSlice slice = RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
            GpuTextureView gpuTextureView4 = gpuTextureView3;
            int i9 = j;

            try (RenderPass renderPass = commandEncoder.createRenderPass(
                    () -> "minecraft:glass_outline_down_" + i9, this.mipTextureViews[i9], OptionalInt.of(0)
                )) {
                renderPass.setPipeline(DOWN_PIPELINE);
                renderPass.setVertexBuffer(0, this.vertexBuffer);
                renderPass.bindTexture("Sampler0", gpuTextureView4, sampler);
                RenderSystem.bindDefaultUniforms(renderPass);
                renderPass.setUniform("DynamicTransforms", slice);
                renderPass.setUniform("KawaseOutlineData", this.kawaseUniformBuffer);
                renderPass.draw(0, 6);
            }

            gpuTextureView3 = this.mipTextureViews[j];
            i7 = this.mipWidths[j];
            i8 = this.mipHeights[j];
        }

        for (int k = 2; k > 0; k--) {
            float f2 = Math.max(0.5F, f / 4.0F);
            float f3 = Math.min(f2, 4.0F);
            this.writeBlurUniforms(commandEncoder, 0.5F / this.mipWidths[k], 0.5F / this.mipHeights[k], f3);
            GpuBufferSlice slice2 = RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
            int i10 = k;

            try (RenderPass renderPass2 = commandEncoder.createRenderPass(
                    () -> "minecraft:glass_outline_up_" + (i10 - 1), this.mipTextureViews[i10 - 1], OptionalInt.of(0)
                )) {
                renderPass2.setPipeline(UP_PIPELINE);
                renderPass2.setVertexBuffer(0, this.vertexBuffer);
                renderPass2.bindTexture("Sampler0", this.mipTextureViews[i10], sampler);
                RenderSystem.bindDefaultUniforms(renderPass2);
                renderPass2.setUniform("DynamicTransforms", slice2);
                renderPass2.setUniform("KawaseOutlineData", this.kawaseUniformBuffer);
                renderPass2.draw(0, 6);
            }
        }

        long l = (long)(this.shimmerPeriodSec * 1000.0F);
        float f4 = (float)(System.currentTimeMillis() % l) / (float)l;
        float f5 = Math.max(8.0F, f + i3 + 6.0F);
        this.writeCombineUniforms(commandEncoder, textureWidth, textureHeight, i5, i6, i3, i4, f4, flag2, f5);
        GpuBufferSlice slice3 = RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        try (RenderPass renderPass3 = commandEncoder.createRenderPass(() -> "minecraft:glass_outline_combine", colorAttachment, OptionalInt.empty())) {
            renderPass3.setPipeline(COMBINE_PIPELINE);
            renderPass3.setVertexBuffer(0, this.vertexBuffer);
            renderPass3.bindTexture("maskTexture", gpuTextureView, sampler);
            renderPass3.bindTexture("glowTexture", this.mipTextureViews[0], sampler);
            renderPass3.bindTexture("sceneTexture", gpuTextureView2, sampler);
            RenderSystem.bindDefaultUniforms(renderPass3);
            renderPass3.setUniform("DynamicTransforms", slice3);
            renderPass3.setUniform("OutlineData", this.combineUniformBuffer);
            renderPass3.draw(0, 6);
        }
    }

    public void close() {
        this.closeTextures();
        if (this.kawaseUniformBuffer != null) {
            this.kawaseUniformBuffer.close();
            this.kawaseUniformBuffer = null;
        }

        if (this.combineUniformBuffer != null) {
            this.combineUniformBuffer.close();
            this.combineUniformBuffer = null;
        }

        if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
            this.vertexBuffer = null;
        }

        if (this.kawaseData != null) {
            MemoryUtil.memFree(this.kawaseData);
            this.kawaseData = null;
        }

        if (this.combineData != null) {
            MemoryUtil.memFree(this.combineData);
            this.combineData = null;
        }

        this.initialized = false;
        this.textureWidth = 0;
        this.textureHeight = 0;
    }
}
