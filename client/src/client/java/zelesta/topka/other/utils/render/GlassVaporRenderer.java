package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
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
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public final class GlassVaporRenderer {
    private static final BlendFunction BLEND_FUNCTION = new BlendFunction(
        SourceFactor.SRC_ALPHA, DestFactor.ONE_MINUS_SRC_ALPHA, SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_ALPHA
    );
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
        RenderPipeline.builder()
            .withLocation(Identifier.of("client", "pipeline/glass_vapor"))
            .withVertexShader(Identifier.of("client", "core/glass_vapor"))
            .withFragmentShader(Identifier.of("client", "core/glass_vapor"))
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("Vapor", UniformType.UNIFORM_BUFFER)
            .withSampler("Scene")
            .withSampler("DepthSampler")
            .withBlend(BLEND_FUNCTION)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final int UNIFORM_FLOATS = 3856;
    private static final int UNIFORM_BYTES = 15424;
    private GpuBuffer uniformBuffer;
    private GpuBuffer vertexBuffer;
    private GpuTexture sceneTexture;
    private GpuTextureView sceneTextureView;
    private GpuTexture depthCopy;
    private GpuTextureView depthCopyView;
    private ByteBuffer uniformData;
    private int textureWidth = -1;
    private int textureHeight = -1;
    private boolean initialized;

    public void apply(Framebuffer framebuffer, float[] floats) {
        if (!this.initialized
            && framebuffer != null
            && framebuffer.getColorAttachment() != null
            && framebuffer.getColorAttachmentView() != null
            && framebuffer.getDepthAttachment() != null
            && framebuffer.textureWidth > 0
            && framebuffer.textureHeight > 0) {
            try {
                this.applyUnsafe(framebuffer, floats);
            } catch (Throwable throwable) {
                this.initialized = true;
                this.close();
            }
        }
    }

    private void applyUnsafe(Framebuffer framebuffer, float[] floats) {
        this.ensureInitialized();
        this.ensureTextures(framebuffer.textureWidth, framebuffer.textureHeight);
        CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
        commandEncoder.copyTextureToTexture(framebuffer.getColorAttachment(), this.sceneTexture, 0, 0, 0, 0, 0, framebuffer.textureWidth, framebuffer.textureHeight);
        commandEncoder.copyTextureToTexture(framebuffer.getDepthAttachment(), this.depthCopy, 0, 0, 0, 0, 0, framebuffer.textureWidth, framebuffer.textureHeight);
        this.uniformData.clear();

        for (int i = 0; i < UNIFORM_FLOATS; i++) {
            this.uniformData.putFloat(i < floats.length ? floats[i] : 0.0F);
        }

        this.uniformData.flip();
        commandEncoder.writeToBuffer(this.uniformBuffer.slice(0L, this.uniformData.remaining()), this.uniformData);
        GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        GpuSampler sampler2 = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);

        try (RenderPass renderPass = commandEncoder.createRenderPass(() -> "client:glass_vapor", framebuffer.getColorAttachmentView(), OptionalInt.empty())) {
            renderPass.setPipeline(PIPELINE);
            renderPass.setVertexBuffer(0, this.vertexBuffer);
            renderPass.bindTexture("Scene", this.sceneTextureView, sampler);
            renderPass.bindTexture("DepthSampler", this.depthCopyView, sampler2);
            renderPass.setUniform("Vapor", this.uniformBuffer);
            renderPass.draw(0, 6);
        }
    }

    private void ensureInitialized() {
        if (this.uniformData == null) {
            this.uniformData = MemoryUtil.memAlloc(UNIFORM_BYTES);
            this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:glass_vapor_uniform", 136, 15424L);
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0).flip();
            this.vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:glass_vapor_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);
        }
    }

    private void ensureTextures(int width, int height) {
        if (this.sceneTexture == null || this.textureWidth != width || this.textureHeight != height) {
            this.closeTextures();
            this.sceneTexture = RenderSystem.getDevice()
                .createTexture(() -> "client:glass_vapor_scene", 13, TextureFormat.RGBA8, width, height, 1, 1);
            this.sceneTextureView = RenderSystem.getDevice().createTextureView(this.sceneTexture);
            this.depthCopy = RenderSystem.getDevice()
                .createTexture(() -> "client:glass_vapor_depth", 13, TextureFormat.DEPTH32, width, height, 1, 1);
            this.depthCopyView = RenderSystem.getDevice().createTextureView(this.depthCopy);
            this.textureWidth = width;
            this.textureHeight = height;
        }
    }

    public void close() {
        this.closeTextures();
        if (this.uniformBuffer != null) {
            this.uniformBuffer.close();
            this.uniformBuffer = null;
        }

        if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
            this.vertexBuffer = null;
        }

        if (this.uniformData != null) {
            MemoryUtil.memFree(this.uniformData);
            this.uniformData = null;
        }
    }

    public void reset() {
        this.close();
        this.initialized = false;
    }

    private void closeTextures() {
        if (this.sceneTextureView != null) {
            this.sceneTextureView.close();
            this.sceneTextureView = null;
        }

        if (this.sceneTexture != null) {
            this.sceneTexture.close();
            this.sceneTexture = null;
        }

        if (this.depthCopyView != null) {
            this.depthCopyView.close();
            this.depthCopyView = null;
        }

        if (this.depthCopy != null) {
            this.depthCopy.close();
            this.depthCopy = null;
        }

        this.textureWidth = -1;
        this.textureHeight = -1;
    }
}
