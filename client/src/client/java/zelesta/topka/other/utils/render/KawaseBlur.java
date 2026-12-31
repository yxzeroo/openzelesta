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
public class KawaseBlur {
    private static final Identifier DOWN_PIPELINE_ID = Identifier.of("client", "pipeline/kawase_down");
    private static final Identifier DOWN_VERTEX_SHADER_ID = Identifier.of("client", "core/kawase_down");
    private static final Identifier DOWN_FRAGMENT_SHADER_ID = Identifier.of("client", "core/kawase_down");
    private static final Identifier UP_PIPELINE_ID = Identifier.of("client", "pipeline/kawase_up");
    private static final Identifier UP_VERTEX_SHADER_ID = Identifier.of("client", "core/kawase_up");
    private static final Identifier UP_FRAGMENT_SHADER_ID = Identifier.of("client", "core/kawase_up");
    private static final RenderPipeline DOWN_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(DOWN_PIPELINE_ID)
            .withVertexShader(DOWN_VERTEX_SHADER_ID)
            .withFragmentShader(DOWN_FRAGMENT_SHADER_ID)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("KawaseData", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withBlend(BlendFunction.TRANSLUCENT)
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
            .withUniform("KawaseData", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final int MAX_LEVELS = 8;
    private static final int UNIFORM_BUFFER_COUNT = 17;
    private static final int UNIFORM_BYTES = 16;
    private GpuBuffer[] uniformBuffers;
    private GpuBuffer vertexBuffer;
    private ByteBuffer uniformData;
    private GpuTexture[] downTextures;
    private GpuTextureView[] downTextureViews;
    private GpuTexture[] upTextures;
    private GpuTextureView[] upTextureViews;
    private int[] downWidths;
    private int[] downHeights;
    private int[] upWidths;
    private int[] upHeights;
    private GpuTexture finalTexture;
    private GpuTextureView finalTextureView;
    private int textureWidth = 0;
    private int textureHeight = 0;
    private boolean initialized = false;

    private void ensureInitialized() {
        if (!this.initialized) {
            this.uniformData = MemoryUtil.memAlloc(UNIFORM_BYTES);
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0);
            data.flip();
            this.vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "minecraft:kawase_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);
            this.uniformBuffers = new GpuBuffer[17];

            for (int i = 0; i < 17; i++) {
                int i2 = i;
                this.uniformBuffers[i] = RenderSystem.getDevice().createBuffer(() -> "minecraft:kawase_uniform_" + i2, 136, 16L);
            }

            this.downTextures = new GpuTexture[8];
            this.downTextureViews = new GpuTextureView[8];
            this.upTextures = new GpuTexture[8];
            this.upTextureViews = new GpuTextureView[8];
            this.downWidths = new int[8];
            this.downHeights = new int[8];
            this.upWidths = new int[8];
            this.upHeights = new int[8];
            this.initialized = true;
        }
    }

    private void ensureFramebuffers(int width, int height) {
        if (width != this.textureWidth || height != this.textureHeight) {
            this.closeTextures();
            this.finalTexture = RenderSystem.getDevice()
                .createTexture(() -> "minecraft:kawase_final", 13, TextureFormat.RGBA8, width, height, 1, 1);
            this.finalTextureView = RenderSystem.getDevice().createTextureView(this.finalTexture);
            int width2 = width;
            int height2 = height;

            for (int i = 0; i < 8; i++) {
                width2 = Math.max(1, width2 / 2);
                height2 = Math.max(1, height2 / 2);
                int i2 = i;
                this.downWidths[i] = width2;
                this.downHeights[i] = height2;
                this.upWidths[i] = width2;
                this.upHeights[i] = height2;
                this.downTextures[i] = RenderSystem.getDevice()
                    .createTexture(() -> "minecraft:kawase_down_" + i2, 13, TextureFormat.RGBA8, width2, height2, 1, 1);
                this.downTextureViews[i] = RenderSystem.getDevice().createTextureView(this.downTextures[i]);
                this.upTextures[i] = RenderSystem.getDevice()
                    .createTexture(() -> "minecraft:kawase_up_" + i2, 13, TextureFormat.RGBA8, width2, height2, 1, 1);
                this.upTextureViews[i] = RenderSystem.getDevice().createTextureView(this.upTextures[i]);
            }

            this.textureWidth = width;
            this.textureHeight = height;
        }
    }

    private void closeTextures() {
        if (this.finalTextureView != null) {
            this.finalTextureView.close();
            this.finalTextureView = null;
        }

        if (this.finalTexture != null) {
            this.finalTexture.close();
            this.finalTexture = null;
        }

        if (this.downTextureViews != null) {
            for (int i = 0; i < 8; i++) {
                if (this.downTextureViews[i] != null) {
                    this.downTextureViews[i].close();
                    this.downTextureViews[i] = null;
                }

                if (this.downTextures[i] != null) {
                    this.downTextures[i].close();
                    this.downTextures[i] = null;
                }

                if (this.upTextureViews[i] != null) {
                    this.upTextureViews[i].close();
                    this.upTextureViews[i] = null;
                }

                if (this.upTextures[i] != null) {
                    this.upTextures[i].close();
                    this.upTextures[i] = null;
                }
            }
        }
    }

    public GpuTextureView blur(GpuTexture gpuTexture, GpuTextureView gpuTextureView, int width, int height, int i3, float f) {
        if (gpuTexture == null || gpuTextureView == null) {
            return null;
        }

        if (!gpuTexture.isClosed() && !gpuTextureView.isClosed()) {
            this.ensureInitialized();
            this.ensureFramebuffers(width, height);
            i3 = Math.min(Math.max(i3, 1), 8);
            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
            GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
            GpuBufferSlice slice = RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
            GpuTextureView gpuTextureView3 = gpuTextureView;
            int i4 = width;
            int i5 = height;
            int i6 = 0;

            for (int j = 0; j < i3; j++) {
                GpuBuffer buffer = this.uniformBuffers[i6++];
                this.writeUniforms(commandEncoder, buffer, i4, i5, f);
                int i7 = j;

                try (RenderPass renderPass = commandEncoder.createRenderPass(
                        () -> "minecraft:kawase_down_" + i7, this.downTextureViews[i7], OptionalInt.empty()
                    )) {
                    renderPass.setPipeline(DOWN_PIPELINE);
                    renderPass.setVertexBuffer(0, this.vertexBuffer);
                    renderPass.bindTexture("Sampler0", gpuTextureView3, sampler);
                    RenderSystem.bindDefaultUniforms(renderPass);
                    renderPass.setUniform("DynamicTransforms", slice);
                    renderPass.setUniform("KawaseData", buffer);
                    renderPass.draw(0, 6);
                }

                gpuTextureView3 = this.downTextureViews[j];
                i4 = this.downWidths[j];
                i5 = this.downHeights[j];
            }

            for (int k = i3 - 1; k >= 0; k--) {
                GpuBuffer gpuBuffer = this.uniformBuffers[i6++];
                this.writeUniforms(commandEncoder, gpuBuffer, i4, i5, f);
                int i8 = k;

                try (RenderPass renderPass2 = commandEncoder.createRenderPass(
                        () -> "minecraft:kawase_up_" + i8, this.upTextureViews[i8], OptionalInt.empty()
                    )) {
                    renderPass2.setPipeline(UP_PIPELINE);
                    renderPass2.setVertexBuffer(0, this.vertexBuffer);
                    renderPass2.bindTexture("Sampler0", gpuTextureView3, sampler);
                    RenderSystem.bindDefaultUniforms(renderPass2);
                    renderPass2.setUniform("DynamicTransforms", slice);
                    renderPass2.setUniform("KawaseData", gpuBuffer);
                    renderPass2.draw(0, 6);
                }

                gpuTextureView3 = this.upTextureViews[k];
                i4 = this.upWidths[k];
                i5 = this.upHeights[k];
            }

            GpuBuffer buffer3 = this.uniformBuffers[i6];
            this.writeUniforms(commandEncoder, buffer3, i4, i5, f);

            try (RenderPass renderPass3 = commandEncoder.createRenderPass(() -> "minecraft:kawase_final", this.finalTextureView, OptionalInt.empty())) {
                renderPass3.setPipeline(UP_PIPELINE);
                renderPass3.setVertexBuffer(0, this.vertexBuffer);
                renderPass3.bindTexture("Sampler0", gpuTextureView3, sampler);
                RenderSystem.bindDefaultUniforms(renderPass3);
                renderPass3.setUniform("DynamicTransforms", slice);
                renderPass3.setUniform("KawaseData", buffer3);
                renderPass3.draw(0, 6);
            }

            return this.finalTextureView;
        } else {
            return null;
        }
    }

    private void writeUniforms(CommandEncoder commandEncoder, GpuBuffer gpuBuffer, int i, int i2, float f) {
        this.uniformData.clear();
        this.uniformData.putFloat(i);
        this.uniformData.putFloat(i2);
        this.uniformData.putFloat(f);
        this.uniformData.putFloat(0.0F);
        this.uniformData.flip();
        commandEncoder.writeToBuffer(gpuBuffer.slice(), this.uniformData);
    }

    public void close() {
        this.closeTextures();
        if (this.uniformBuffers != null) {
            for (GpuBuffer gpuBuffer : this.uniformBuffers) {
                if (gpuBuffer != null) {
                    gpuBuffer.close();
                }
            }

            this.uniformBuffers = null;
        }

        if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
            this.vertexBuffer = null;
        }

        if (this.uniformData != null) {
            MemoryUtil.memFree(this.uniformData);
            this.uniformData = null;
        }

        this.initialized = false;
    }
}
