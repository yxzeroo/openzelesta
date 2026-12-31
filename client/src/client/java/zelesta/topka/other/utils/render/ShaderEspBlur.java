package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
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
public class ShaderEspBlur {
    private static final int MIP_LEVELS = 5;
    private static final int UNIFORM_BYTES = 128;
    private static final Identifier VERTEX_SHADER_ID = Identifier.of("client", "core/shader_esp_glow");
    private static final BlendFunction BLEND_FUNCTION = new BlendFunction(
        SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_ALPHA, SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_ALPHA
    );
    private static final RenderPipeline DOWN_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/shader_esp_down"))
            .withVertexShader(VERTEX_SHADER_ID)
            .withFragmentShader(Identifier.of("client", "core/shader_esp_down"))
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("EspKawaseData", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withBlend(BlendFunction.LIGHTNING)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final RenderPipeline UP_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/shader_esp_up"))
            .withVertexShader(VERTEX_SHADER_ID)
            .withFragmentShader(Identifier.of("client", "core/shader_esp_up"))
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("EspKawaseData", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withBlend(BlendFunction.LIGHTNING)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final RenderPipeline SOFTEN_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/shader_esp_soften"))
            .withVertexShader(VERTEX_SHADER_ID)
            .withFragmentShader(Identifier.of("client", "core/shader_esp_soften"))
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withSampler("Sampler0")
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final RenderPipeline COMBINE_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/shader_esp_combine"))
            .withVertexShader(VERTEX_SHADER_ID)
            .withFragmentShader(Identifier.of("client", "core/shader_esp_styled_combine"))
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("EspData", UniformType.UNIFORM_BUFFER)
            .withSampler("maskTexture")
            .withSampler("glowTexture")
            .withSampler("patternTexture")
            .withBlend(BLEND_FUNCTION)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private final GpuTexture[] mipTextures = new GpuTexture[5];
    private final GpuTextureView[] mipTextureViews = new GpuTextureView[5];
    private GpuTexture softenTexture;
    private GpuTextureView softenTextureView;
    private final int[] mipWidths = new int[5];
    private final int[] mipHeights = new int[5];
    private final GpuBuffer[] blurUniformBuffers = new GpuBuffer[10];
    private final float[] cachedUniformValues = new float[30];
    private GpuBuffer espUniformBuffer;
    private GpuBuffer vertexBuffer;
    private ByteBuffer blurData;
    private ByteBuffer uniformData;
    private boolean initialized = false;
    private int textureWidth = 0;
    private int textureHeight = 0;

    private void ensureInitialized() {
        if (!this.initialized) {
            this.blurData = MemoryUtil.memAlloc(16);
            this.uniformData = MemoryUtil.memAlloc(UNIFORM_BYTES);
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0);
            data.flip();
            this.vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "minecraft:shader_esp_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);
            this.espUniformBuffer = RenderSystem.getDevice().createBuffer(() -> "minecraft:shader_esp_ubo", 136, 128L);
            this.initialized = true;
        }
    }

    private void ensureMips(int textureWidth, int textureHeight) {
        if (textureWidth != this.textureWidth || textureHeight != this.textureHeight || this.mipTextures[0] == null) {
            this.closeTextures();
            int width = textureWidth;
            int height = textureHeight;

            for (int j = 0; j < 5; j++) {
                width = Math.max(1, width / 2);
                height = Math.max(1, height / 2);
                this.mipWidths[j] = width;
                this.mipHeights[j] = height;
                int i3 = j;
                this.mipTextures[j] = RenderSystem.getDevice()
                    .createTexture(() -> "minecraft:shader_esp_mip_" + i3, 12, TextureFormat.RGBA8, width, height, 1, 1);
                this.mipTextureViews[j] = RenderSystem.getDevice().createTextureView(this.mipTextures[j]);
            }

            this.textureWidth = textureWidth;
            this.textureHeight = textureHeight;
        }
    }

    private void ensureSoftMask() {
        if (this.softenTexture == null) {
            this.softenTexture = RenderSystem.getDevice()
                .createTexture(() -> "minecraft:shader_esp_soften", 12, TextureFormat.RGBA8, this.textureWidth, this.textureHeight, 1, 1);
            this.softenTextureView = RenderSystem.getDevice().createTextureView(this.softenTexture);
        }
    }

    private void closeTextures() {
        if (this.softenTextureView != null) {
            this.softenTextureView.close();
            this.softenTextureView = null;
        }

        if (this.softenTexture != null) {
            this.softenTexture.close();
            this.softenTexture = null;
        }

        for (int i = 0; i < 5; i++) {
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

    private GpuBuffer kawaseUbo(CommandEncoder commandEncoder, int i, float f, float f2, float f3) {
        GpuBuffer buffer = this.blurUniformBuffers[i];
        int i2 = i * 3;
        if (buffer != null && this.cachedUniformValues[i2] == f && this.cachedUniformValues[i2 + 1] == f2 && this.cachedUniformValues[i2 + 2] == f3) {
            return buffer;
        } else {
            if (buffer == null) {
                buffer = RenderSystem.getDevice().createBuffer(() -> "minecraft:shader_esp_kawase_ubo_" + i, 136, 16L);
                this.blurUniformBuffers[i] = buffer;
            }

            this.cachedUniformValues[i2] = f;
            this.cachedUniformValues[i2 + 1] = f2;
            this.cachedUniformValues[i2 + 2] = f3;
            this.blurData.clear();
            this.blurData.putFloat(f);
            this.blurData.putFloat(f2);
            this.blurData.putFloat(f3);
            this.blurData.putFloat(0.0F);
            this.blurData.flip();
            commandEncoder.writeToBuffer(buffer.slice(), this.blurData);
            return buffer;
        }
    }

    private void writeUniforms(CommandEncoder commandEncoder, int i, int i2, Settings helper) {
        this.uniformData.clear();
        this.putRgb(helper.color);
        this.uniformData.putFloat(clamp(helper.opacity, 0.0F, 1.0F));
        this.putRgb(helper.friendColor);
        this.uniformData.putFloat(helper.sourceColor ? (helper.solidColor ? 3.0F : 2.0F) : (helper.friendEnabled ? 1.0F : 0.0F));
        this.uniformData.putFloat(1.0F / i);
        this.uniformData.putFloat(1.0F / i2);
        this.uniformData.putFloat(Math.max(0, Math.min(5, helper.outlineWidth)));
        this.uniformData.putFloat(helper.outlineMode);
        this.uniformData.putFloat(Math.max(0.0F, helper.glowStrength));
        this.uniformData.putFloat(Math.max(0.05F, helper.glowFalloff));
        this.uniformData.putFloat(Math.max(0.0F, helper.fillOpacity));
        this.uniformData.putFloat(Math.max(0.0F, helper.innerGlow));
        this.uniformData.putFloat(Math.max(0.0F, helper.outlineStrength));
        this.uniformData.putFloat(clamp(helper.outlineWhite, 0.0F, 1.0F));
        this.uniformData.putFloat(helper.glowEnabled ? 1.0F : 0.0F);
        this.uniformData.putFloat(helper.fillEnabled ? 1.0F : 0.0F);
        this.uniformData.putFloat(cyclePhase(helper.shimmerPeriodSec));
        this.uniformData.putFloat(helper.shimmerEnabled ? 1.0F : 0.0F);
        this.uniformData.putFloat(Math.max(0.005F, helper.shimmerWidth));
        this.uniformData.putFloat(Math.max(0.0F, helper.shimmerBrightness));
        this.uniformData.putFloat(helper.pulseEnabled ? clamp(helper.pulseAmount, 0.0F, 1.0F) : 0.0F);
        this.uniformData.putFloat(cyclePhase(1.0F / Math.max(0.05F, helper.pulseSpeed)));
        this.uniformData.putFloat(Math.max(0.0F, helper.saturation));
        this.uniformData.putFloat(helper.outlineEnabled ? 1.0F : 0.0F);
        this.uniformData.putFloat(helper.patternView != null ? 1.0F : 0.0F);
        this.uniformData.putFloat(helper.maskFromAlpha ? 1.0F : 0.0F);
        this.uniformData.putFloat(clamp(helper.insideFade, 0.0F, 1.0F));
        this.uniformData.putFloat(0.0F);
        this.uniformData.flip();
        commandEncoder.writeToBuffer(this.espUniformBuffer.slice(), this.uniformData);
    }

    private void putRgb(int i) {
        this.uniformData.putFloat((i >> 16 & 0xFF) / 255.0F);
        this.uniformData.putFloat((i >> 8 & 0xFF) / 255.0F);
        this.uniformData.putFloat((i & 0xFF) / 255.0F);
    }

    private static float clamp(float f, float f2, float f3) {
        return f < f2 ? f2 : Math.min(f, f3);
    }

    private static float cyclePhase(float f) {
        long l = Math.max(1L, (long)(f * 1000.0F));
        return (float)(System.currentTimeMillis() % l) / (float)l;
    }

    public void render(GpuTextureView gpuTextureView, GpuTextureView colorAttachment, int textureWidth, int textureHeight, Settings helper) {
        this.ensureInitialized();
        this.ensureMips(textureWidth, textureHeight);
        float f = clamp(helper.glowRadius, 0.0F, 1.0F);
        int i3 = Math.max(1, Math.min(5, 1 + Math.round(f * 4.0F)));
        float f2 = 0.5F + f * 3.5F;
        CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
        GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        GpuBufferSlice slice = RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
        if (helper.softenMask) {
            this.ensureSoftMask();

            try (RenderPass renderPass = commandEncoder.createRenderPass(() -> "minecraft:shader_esp_soften", this.softenTextureView, OptionalInt.empty())) {
                renderPass.setPipeline(SOFTEN_PIPELINE);
                renderPass.setVertexBuffer(0, this.vertexBuffer);
                renderPass.bindTexture("Sampler0", gpuTextureView, sampler);
                RenderSystem.bindDefaultUniforms(renderPass);
                renderPass.setUniform("DynamicTransforms", slice);
                renderPass.draw(0, 6);
            }
        }

        GpuTextureView gpuTextureView3 = helper.softenMask ? this.softenTextureView : gpuTextureView;
        GpuTextureView gpuTextureView4 = gpuTextureView3;
        int i4 = textureWidth;
        int i5 = textureHeight;

        for (int j = 0; j < i3; j++) {
            GpuBuffer buffer = this.kawaseUbo(commandEncoder, j, 0.5F / i4, 0.5F / i5, 1.0F);
            GpuTextureView gpuTextureView5 = gpuTextureView4;
            int i6 = j;

            try (RenderPass renderPass2 = commandEncoder.createRenderPass(
                    () -> "minecraft:shader_esp_down_" + i6, this.mipTextureViews[i6], OptionalInt.of(0)
                )) {
                renderPass2.setPipeline(DOWN_PIPELINE);
                renderPass2.setVertexBuffer(0, this.vertexBuffer);
                renderPass2.bindTexture("Sampler0", gpuTextureView5, sampler);
                RenderSystem.bindDefaultUniforms(renderPass2);
                renderPass2.setUniform("DynamicTransforms", slice);
                renderPass2.setUniform("EspKawaseData", buffer);
                renderPass2.draw(0, 6);
            }

            gpuTextureView4 = this.mipTextureViews[j];
            i4 = this.mipWidths[j];
            i5 = this.mipHeights[j];
        }

        for (int k = i3 - 1; k > 0; k--) {
            GpuBuffer buffer2 = this.kawaseUbo(commandEncoder, 5 + k, 0.5F / this.mipWidths[k], 0.5F / this.mipHeights[k], f2);
            int i7 = k;

            try (RenderPass renderPass3 = commandEncoder.createRenderPass(
                    () -> "minecraft:shader_esp_up_" + (i7 - 1), this.mipTextureViews[i7 - 1], OptionalInt.of(0)
                )) {
                renderPass3.setPipeline(UP_PIPELINE);
                renderPass3.setVertexBuffer(0, this.vertexBuffer);
                renderPass3.bindTexture("Sampler0", this.mipTextureViews[i7], sampler);
                RenderSystem.bindDefaultUniforms(renderPass3);
                renderPass3.setUniform("DynamicTransforms", slice);
                renderPass3.setUniform("EspKawaseData", buffer2);
                renderPass3.draw(0, 6);
            }
        }

        this.writeUniforms(commandEncoder, textureWidth, textureHeight, helper);

        try (RenderPass renderPass4 = commandEncoder.createRenderPass(() -> "minecraft:shader_esp_combine", colorAttachment, OptionalInt.empty())) {
            renderPass4.setPipeline(COMBINE_PIPELINE);
            renderPass4.setVertexBuffer(0, this.vertexBuffer);
            renderPass4.bindTexture("maskTexture", gpuTextureView3, sampler);
            renderPass4.bindTexture("glowTexture", this.mipTextureViews[0], sampler);
            renderPass4.bindTexture("patternTexture", helper.patternView != null ? helper.patternView : gpuTextureView3, sampler);
            RenderSystem.bindDefaultUniforms(renderPass4);
            renderPass4.setUniform("DynamicTransforms", slice);
            renderPass4.setUniform("EspData", this.espUniformBuffer);
            renderPass4.draw(0, 6);
        }
    }

    public void close() {
        this.closeTextures();

        for (int i = 0; i < this.blurUniformBuffers.length; i++) {
            if (this.blurUniformBuffers[i] != null) {
                this.blurUniformBuffers[i].close();
                this.blurUniformBuffers[i] = null;
            }
        }

        if (this.espUniformBuffer != null) {
            this.espUniformBuffer.close();
            this.espUniformBuffer = null;
        }

        if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
            this.vertexBuffer = null;
        }

        if (this.blurData != null) {
            MemoryUtil.memFree(this.blurData);
            this.blurData = null;
        }

        if (this.uniformData != null) {
            MemoryUtil.memFree(this.uniformData);
            this.uniformData = null;
        }

        this.initialized = false;
        this.textureWidth = 0;
        this.textureHeight = 0;
    }

    @Environment(EnvType.CLIENT)
    public static final class Settings {
        public int color = -16711681;
        public int friendColor = -11141291;
        public boolean friendEnabled = true;
        public boolean sourceColor = false;
        public boolean solidColor = false;
        public float insideFade = 0.55F;
        public float opacity = 1.0F;
        public float saturation = 1.0F;
        public boolean glowEnabled = true;
        public float glowRadius = 0.5F;
        public float glowStrength = 1.4F;
        public float glowFalloff = 1.2F;
        public boolean fillEnabled = true;
        public float fillOpacity = 0.35F;
        public float innerGlow = 0.5F;
        public boolean outlineEnabled = true;
        public int outlineWidth = 2;
        public int outlineMode = 0;
        public float outlineStrength = 1.5F;
        public float outlineWhite = 0.5F;
        public boolean pulseEnabled = false;
        public float pulseSpeed = 1.0F;
        public float pulseAmount = 0.3F;
        public boolean shimmerEnabled = true;
        public float shimmerWidth = 0.04F;
        public float shimmerPeriodSec = 5.0F;
        public float shimmerBrightness = 0.8F;
        public GpuTextureView patternView;
        public boolean maskFromAlpha;
        public boolean softenMask;

        public void resetPattern() {
            this.patternView = null;
            this.maskFromAlpha = false;
            this.softenMask = false;
        }
    }
}
