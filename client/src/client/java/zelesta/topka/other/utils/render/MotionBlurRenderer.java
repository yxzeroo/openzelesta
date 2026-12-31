package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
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
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;

@Environment(EnvType.CLIENT)
public class MotionBlurRenderer {
    private static final int UNIFORM_BYTES = 80;
    private static final RenderPipeline CAMERA_PIPELINE = registerPipeline("motion_blur_camera", "DepthSampler");
    private static final RenderPipeline BLEND_PIPELINE = registerPipeline("motion_blur_blend", "HistorySampler");
    private GpuBuffer uniformBuffer;
    private GpuBuffer vertexBuffer;
    private GpuTexture sceneTexture;
    private GpuTextureView sceneTextureView;
    private GpuTexture historyTexture;
    private GpuTextureView historyView;
    private int textureWidth;
    private int textureHeight;
    private boolean historyValid;

    private static RenderPipeline registerPipeline(String text, String sampler) {
        return RenderPipelines.register(
            RenderPipeline.builder()
                .withLocation(Identifier.of("client", "pipeline/" + text))
                .withVertexShader(Identifier.of("client", "core/motion_blur"))
                .withFragmentShader(Identifier.of("client", "core/" + text))
                .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
                .withUniform("MotionBlurData", UniformType.UNIFORM_BUFFER)
                .withSampler("SceneSampler")
                .withSampler(sampler)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(false)
                .withCull(false)
                .build()
        );
    }

    public void drawCamera(Matrix4f matrix4f, float f) {
        Framebuffer prepare = this.prepare();
        if (prepare != null && prepare.getDepthAttachmentView() != null) {
            this.historyValid = false;
            this.draw(prepare, CAMERA_PIPELINE, "DepthSampler", prepare.getDepthAttachmentView(), FilterMode.NEAREST, matrix4f, f);
        }
    }

    public void drawBlend(float f) {
        Framebuffer prepare = this.prepare();
        if (prepare != null) {
            this.ensureHistoryTexture();
            if (this.historyValid && f > 0.0F) {
                this.draw(prepare, BLEND_PIPELINE, "HistorySampler", this.historyView, FilterMode.NEAREST, new Matrix4f(), f);
            }

            RenderSystem.getDevice()
                .createCommandEncoder()
                .copyTextureToTexture(prepare.getColorAttachment(), this.historyTexture, 0, 0, 0, 0, 0, this.textureWidth, this.textureHeight);
            this.historyValid = true;
        }
    }

    private Framebuffer prepare() {
        Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
        if (framebuffer != null && framebuffer.getColorAttachment() != null && framebuffer.textureWidth > 0 && framebuffer.textureHeight > 0) {
            if (framebuffer.textureWidth != this.textureWidth || framebuffer.textureHeight != this.textureHeight) {
                this.closeTextures();
                this.textureWidth = framebuffer.textureWidth;
                this.textureHeight = framebuffer.textureHeight;
            }

            if (this.uniformBuffer == null) {
                this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:motion_blur_uniform", 136, 80L);
            }

            if (this.vertexBuffer == null) {
                try (MemoryStack stackPush = MemoryStack.stackPush()) {
                    this.vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:motion_blur_vertex", 32, stackPush.calloc(4));
                }
            }

            if (this.sceneTexture == null) {
                this.sceneTexture = this.createCopyTexture("client:motion_blur_scene");
                this.sceneTextureView = RenderSystem.getDevice().createTextureView(this.sceneTexture);
            }

            DrawBatcher.flushPending();
            return framebuffer;
        } else {
            return null;
        }
    }

    private void ensureHistoryTexture() {
        if (this.historyTexture == null) {
            this.historyTexture = this.createCopyTexture("client:motion_blur_history");
            this.historyView = RenderSystem.getDevice().createTextureView(this.historyTexture);
            this.historyValid = false;
        }
    }

    private GpuTexture createCopyTexture(String text) {
        return RenderSystem.getDevice().createTexture(() -> text, 5, TextureFormat.RGBA8, this.textureWidth, this.textureHeight, 1, 1);
    }

    private void draw(Framebuffer framebuffer, RenderPipeline pipeline, String name, GpuTextureView gpuTextureView, FilterMode filterMode, Matrix4f matrix, float x) {
        CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
        commandEncoder.copyTextureToTexture(framebuffer.getColorAttachment(), this.sceneTexture, 0, 0, 0, 0, 0, this.textureWidth, this.textureHeight);

        try (MemoryStack stackPush = MemoryStack.stackPush()) {
            ByteBuffer source = Std140Builder.onStack(stackPush, UNIFORM_BYTES).putMat4f(matrix).putVec4(x, 0.0F, 0.0F, 0.0F).get();
            commandEncoder.writeToBuffer(this.uniformBuffer.slice(), source);
        }

        try (RenderPass renderPass = commandEncoder.createRenderPass(() -> "client:motion_blur_pass", framebuffer.getColorAttachmentView(), OptionalInt.empty())) {
            renderPass.setPipeline(pipeline);
            renderPass.setVertexBuffer(0, this.vertexBuffer);
            renderPass.bindTexture("SceneSampler", this.sceneTextureView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            renderPass.bindTexture(name, gpuTextureView, RenderSystem.getSamplerCache().get(filterMode));
            renderPass.setUniform("MotionBlurData", this.uniformBuffer);
            renderPass.draw(0, 6);
        }
    }

    private void closeTextures() {
        if (this.sceneTextureView != null) {
            this.sceneTextureView.close();
        }

        if (this.sceneTexture != null) {
            this.sceneTexture.close();
        }

        if (this.historyView != null) {
            this.historyView.close();
        }

        if (this.historyTexture != null) {
            this.historyTexture.close();
        }

        this.sceneTextureView = null;
        this.sceneTexture = null;
        this.historyView = null;
        this.historyTexture = null;
        this.historyValid = false;
    }

    public void close() {
        this.closeTextures();
        if (this.uniformBuffer != null) {
            this.uniformBuffer.close();
        }

        if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
        }

        this.uniformBuffer = null;
        this.vertexBuffer = null;
        this.textureWidth = 0;
        this.textureHeight = 0;
    }
}
