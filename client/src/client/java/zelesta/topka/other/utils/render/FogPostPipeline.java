package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Builder;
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
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public final class FogPostPipeline {
    public static final int PARAM_COUNT = 44;
    private static final int STEP_BUFFER_COUNT = 8;
    private static final RenderPipeline MASK_PIPELINE = pipelineBuilder("fog_mask")
        .withUniform("FogPost", UniformType.UNIFORM_BUFFER)
        .withUniform("FogStep", UniformType.UNIFORM_BUFFER)
        .withSampler("Scene")
        .withSampler("DepthSampler")
        .build();
    private static final RenderPipeline GAUSS_PIPELINE = pipelineBuilder("fog_gauss")
        .withUniform("FogStep", UniformType.UNIFORM_BUFFER)
        .withSampler("Source")
        .build();
    private static final RenderPipeline COMPOSITE_PIPELINE = pipelineBuilder("fog_composite")
        .withUniform("FogPost", UniformType.UNIFORM_BUFFER)
        .withSampler("Scene")
        .withSampler("DepthSampler")
        .withSampler("LightSampler")
        .withSampler("HeavySampler")
        .build();
    private final GpuBuffer[] stepUniformBuffers = new GpuBuffer[8];
    private GpuBuffer uniformBuffer;
    private GpuBuffer vertexBuffer;
    private ByteBuffer uniformData;
    private ByteBuffer stepData;
    private GpuTexture sceneTexture;
    private GpuTextureView sceneTextureView;
    private GpuTexture depthTexture;
    private GpuTextureView depthView;
    private final GpuTexture[] passTextures = new GpuTexture[4];
    private final GpuTextureView[] passTextureViews = new GpuTextureView[4];
    private int targetWidth = -1;
    private int targetHeight = -1;
    private int nextStepBuffer;
    private boolean failed;

    private static Builder pipelineBuilder(String text) {
        return RenderPipeline.builder()
            .withLocation(Identifier.of("client", "pipeline/" + text))
            .withVertexShader(Identifier.of("client", "core/fog_blur"))
            .withFragmentShader(Identifier.of("client", "core/" + text))
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false);
    }

    public void apply(Framebuffer framebuffer, float[] floats, float f) {
        if (!this.failed
            && framebuffer != null
            && framebuffer.getColorAttachment() != null
            && framebuffer.getColorAttachmentView() != null
            && framebuffer.getDepthAttachment() != null
            && framebuffer.textureWidth > 0
            && framebuffer.textureHeight > 0) {
            try {
                this.applyUnsafe(framebuffer, floats, f);
            } catch (Throwable throwable) {
                this.failed = true;
                this.releaseResources();
            }
        }
    }

    private void applyUnsafe(Framebuffer framebuffer, float[] floats, float f) {
        int width = framebuffer.textureWidth;
        int height = framebuffer.textureHeight;
        this.ensureInitialized();
        this.ensureTextures(width, height);
        CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
        commandEncoder.copyTextureToTexture(framebuffer.getColorAttachment(), this.sceneTexture, 0, 0, 0, 0, 0, width, height);
        commandEncoder.copyTextureToTexture(framebuffer.getDepthAttachment(), this.depthTexture, 0, 0, 0, 0, 0, width, height);
        this.uniformData.clear();

        for (int i = 0; i < PARAM_COUNT; i++) {
            this.uniformData.putFloat(i < floats.length ? floats[i] : 0.0F);
        }

        this.uniformData.flip();
        commandEncoder.writeToBuffer(this.uniformBuffer.slice(), this.uniformData);
        int i2 = Math.max(1, width / 2);
        int i3 = Math.max(1, height / 2);
        int i4 = Math.max(1, width / 4);
        int i5 = Math.max(1, height / 4);
        float f2 = Math.clamp(f * 0.35F, 0.5F, 7.0F);
        int i6 = f >= 14.0F ? 2 : (f >= 8.0F ? 1 : 0);
        GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        GpuSampler sampler2 = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
        this.nextStepBuffer = 0;
        GpuBuffer buffer = this.writeBlurStep(commandEncoder, f2 / i2, 0.0F);

        try (RenderPass renderPass = commandEncoder.createRenderPass(() -> "client:fog_mask", this.passTextureViews[0], OptionalInt.empty())) {
            renderPass.setPipeline(MASK_PIPELINE);
            renderPass.setVertexBuffer(0, this.vertexBuffer);
            renderPass.bindTexture("Scene", this.sceneTextureView, sampler);
            renderPass.bindTexture("DepthSampler", this.depthView, sampler2);
            renderPass.setUniform("FogPost", this.uniformBuffer);
            renderPass.setUniform("FogStep", buffer);
            renderPass.draw(0, 6);
        }

        this.gauss(commandEncoder, sampler, 0, 1, 0.0F, f2 / i3);
        this.gauss(commandEncoder, sampler, 1, 2, f2 / i4, 0.0F);
        this.gauss(commandEncoder, sampler, 2, 3, 0.0F, f2 / i5);

        for (int j = 0; j < i6; j++) {
            this.gauss(commandEncoder, sampler, 3, 2, f2 / i4, 0.0F);
            this.gauss(commandEncoder, sampler, 2, 3, 0.0F, f2 / i5);
        }

        try (RenderPass renderPass2 = commandEncoder.createRenderPass(() -> "client:fog_composite", framebuffer.getColorAttachmentView(), OptionalInt.empty())) {
            renderPass2.setPipeline(COMPOSITE_PIPELINE);
            renderPass2.setVertexBuffer(0, this.vertexBuffer);
            renderPass2.bindTexture("Scene", this.sceneTextureView, sampler2);
            renderPass2.bindTexture("DepthSampler", this.depthView, sampler2);
            renderPass2.bindTexture("LightSampler", this.passTextureViews[1], sampler);
            renderPass2.bindTexture("HeavySampler", this.passTextureViews[3], sampler);
            renderPass2.setUniform("FogPost", this.uniformBuffer);
            renderPass2.draw(0, 6);
        }
    }

    private void gauss(CommandEncoder commandEncoder, GpuSampler sampler, int i, int i2, float f, float f2) {
        GpuBuffer buffer = this.writeBlurStep(commandEncoder, f, f2);

        try (RenderPass renderPass = commandEncoder.createRenderPass(() -> "client:fog_gauss", this.passTextureViews[i2], OptionalInt.empty())) {
            renderPass.setPipeline(GAUSS_PIPELINE);
            renderPass.setVertexBuffer(0, this.vertexBuffer);
            renderPass.bindTexture("Source", this.passTextureViews[i], sampler);
            renderPass.setUniform("FogStep", buffer);
            renderPass.draw(0, 6);
        }
    }

    private GpuBuffer writeBlurStep(CommandEncoder commandEncoder, float f, float f2) {
        GpuBuffer gpuBuffer = this.stepUniformBuffers[this.nextStepBuffer++];
        this.stepData.clear();
        this.stepData.putFloat(f).putFloat(f2).putFloat(0.0F).putFloat(0.0F);
        this.stepData.flip();
        commandEncoder.writeToBuffer(gpuBuffer.slice(), this.stepData);
        return gpuBuffer;
    }

    private void ensureInitialized() {
        if (this.uniformData == null) {
            this.uniformData = MemoryUtil.memAlloc(176);
            this.stepData = MemoryUtil.memAlloc(16);
            this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:fog_post_uniform", 136, 176L);

            for (int i = 0; i < 8; i++) {
                this.stepUniformBuffers[i] = RenderSystem.getDevice().createBuffer(() -> "client:fog_step_uniform", 136, 16L);
            }

            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0).flip();
            this.vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:fog_post_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);
        }
    }

    private void ensureTextures(int width, int height) {
        if (this.sceneTexture == null || this.targetWidth != width || this.targetHeight != height) {
            this.releaseTextures();
            int usage = 13;
            this.sceneTexture = RenderSystem.getDevice()
                .createTexture(() -> "client:fog_post_scene", usage, TextureFormat.RGBA8, width, height, 1, 1);
            this.sceneTextureView = RenderSystem.getDevice().createTextureView(this.sceneTexture);
            this.depthTexture = RenderSystem.getDevice()
                .createTexture(() -> "client:fog_post_depth", usage, TextureFormat.DEPTH32, width, height, 1, 1);
            this.depthView = RenderSystem.getDevice().createTextureView(this.depthTexture);
            int usage2 = 12;

            for (int i = 0; i < 4; i++) {
                int i2 = i < 2 ? 2 : 4;
                int i3 = i;
                this.passTextures[i] = RenderSystem.getDevice()
                    .createTexture(
                        () -> "client:fog_post_level_" + i3,
                        usage2,
                        TextureFormat.RGBA8,
                        Math.max(1, width / i2),
                        Math.max(1, height / i2),
                        1,
                        1
                    );
                this.passTextureViews[i] = RenderSystem.getDevice().createTextureView(this.passTextures[i]);
            }

            this.targetWidth = width;
            this.targetHeight = height;
        }
    }

    public void reset() {
        this.releaseResources();
        this.failed = false;
    }

    private void releaseResources() {
        this.releaseTextures();
        if (this.uniformBuffer != null) {
            this.uniformBuffer.close();
            this.uniformBuffer = null;
        }

        for (int i = 0; i < 8; i++) {
            if (this.stepUniformBuffers[i] != null) {
                this.stepUniformBuffers[i].close();
                this.stepUniformBuffers[i] = null;
            }
        }

        if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
            this.vertexBuffer = null;
        }

        if (this.uniformData != null) {
            MemoryUtil.memFree(this.uniformData);
            this.uniformData = null;
        }

        if (this.stepData != null) {
            MemoryUtil.memFree(this.stepData);
            this.stepData = null;
        }
    }

    private void releaseTextures() {
        if (this.sceneTextureView != null) {
            this.sceneTextureView.close();
            this.sceneTextureView = null;
        }

        if (this.sceneTexture != null) {
            this.sceneTexture.close();
            this.sceneTexture = null;
        }

        if (this.depthView != null) {
            this.depthView.close();
            this.depthView = null;
        }

        if (this.depthTexture != null) {
            this.depthTexture.close();
            this.depthTexture = null;
        }

        for (int i = 0; i < 4; i++) {
            if (this.passTextureViews[i] != null) {
                this.passTextureViews[i].close();
                this.passTextureViews[i] = null;
            }

            if (this.passTextures[i] != null) {
                this.passTextures[i].close();
                this.passTextures[i] = null;
            }
        }

        this.targetWidth = -1;
        this.targetHeight = -1;
    }

    static {
        RenderPipelines.register(MASK_PIPELINE);
        RenderPipelines.register(GAUSS_PIPELINE);
        RenderPipelines.register(COMPOSITE_PIPELINE);
    }
}
