package zelesta.topka.other.utils.render.shader;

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
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public final class WetWorldPipeline {
    private static final int MATRIX_BYTES = 64;
    private static final int VEC4_BYTES = 16;
    private static final int UNIFORM_BYTES = 336;
    private static final int UNIFORM_BUFFER_COUNT = 4;
    private static final RenderPipeline TRACE_PIPELINE = RenderPipelines.register(pipelineBuilder("wet_world_trace").build());
    private static final RenderPipeline COMPOSITE_PIPELINE = RenderPipelines.register(
        pipelineBuilder("wet_world").withSampler("Reflection").build()
    );
    private static final GpuBuffer[] UNIFORM_BUFFERS = new GpuBuffer[4];
    private static int nextUniformIndex;
    private static GpuBuffer vertexBuffer;
    private static ByteBuffer uniformData;
    private static GpuTexture sceneTexture;
    private static GpuTextureView sceneTextureView;
    private static GpuTexture reflectionTexture;
    private static GpuTextureView reflectionView;
    private static int textureWidth;
    private static int textureHeight;
    private static int reflectionDownscale;

    private WetWorldPipeline() {
    }

    private static Builder pipelineBuilder(String text) {
        return RenderPipeline.builder()
            .withLocation(Identifier.of("client", "pipeline/" + text))
            .withVertexShader(Identifier.of("client", "core/fog_blur"))
            .withFragmentShader(Identifier.of("client", "core/" + text))
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("WetWorld", UniformType.UNIFORM_BUFFER)
            .withSampler("Scene")
            .withSampler("DepthSampler")
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false);
    }

    public static void render(FrameParams helper) {
        Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
        if (framebuffer != null
            && framebuffer.getColorAttachment() != null
            && framebuffer.getColorAttachmentView() != null
            && framebuffer.getDepthAttachmentView() != null
            && framebuffer.textureWidth > 0
            && framebuffer.textureHeight > 0) {
            ensureBuffers();
            ensureTextures(framebuffer.textureWidth, framebuffer.textureHeight, helper.quality.downscale);
            writeUniforms(helper);
            GpuBuffer uniformBuffer = nextUniformBuffer();
            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
            commandEncoder.copyTextureToTexture(framebuffer.getColorAttachment(), sceneTexture, 0, 0, 0, 0, 0, textureWidth, textureHeight);
            commandEncoder.writeToBuffer(uniformBuffer.slice(), uniformData);
            GpuSampler gpuSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
            GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);

            try (RenderPass renderPass = commandEncoder.createRenderPass(() -> "client:wet_world_trace", reflectionView, OptionalInt.empty())) {
                drawPass(renderPass, TRACE_PIPELINE, uniformBuffer, framebuffer.getDepthAttachmentView(), gpuSampler, sampler);
            }

            try (RenderPass renderPass2 = commandEncoder.createRenderPass(() -> "client:wet_world", framebuffer.getColorAttachmentView(), OptionalInt.empty())) {
                renderPass2.bindTexture("Reflection", reflectionView, sampler);
                drawPass(renderPass2, COMPOSITE_PIPELINE, uniformBuffer, framebuffer.getDepthAttachmentView(), gpuSampler, sampler);
            }
        }
    }

    private static void drawPass(RenderPass renderPass, RenderPipeline pipeline, GpuBuffer buffer, GpuTextureView gpuTextureView, GpuSampler sampler, GpuSampler sampler2) {
        renderPass.setPipeline(pipeline);
        renderPass.setVertexBuffer(0, vertexBuffer);
        renderPass.bindTexture("Scene", sceneTextureView, sampler);
        renderPass.bindTexture("DepthSampler", gpuTextureView, sampler2);
        renderPass.setUniform("WetWorld", buffer);
        renderPass.draw(0, 6);
    }

    private static void writeUniforms(FrameParams helper) {
        uniformData.clear();
        putMatrix(helper.inverseProjection);
        putMatrix(helper.projection);
        putMatrix(helper.viewRotation);
        putVec4(helper.camera);
        uniformData.putFloat(textureWidth).putFloat(textureHeight).putFloat(reflectionTexture.getWidth(0)).putFloat(reflectionTexture.getHeight(0));
        putVec4(helper.surface);
        uniformData.putFloat(helper.quality.traceSteps)
            .putFloat(helper.quality.refineSteps)
            .putFloat(helper.quality.highQuality ? 1.0F : 0.0F)
            .putFloat(helper.ripples ? 1.0F : 0.0F);
        putVec4(helper.fog);
        putVec4(helper.horizon);
        putVec4(helper.zenith);
        putVec4(helper.sunDirection);
        putVec4(helper.sunColor);
        uniformData.flip();
    }

    private static void putMatrix(Matrix4f matrix4f) {
        matrix4f.get(uniformData.position(), uniformData);
        uniformData.position(uniformData.position() + 64);
    }

    private static void putVec4(Vector4f vector4f) {
        uniformData.putFloat(vector4f.x).putFloat(vector4f.y).putFloat(vector4f.z).putFloat(vector4f.w);
    }

    private static void ensureBuffers() {
        if (uniformData == null) {
            uniformData = MemoryUtil.memAlloc(UNIFORM_BYTES);
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0).flip();
            vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:wet_world_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);

            for (int i = 0; i < 4; i++) {
                UNIFORM_BUFFERS[i] = RenderSystem.getDevice().createBuffer(() -> "client:wet_world_uniform", 136, 336L);
            }
        }
    }

    private static GpuBuffer nextUniformBuffer() {
        nextUniformIndex = (nextUniformIndex + 1) % 4;
        return UNIFORM_BUFFERS[nextUniformIndex];
    }

    private static void ensureTextures(int width, int height, int reflectionDownscale2) {
        if (sceneTexture == null || textureWidth != width || textureHeight != height || reflectionDownscale != reflectionDownscale2) {
            releaseTextures();
            sceneTexture = RenderSystem.getDevice().createTexture(() -> "client:wet_world_scene", 5, TextureFormat.RGBA8, width, height, 1, 1);
            sceneTextureView = RenderSystem.getDevice().createTextureView(sceneTexture);
            reflectionTexture = RenderSystem.getDevice()
                .createTexture(
                    () -> "client:wet_world_reflection", 12, TextureFormat.RGBA8, Math.max(1, width / reflectionDownscale2), Math.max(1, height / reflectionDownscale2), 1, 1
                );
            reflectionView = RenderSystem.getDevice().createTextureView(reflectionTexture);
            textureWidth = width;
            textureHeight = height;
            reflectionDownscale = reflectionDownscale2;
        }
    }

    public static void releaseTextures() {
        if (sceneTexture != null) {
            sceneTextureView.close();
            sceneTexture.close();
            reflectionView.close();
            reflectionTexture.close();
            sceneTextureView = null;
            sceneTexture = null;
            reflectionView = null;
            reflectionTexture = null;
        }
    }

    @Environment(EnvType.CLIENT)
    public static final class FrameParams {
        public final Matrix4f projection = new Matrix4f();
        public final Matrix4f inverseProjection = new Matrix4f();
        public final Matrix4f viewRotation = new Matrix4f();
        public final Vector4f camera = new Vector4f();
        public final Vector4f surface = new Vector4f();
        public final Vector4f fog = new Vector4f();
        public final Vector4f horizon = new Vector4f();
        public final Vector4f zenith = new Vector4f();
        public final Vector4f sunDirection = new Vector4f();
        public final Vector4f sunColor = new Vector4f();
        public Level quality = Level.HIGH;
        public boolean ripples;
    }

    @Environment(EnvType.CLIENT)
    public static enum Level {
        LOW(3, 26, 3, false),
        MEDIUM(2, 38, 4, false),
        HIGH(2, 64, 4, true),
        ULTRA(1, 96, 5, true);

        private final int downscale;
        private final int traceSteps;
        private final int refineSteps;
        private final boolean highQuality;

        private Level(int downscale, int traceSteps, int refineSteps, boolean highQuality) {
            this.downscale = downscale;
            this.traceSteps = traceSteps;
            this.refineSteps = refineSteps;
            this.highQuality = highQuality;
        }
    }
}
